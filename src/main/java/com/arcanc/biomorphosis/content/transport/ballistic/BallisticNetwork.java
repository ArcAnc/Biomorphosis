/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticData.Organ;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Flight;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Motion;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.EXECUTE;
import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.SIMULATE;

public final class BallisticNetwork
{
	public static final int MAX_FLIGHTS = 128;
	private static final int ORGAN_INTERVAL = 20;
	public static final int FLUID_LIMIT = 8000;
	public static final int ITEM_LIMIT = 64;
	private static final int ORGAN_CHECKS_PER_TICK = 8;
	private static final Map<ServerLevel, BallisticNetwork> LEVELS = new HashMap<>();

	final ServerLevel level;
	final BallisticData data;
	private final BallisticReactions reactions;
	private final int[] organCursors = new int[ORGAN_INTERVAL];
	private final Map<BlockPos, Charge> charges = new LinkedHashMap<>();

	private BallisticNetwork(ServerLevel level)
	{
		this.level = level;
		this.data = BallisticData.get(level);
		this.reactions = new BallisticReactions(this);
	}

	public static BallisticNetwork get(ServerLevel level)
	{
		if (!level.getServer().isSameThread())
			throw new IllegalStateException("Ballistic transport requires the server thread");
		return LEVELS.computeIfAbsent(level, BallisticNetwork :: new);
	}

	public static void register(final IEventBus modEventBus)
	{
		NeoForge.EVENT_BUS.addListener(BallisticNetwork :: onTick);
		NeoForge.EVENT_BUS.addListener(BallisticNetwork :: onUnload);
	}

	private static void onTick(LevelTickEvent.Post event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			get(level).tick();
	}

	private static void onUnload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			LEVELS.remove(level);
	}

	public Organ organ(BlockPos pos)
	{
		var state = this.data.organs.get(pos);
		return state == null ? new Organ(pos) : state;
	}

	public boolean live(BlockPos pos, boolean launcher)
	{
		return this.data.writable && (launcher ? BioBallisticOrganBlock.isLauncher(this.level, pos) :
				BioBallisticOrganBlock.isReceiver(this.level, pos));
	}

	private boolean organSlot(BlockPos pos)
	{
		return this.data.organs.containsKey(pos) || this.data.organs.size() < BallisticData.MAX_ORGANS;
	}

	private void put(Organ organ)
	{
		if (organ.empty())
			this.data.organs.remove(organ.pos());
		else
			this.data.organs.put(organ.pos(), organ);
		this.data.setDirty();
	}

	public boolean configure(BlockPos launcher, BlockPos receiver, boolean high)
	{
		return configure(launcher, receiver, ShellProfile.STANDARD, high);
	}

	public boolean configure(BlockPos launcher, BlockPos receiver, ResourceLocation profile, boolean high)
	{
		if (ShellProfile.get(this.level, profile).isEmpty() || !live(launcher, true) || !live(receiver, false) || !organSlot(launcher) ||
				launcher.distSqr(receiver) > 48 * 48 || launcher.equals(receiver))
			return false;
		put(organ(launcher).configured(receiver, profile, high));
		return true;
	}

	private static boolean liquid(TransportResource resource)
	{
		return resource.type() == TransportRegistries.FLUID.get();
	}

	public int insert(BlockPos pos, TransportResource resource, boolean simulate, boolean movingWhole)
	{
		boolean liquid = liquid(resource);
		if ((!liquid && resource.type() != TransportRegistries.ITEM.get()) || !organSlot(pos))
			return 0;
		var organ = organ(pos);
		var existing = organ.resource(liquid);
		if (existing.filter(stock -> !stock.sameVariant(resource)).isPresent() ||
				existing.isEmpty() && !movingWhole && this.data.resources() >= BallisticData.MAX_RESOURCES)
			return 0;
		int stored = existing.map(TransportResource :: amount).orElse(0);
		int limit = Math.min(resource.maxAmount(), liquid ? FLUID_LIMIT : ITEM_LIMIT);
		int accepted = Math.min(limit - stored, resource.amount());
		if (accepted > 0 && (!movingWhole || accepted == resource.amount()) && !simulate)
			put(organ.withResource(liquid, Optional.of(resource.withAmount(stored + accepted))));
		return movingWhole && accepted != resource.amount() ? 0 : Math.max(0, accepted);
	}

	public Optional<TransportResource> extract(BlockPos pos, boolean liquid, int amount, boolean simulate)
	{
		var organ = organ(pos);
		return organ.resource(liquid).map(resource ->
		{
			var split = resource.split(Math.min(amount, resource.amount()));
			if (!simulate)
				put(organ.withResource(liquid, split.remainder()));
			return split.taken();
		});
	}

	public void removeOrgan(BlockPos pos)
	{
		this.charges.remove(pos);
		if (!this.data.writable)
			return;
		var organ = this.data.organs.remove(pos);
		if (organ == null)
			return;
		organ.items().ifPresent(resource -> hold(pos, resource));
		organ.fluid().ifPresent(resource -> hold(pos, resource));
		if (organ.storedSugar() > 0)
			Block.popResource(this.level, pos, new ItemStack(Items.SUGAR, organ.storedSugar()));
		this.data.setDirty();
	}

	private void hold(BlockPos pos, TransportResource resource)
	{
		var cargo = TransportCargo.create(resource, new TransportCargo.Origin(location(Vec3.atCenterOf(pos)), Optional.empty()),
				Optional.empty(), 0);
		this.data.cargoes.put(cargo.id(), cargo);
		Database.LOGGER.debug("Retained ballistic resource {} at {}", cargo.id(), pos);
	}

	public List<TransportCargo> held()
	{
		return this.data.cargoes.values().stream().filter(cargo -> cargo.movement().isEmpty()).toList();
	}

	public boolean recover(UUID id, TransportEndpoint endpoint)
	{
		var cargo = this.data.cargoes.get(id);
		if (!this.data.writable || cargo == null || cargo.movement().isPresent() || !endpoint.available(this.level))
			return false;
		// A move within the ledger may use the slot being vacated by this cargo.
		if (endpoint instanceof BlockTransportEndpoint block && live(block.block().pos(), false) &&
				block.side().getAxis().isHorizontal() && endpoint.resourceTypes().contains(cargo.resource().type()))
		{
			if (insert(block.block().pos(), cargo.resource(), false, true) != cargo.resource().amount())
				return false;
			this.data.cargoes.remove(id);
		}
		else
		{
			var remainder = endpoint.insert(this.level, cargo.resource(), TransportEndpoint.Action.EXECUTE);
			if (remainder.filter(resource -> resource.amount() == cargo.resource().amount()).isPresent())
				return false;
			if (remainder.isEmpty())
				this.data.cargoes.remove(id);
			else
				this.data.cargoes.put(id, rewrite(cargo, remainder.get(), cargo.recipient(), Optional.empty()));
		}
		this.data.setDirty();
		return true;
	}

	boolean canCatch(BlockPos pos, TransportCargo cargo)
	{
		boolean addressedHere = cargo.recipient().isEmpty() || cargo.recipient().filter(BlockTransportEndpoint.class :: isInstance).
				map(BlockTransportEndpoint.class :: cast).filter(target -> target.block().pos().equals(pos) &&
						target.block().dimension().equals(this.level.dimension())).isPresent();
		return addressedHere && live(pos, false) && insert(pos, cargo.resource(), true, true) == cargo.resource().amount();
	}

	private boolean catchCargo(BlockPos pos, TransportCargo cargo)
	{
		if (!canCatch(pos, cargo) || insert(pos, cargo.resource(), false, true) != cargo.resource().amount())
			return false;
		this.data.cargoes.remove(cargo.id());
		this.data.setDirty();
		if (this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity receiver)
			receiver.catchCapsule();
		return true;
	}

	private Optional<BlockTransportEndpoint> adjacentStorage(BlockPos pos, Direction direction, boolean liquid)
	{
		BlockPos neighbor = pos.relative(direction);
		return LoadedBlockShapes.state(this.level, neighbor).
				filter(state -> !state.isAir() && !(state.getBlock() instanceof BioBallisticOrganBlock)).
				map(state -> endpoint(neighbor, liquid, direction.getOpposite()));
	}

	private void pullPayload(BlockPos pos, boolean liquid)
	{
		// Leave room for a retained portion if an external handler executes a different transfer than it simulated.
		if (this.data.resources() >= BallisticData.MAX_RESOURCES)
			return;
		int limit = liquid ? FLUID_LIMIT : ITEM_LIMIT;
		var existing = organ(pos).resource(liquid);
		if (existing.filter(resource -> resource.amount() >= Math.min(limit, resource.maxAmount())).isPresent())
			return;
		var predicate = existing.<ResourcePredicate>map(ResourcePredicates.Sample :: new).orElse(ResourcePredicates.Any.INSTANCE);
		for (Direction direction : Direction.Plane.HORIZONTAL)
		{
			var source = adjacentStorage(pos, direction, liquid).orElse(null);
			if (source == null)
				continue;
			var simulated = source.extract(this.level, predicate, limit, SIMULATE);
			if (simulated.isEmpty())
				continue;
			var offer = simulated.get();
			int capacity = insert(pos, offer, true, false);
			var actual = source.extract(this.level, new ResourcePredicates.Sample(offer), capacity, EXECUTE);
			if (actual.isEmpty())
				continue;
			var resource = actual.get();
			int stored = resource.amount() <= capacity && offer.sameVariant(resource) && live(pos, true) ?
					insert(pos, resource, false, true) : 0;
			resource.reducedBy(stored).
					flatMap(remainder -> source.insert(this.level, remainder, EXECUTE)).
					ifPresent(remainder -> hold(pos, remainder));
			this.data.setDirty();
			return;
		}
	}

	private void pushPayload(BlockPos pos, boolean liquid)
	{
		var stock = organ(pos).resource(liquid);
		if (stock.isEmpty())
			return;
		var resource = stock.get();
		for (Direction direction : Direction.Plane.HORIZONTAL)
		{
			var destination = adjacentStorage(pos, direction, liquid).orElse(null);
			if (destination == null)
				continue;
			var remainder = destination.insert(this.level, resource, EXECUTE);
			if (remainder.filter(left -> left.amount() == resource.amount()).isPresent())
				continue;
			put(organ(pos).withResource(liquid, remainder));
			return;
		}
	}

	private @Nullable Shot prepareShot(Organ organ)
	{
		var receiverPos = organ.receiver().orElse(null);
		var profile = ShellProfile.get(this.level, organ.profile()).orElse(null);
		if (receiverPos == null || profile == null || !live(receiverPos, false))
			return null;
		boolean liquid = organ.fluidNext() ? organ.fluid().isPresent() : organ.items().isEmpty();
		var stock = organ.resource(liquid).orElse(null);
		if (stock == null)
			return null;
		double volume = TransportDefinitions.get(this.level).unitVolume(stock);
		int amount = (int)Math.min(stock.amount(), Math.floor(profile.capacity() / volume));
		if (amount == 0)
			return null;
		if (amount < stock.amount() && this.data.resources() >= BallisticData.MAX_RESOURCES)
			return null;
		var origin = new TransportCargo.Origin(location(BallisticSweep.mouth(organ.pos())),
				Optional.of(endpoint(organ.pos(), liquid, Direction.NORTH)));
		var receiver = endpoint(receiverPos, liquid, Direction.NORTH);
		var split = stock.split(amount);
		var cargo = TransportCargo.create(split.taken(), origin, Optional.of(receiver), 0);
		var medium = TransportRegistries.BALLISTIC.get();
		var fired = medium.start(this.level, cargo, new TransportMedium.Launch(Optional.of(receiver),
				organ.high() ? new Vec3(0, 1, 0) : Vec3.ZERO));
		return fired.map(shot -> new Shot(shot, liquid, split.remainder())).orElse(null);
	}

	private void finishCharges(long time)
	{
		int free = MAX_FLIGHTS - flights();
		var iterator = this.charges.entrySet().iterator();
		while (iterator.hasNext())
		{
			var entry = iterator.next();
			var charge = entry.getValue();
			if (charge.fireAt() > time)
				continue;
			BlockPos pos = entry.getKey();
			if (!live(pos, true) || !(this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity launcher))
			{
				iterator.remove();
				continue;
			}
			var organ = organ(pos);
			var shot = free > 0 ? prepareShot(organ) : null;
			if (shot == null)
			{
				launcher.stopCharging();
				iterator.remove();
				continue;
			}
			var velocity = shot.velocity();
			if (!charge.velocity().equals(velocity))
			{
				entry.setValue(new Charge(time + BioBallisticOrganBlockEntity.CHARGE_TICKS, velocity));
				launcher.charge(velocity);
				continue;
			}
			put(organ.launched(shot.liquid(), shot.remainder()));
			this.data.cargoes.put(shot.cargo().id(), shot.cargo());
			launcher.fire(velocity);
			iterator.remove();
			free--;
		}
	}

	private void serviceOrgans()
	{
		long time = this.level.getGameTime();
		finishCharges(time);
		int free = MAX_FLIGHTS - flights() - this.charges.size();
		int phase = Math.floorMod(time, ORGAN_INTERVAL);
		var candidates = this.data.organs.keySet().stream().
				filter(pos -> Math.floorMod(pos.hashCode(), ORGAN_INTERVAL) == phase).toList();
		int attempts = Math.min(candidates.size(), ORGAN_CHECKS_PER_TICK);
		for (int index = 0; index < attempts; index++)
		{
			var pos = candidates.get(Math.floorMod(this.organCursors[phase]++, candidates.size()));
			if (live(pos, false))
			{
				pushPayload(pos, false);
				pushPayload(pos, true);
				continue;
			}
			var organ = organ(pos);
			if (!live(pos, true) || organ.receiver().filter(receiver -> live(receiver, false)).isEmpty())
				continue;
			pullPayload(pos, false);
			pullPayload(pos, true);
			if (free <= 0 || this.charges.containsKey(pos) ||
					!(this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity launcher) || launcher.recovering())
				continue;
			var shot = prepareShot(organ(pos));
			if (shot == null)
				continue;
			var velocity = shot.velocity();
			this.charges.put(pos, new Charge(time + BioBallisticOrganBlockEntity.CHARGE_TICKS, velocity));
			launcher.charge(velocity);
			free--;
		}
	}

	int flights()
	{
		return (int)this.data.cargoes.values().stream().filter(cargo -> cargo.movement().isPresent()).count();
	}

	private void tick()
	{
		if (!this.data.writable)
			return;
		var moves = new ArrayList<Movement>();
		for (var cargo : this.data.cargoes.values())
			if (cargo.movement().orElse(null) instanceof Flight flight)
			{
				var motion = flight.medium().move(this.level, cargo, flight);
				if (motion.step().sweep().size() > 1)
					moves.add(new Movement(cargo, motion));
			}
		var samples = new ArrayList<InteractionContact>();
		// Resolve using pre-tick positions and clips before updating either of the two owners.
		var collisions = pairCollisions(moves);
		var moments = new HashMap<UUID, TransportCargo>();
		for (var move : moves)
		{
			var collision = collisions.get(move.before().id());
			var cargo = collision == null ? move.before().advanced(move.motion().step()) : collide(move, collision);
			this.data.cargoes.put(cargo.id(), cargo);
			this.data.setDirty();
			moments.put(cargo.id(), cargo);
		}
		for (var move : moves)
		{
			var cargo = moments.get(move.before().id());
			var collision = collisions.get(cargo.id());
			this.reactions.observe(move, cargo, collision == null ? 1 : collision.at(), samples);
			if (collision != null)
			{
				var other = moments.get(collision.other());
				if (cargo.id().compareTo(other.id()) < 0)
					samples.add(this.reactions.contact(cargo, cargo.position().position().lerp(other.position().position(), 0.5),
							List.of(other), List.of()));
			}
		}
		this.reactions.process(samples);
		for (var move : moves)
		{
			var cargo = this.data.cargoes.get(move.before().id());
			if (cargo == null || cargo.movement().isEmpty())
				continue;
			var flight = (Flight)cargo.movement().orElseThrow();
			if (flight.age() == BallisticMedium.MAX_AGE)
			{
				this.data.cargoes.put(cargo.id(), cargo.withoutMovement());
				this.data.setDirty();
				continue;
			}
			if (!collisions.containsKey(cargo.id()) && cargo.movement().equals(moments.get(cargo.id()).movement()))
			{
				var capture = move.motion().capture();
				if (capture.filter(receiver -> catchCargo(receiver.pos(), cargo)).isPresent())
					continue;
				if (capture.isEmpty() && move.motion().step().arrived())
				{
					this.data.cargoes.put(cargo.id(), cargo.withoutMovement());
					this.data.setDirty();
					continue;
				}
			}
			if (Math.floorMod(this.level.getGameTime(), 2) == 0)
			{
				var point = cargo.position().position();
				this.level.sendParticles(ParticleTypes.WAX_ON, point.x, point.y, point.z, 1, 0, 0, 0, 0);
			}
		}
		serviceOrgans();
	}

	private static Map<UUID, Collision> pairCollisions(List<Movement> moves)
	{
		Map<UUID, Collision> result = new HashMap<>();
		var ordered = new ArrayList<Pair>();
		var radius = new Geometries.Sphere(Vec3.ZERO, 2 * BallisticSweep.RADIUS);
		for (int first = 0; first < moves.size(); first++)
			for (int second = first + 1; second < moves.size(); second++)
			{
				var a = moves.get(first);
				var b = moves.get(second);
				var initial = a.start().subtract(b.start());
				var delta = a.velocity().subtract(b.velocity());
				if (initial.dot(delta) >= 0)
					continue;
				double limit = Math.min(a.stopTime(), b.stopTime());
				double hit = radius.clip(initial, initial.add(delta.scale(limit)));
				if (Double.isFinite(hit))
					ordered.add(new Pair(a, b, hit * limit));
			}
		ordered.sort(java.util.Comparator.comparingDouble(Pair :: at));
		for (var pair : ordered)
		{
			var a = pair.first().before().id();
			var b = pair.second().before().id();
			if (result.containsKey(a) || result.containsKey(b))
				continue;
			Vec3 normal = pair.first().at(pair.at()).subtract(pair.second().at(pair.at())).normalize();
			if (normal.lengthSqr() < 1e-8)
				normal = pair.first().velocity().subtract(pair.second().velocity()).normalize().reverse();
			double speed = Math.max(0, -pair.first().velocity().subtract(pair.second().velocity()).dot(normal));
			result.put(a, new Collision(b, normal, speed, pair.at()));
			result.put(b, new Collision(a, normal.reverse(), speed, pair.at()));
		}
		return result;
	}

	private static TransportCargo collide(Movement move, Collision collision)
	{
		var flight = (Flight)move.before().movement().orElseThrow();
		var normal = collision.normal();
		double impulse = (1 + flight.profile().elasticity()) * collision.speed() * 0.5;
		var velocity = BallisticMedium.limit(flight.velocity().add(normal.scale(impulse)).add(0, -BallisticMedium.GRAVITY, 0));
		var state = new Flight(velocity, flight.shell(), flight.profile(), Math.max(0, flight.integrity() - collision.speed() * 0.35),
				Math.min(BallisticMedium.MAX_AGE, flight.age() + 1));
		Vec3 at = move.at(Math.max(0, collision.at() - 1e-5));
		return move.before().advanced(new TransportMedium.Step<>(state, List.of(move.start(), at), false));
	}

	TransportLocation location(Vec3 position)
	{
		return new TransportLocation(this.level.dimension(), position);
	}

	private BlockTransportEndpoint endpoint(BlockPos pos, boolean liquid, Direction side)
	{
		var block = GlobalPos.of(this.level.dimension(), pos);
		return liquid ? BlockTransportEndpoint.fluids(block, side) : BlockTransportEndpoint.items(block, side);
	}

	static TransportCargo rewrite(TransportCargo cargo, TransportResource resource, Optional<TransportEndpoint> recipient,
								  Optional<TransportMedium.State> movement)
	{
		return new TransportCargo(cargo.id(), resource, cargo.origin(), recipient, cargo.position(), cargo.priority(),
				cargo.returning(), cargo.history(), movement);
	}

	record Movement(TransportCargo before, Motion motion)
	{
		Vec3 start()
		{
			return this.before.position().position();
		}

		Vec3 velocity()
		{
			return ((Flight)this.before.movement().orElseThrow()).velocity();
		}

		double stopTime()
		{
			return this.motion.capture().map(BallisticSweep.Capture :: time).
					orElseGet(() -> this.motion.hit().map(BallisticSweep.Hit :: time).orElse(1d));
		}

		Vec3 at(double time)
		{
			return start().add(velocity().scale(time));
		}
	}

	private record Collision(UUID other, Vec3 normal, double speed, double at)
	{
	}

	private record Pair(Movement first, Movement second, double at)
	{
	}

	private record Charge(long fireAt, Vec3 velocity)
	{
	}

	private record Shot(TransportCargo cargo, boolean liquid, Optional<TransportResource> remainder)
	{
		Vec3 velocity()
		{
			return ((Flight)this.cargo.movement().orElseThrow()).velocity();
		}
	}
}
