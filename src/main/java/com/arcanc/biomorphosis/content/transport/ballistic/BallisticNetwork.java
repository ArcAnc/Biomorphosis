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
import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticFlight;
import com.arcanc.biomorphosis.content.registration.DataComponentsReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticData.Organ;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Flight;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Motion;
import com.arcanc.biomorphosis.content.transport.interaction.BlockActions;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.vessel.SpleenInventory;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.EXECUTE;
import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.SIMULATE;

public final class BallisticNetwork
{
	public static final int MAX_FLIGHTS = 128;
	static final int ORGAN_INTERVAL = 20;
	public static final int FLUID_LIMIT = 8000;
	public static final int ITEM_LIMIT = 64;
	static final int ORGAN_CHECKS_PER_TICK = 8;
	private static final Map<ServerLevel, BallisticNetwork> LEVELS = new HashMap<>();

	final ServerLevel level;
	final BallisticData data;
	private static final int MAX_WAITING_PER_LAUNCHER = 8;
	private final LinkedHashMap<Long, SequencedSet<UUID>> waitingByChunk = new LinkedHashMap<>();
	private final Map<BlockPos, Integer> waitingByLauncher = new HashMap<>();
	private final BallisticReactions reactions;
	private final Map<BlockPos, TransportDomain> requests = new LinkedHashMap<>();
	private final Map<TransportDomain, Long> lastCharge = new HashMap<>();
	private long chargeSequence;
	private final Map<BlockPos, Charge> charges = new LinkedHashMap<>();

	private BallisticNetwork(ServerLevel level)
	{
		this.level = level;
		this.data = BallisticData.get(level);
		SpleenInventory.reconcile(level, this.data.spleens, this :: releaseSpleen);
		this.reactions = new BallisticReactions(this);
		this.data.waiting.forEach((id, chunk) -> indexWaiting(this.data.cargoes.get(id), chunk));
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
		NeoForge.EVENT_BUS.addListener(BallisticNetwork :: schedule);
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
		{
			LEVELS.remove(level);
			if (level.dimension() == Level.OVERWORLD)
				TransportDomainResolver.clear(level.getServer());
		}
	}

	public Organ organ(BlockPos pos)
	{
		BallisticData.Organ state = this.data.organs.get(pos);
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

	public boolean configure(BlockPos launcher, BlockPos receiver, boolean high)
	{
		return configure(launcher, receiver, ShellProfile.STANDARD, high);
	}

	public boolean configure(BlockPos launcher, BlockPos receiver, ResourceLocation profile, boolean high)
	{
		if (ShellProfile.get(this.level, profile).isEmpty() || !live(launcher, true) || !live(receiver, false) || !organSlot(launcher) ||
				launcher.distSqr(receiver) > 48 * 48 || launcher.equals(receiver))
			return false;
		this.data.put(organ(launcher).configured(receiver, profile, high));
		return true;
	}

	public Optional<Vec3> aim(BlockPos launcher)
	{
		return organ(launcher).velocity();
	}

	public boolean aim(BlockPos launcher, Vec3 velocity, ResourceLocation profile)
	{
		if (!BallisticMedium.validVelocity(velocity) || !live(launcher, true) || !organSlot(launcher) ||
				ShellProfile.get(this.level, profile).isEmpty())
			return false;
		this.data.put(organ(launcher).aimed(velocity, profile));
		if (this.level.getBlockEntity(launcher) instanceof BioBallisticOrganBlockEntity entity)
			entity.aim(velocity);
		return true;
	}

	public boolean aim(BlockPos launcher, Vec3 velocity)
	{
		return aim(launcher, velocity, organ(launcher).profile());
	}

	public boolean settings(BlockPos pos, LaunchSettings settings)
	{
		if (!live(pos, true) || !organSlot(pos))
			return false;
		this.data.put(organ(pos).withSettings(settings));
		return true;
	}

	private static boolean penetrationEnabled()
	{
		return Boolean.parseBoolean(System.getProperty("biomorphosis.ballistics.penetration", "true"));
	}

	public LaunchSettings.Snapshot snapshot(BlockPos pos)
	{
		BallisticData.Organ organ = organ(pos);
		Optional<ShellProfile> profile = ShellProfile.get(this.level, organ.profile());
		double speed = organ.velocity().or(() -> organ.receiver().filter(target -> live(target, false)).
				flatMap(target -> BallisticMedium.trajectory(this.level, BallisticSweep.pivot(pos), target, organ.high(), pos))).
				map(Vec3 :: length).orElse(0d);
		return new LaunchSettings.Snapshot(organ.settings(), buffer(organ, false, profile), buffer(organ, true, profile),
				organ.fluidNext(), speed, penetrationEnabled() && organ.profile().equals(ShellProfile.STANDARD) &&
				profile.filter(shell -> !shell.permeable()).isPresent());
	}

	private LaunchSettings.Buffer buffer(Organ organ, boolean liquid, Optional<ShellProfile> profile)
	{
		TransportResource stock = organ.resource(liquid).orElse(null);
		if (stock == null)
			return LaunchSettings.Buffer.EMPTY;
		TransportDefinitions definitions = TransportDefinitions.get(this.level);
		int capacity = profile.map(shell -> shotCapacity(definitions, shell, stock, liquid)).orElse(0);
		return new LaunchSettings.Buffer(stock.displayName(), stock.amount(), capacity, definitions.masses(stock, Optional.of(organ.profile())));
	}

	private static int shotCapacity(TransportDefinitions definitions, ShellProfile profile, TransportResource stock, boolean liquid)
	{
		int limit = Math.min(stock.maxAmount(), liquid ? FLUID_LIMIT : ITEM_LIMIT);
		return Math.min(limit, (int)Math.floor(profile.capacity() / definitions.unitVolume(stock)));
	}

	public boolean phase(BlockPos launcher)
	{
		return ShellProfile.get(this.level, organ(launcher).profile()).map(ShellProfile :: portal).orElse(false);
	}

	private static boolean liquid(TransportResource resource)
	{
		return resource.type() == TransportReg.FLUID.get();
	}

	public int insert(BlockPos pos, TransportResource resource, boolean simulate, boolean movingWhole)
	{
		boolean liquid = liquid(resource);
		if (!this.data.writable || (!liquid && resource.type() != TransportReg.ITEM.get()) || !organSlot(pos))
			return 0;
		BallisticData.Organ organ = organ(pos);
		Optional<TransportResource> existing = organ.resource(liquid);
		if (existing.isEmpty() && !movingWhole && this.data.resources() >= BallisticData.MAX_RESOURCES)
			return 0;
		int accepted = accepted(existing, resource);
		if (movingWhole && accepted != resource.amount())
			return 0;
		if (!simulate && accepted > 0)
			this.data.put(organ.withResource(liquid, Optional.of(resource.withAmount(existing.map(TransportResource :: amount).orElse(0) + accepted))));
		return accepted;
	}

	private static int accepted(Optional<TransportResource> existing, TransportResource resource)
	{
		if (existing.filter(stock -> !stock.sameVariant(resource)).isPresent())
			return 0;
		int limit = Math.min(resource.maxAmount(), liquid(resource) ? FLUID_LIMIT : ITEM_LIMIT);
		int stored = existing.map(TransportResource :: amount).orElse(0);
		return Math.clamp(limit - stored, 0, resource.amount());
	}

	public Optional<TransportResource> extract(BlockPos pos, boolean liquid, int amount, boolean simulate)
	{
		if (!this.data.writable || amount <= 0)
			return Optional.empty();
		BallisticData.Organ organ = organ(pos);
		return organ.resource(liquid).map(resource ->
		{
			TransportResource.Split split = resource.split(Math.min(amount, resource.amount()));
			if (!simulate)
				this.data.put(organ.withResource(liquid, split.remainder()));
			return split.taken();
		});
	}

	public void removeOrgan(BlockPos pos)
	{
		this.charges.remove(pos);
		this.requests.remove(pos);
		if (!this.data.writable)
			return;
		BallisticData.Organ organ = this.data.removeOrgan(pos);
		if (organ == null)
			return;
		organ.items().ifPresent(resource -> hold(pos, resource));
		organ.fluid().ifPresent(resource -> hold(pos, resource));
		if (organ.storedSugar() > 0)
			Block.popResource(this.level, pos, new ItemStack(Items.SUGAR, organ.storedSugar()));
		this.data.setDirty();
	}

	private Optional<UUID> owner(BlockPos pos)
	{
		return this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity organ ? organ.owner() : Optional.empty();
	}

	private void hold(BlockPos pos, TransportResource resource)
	{
		Optional<UUID> owner = owner(pos);
		TransportCargo.Origin origin = new TransportCargo.Origin(location(Vec3.atCenterOf(pos)), Optional.empty(), owner,
				TransportDomainResolver.resolve(this.level, pos, owner));
		TransportCargo cargo = TransportCargo.create(resource, origin, Optional.empty(), 0);
		this.data.cargoes.put(cargo.id(), cargo);
		Database.LOGGER.debug("Retained ballistic resource {} at {}", cargo.id(), pos);
	}

	public Optional<TransportCargo> cargo(UUID id)
	{
		return Optional.ofNullable(this.data.cargoes.get(id));
	}

	public List<TransportCargo> held()
	{
		return this.data.cargoes.values().stream().filter(cargo -> cargo.movement().isEmpty()).toList();
	}

	public CargoRecovery spleens()
	{
		return this.data.spleens;
	}

	public boolean storeInSpleen(UUID node, int slot, TransportCargo cargo)
	{
		if (this.data.cargoes.get(cargo.id()) != cargo || !SpleenInventory.canStore(this.level, node, slot, cargo) ||
				!this.data.spleens.store(node, slot, cargo))
			return false;
		this.data.cargoes.remove(cargo.id());
		return true;
	}

	public void releaseSpleen(UUID node)
	{
		for (TransportCargo cargo : this.data.spleens.release(node))
			this.data.cargoes.put(cargo.id(), cargo);
	}

	public boolean recover(UUID id, TransportEndpoint endpoint)
	{
		TransportCargo cargo = this.data.cargoes.get(id);
		if (cargo == null)
			return false;
		Optional<TransportResource> remainder = this.data.spleens.transfer(cargo, () -> recoverAt(cargo, endpoint));
		if (remainder.filter(resource -> resource.amount() == cargo.resource().amount()).isPresent())
			return false;
		keepRemainder(cargo, remainder);
		return true;
	}

	private Optional<TransportResource> recoverAt(TransportCargo cargo, TransportEndpoint endpoint)
	{
		if (!endpoint.available(this.level))
			return Optional.of(cargo.resource());
		// A move within the ledger may use the slot being vacated by this cargo.
		if (endpoint instanceof BlockTransportEndpoint block && live(block.block().pos(), false) &&
				block.side().getAxis().isHorizontal() && endpoint.resourceTypes().contains(cargo.resource().type()))
			return cargo.resource().reducedBy(insert(block.block().pos(), cargo.resource(), false, true));
		return endpoint.insert(this.level, cargo.resource(), EXECUTE);
	}

	private void keepRemainder(TransportCargo cargo, Optional<TransportResource> remainder)
	{
		if (remainder.isEmpty())
			this.data.cargoes.remove(cargo.id());
		else
			this.data.cargoes.put(cargo.id(), rewrite(cargo, remainder.get(), cargo.recipient(), Optional.empty()));
		this.data.setDirty();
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
		if (this.data.cargoes.get(cargo.id()) != cargo || !canCatch(pos, cargo) ||
				insert(pos, cargo.resource(), false, true) != cargo.resource().amount())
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
		Optional<TransportResource> existing = organ(pos).resource(liquid);
		if (existing.filter(resource -> resource.amount() >= Math.min(limit, resource.maxAmount())).isPresent())
			return;
		ResourcePredicate predicate = existing.<ResourcePredicate>map(ResourcePredicates.Sample :: new).orElse(ResourcePredicates.Any.INSTANCE);
		for (Direction direction : Direction.Plane.HORIZONTAL)
		{
			BlockTransportEndpoint source = adjacentStorage(pos, direction, liquid).orElse(null);
			if (source == null)
				continue;
			Optional<TransportResource> simulated = source.extract(this.level, predicate, limit, SIMULATE);
			if (simulated.isEmpty())
				continue;
			TransportResource offer = simulated.get();
			int capacity = insert(pos, offer, true, false);
			if (capacity <= 0)
				continue;
			Optional<UUID> owner = owner(pos);
			TransportCargo.Origin origin = new TransportCargo.Origin(source.connection(), Optional.of(source), owner,
					TransportDomainResolver.resolve(this.level, pos, owner));
			Optional<TransportResource> actual = source.extract(this.level, new ResourcePredicates.Sample(offer), capacity, EXECUTE);
			if (actual.isEmpty())
				continue;
			TransportResource resource = actual.get();
			int stored = resource.amount() <= capacity && offer.sameVariant(resource) && live(pos, true) ?
					insert(pos, resource, false, true) : 0;
			if (stored < resource.amount())
			{
				TransportCargo retained = TransportCargo.create(resource.reducedBy(stored).orElseThrow(), origin, Optional.empty(), 0);
				this.data.cargoes.put(retained.id(), retained);
				this.data.setDirty();
				keepRemainder(retained, this.data.spleens.transfer(retained, () ->
						source.returnResource(this.level, retained.resource(), EXECUTE)));
			}
			return;
		}
	}

	private void pushPayload(BlockPos pos, boolean liquid)
	{
		Optional<TransportResource> stock = organ(pos).resource(liquid);
		if (stock.isEmpty())
			return;
		TransportResource resource = stock.get();
		for (Direction direction : Direction.Plane.HORIZONTAL)
		{
			BlockTransportEndpoint destination = adjacentStorage(pos, direction, liquid).orElse(null);
			if (destination == null)
				continue;
			Optional<TransportResource> remainder = destination.insert(this.level, resource, EXECUTE);
			if (remainder.filter(left -> left.amount() == resource.amount()).isPresent())
				continue;
			this.data.put(organ(pos).withResource(liquid, remainder));
			return;
		}
	}

	private @Nullable Shot prepareShot(Organ organ)
	{
		if (waitingAt(organ.pos()) >= MAX_WAITING_PER_LAUNCHER)
			return null;
		BlockPos receiverPos = organ.receiver().orElse(null);
		ShellProfile profile = ShellProfile.get(this.level, organ.profile()).orElse(null);
		if (profile == null || organ.velocity().isEmpty() && (receiverPos == null || !live(receiverPos, false)))
			return null;
		boolean liquid = organ.fluidNext();
		BallisticNetwork.Shot shot = prepareShot(organ, profile, liquid);
		return shot != null ? shot : prepareShot(organ, profile, !liquid);
	}

	private @Nullable Shot prepareShot(Organ organ, ShellProfile profile, boolean liquid)
	{
		TransportResource stock = organ.resource(liquid).orElse(null);
		if (stock == null)
			return null;
		TransportDefinitions definitions = TransportDefinitions.get(this.level);
		int amount = Math.min(stock.amount(), shotCapacity(definitions, profile, stock, liquid));
		double mass = organ.settings().mass() == 0 ? 0 : definitions.masses(stock, Optional.of(organ.profile())).total(amount);
		if (!organ.settings().accepts(liquid, amount, mass))
			return null;
		if (amount < stock.amount() && this.data.resources() >= BallisticData.MAX_RESOURCES)
			return null;
		Optional<UUID> owner = owner(organ.pos());
		TransportCargo.Origin origin = new TransportCargo.Origin(location(BallisticSweep.pivot(organ.pos())),
				Optional.of(endpoint(organ.pos(), liquid, Direction.NORTH)), owner,
				TransportDomainResolver.resolve(this.level, organ.pos(), owner));
		Optional<TransportEndpoint> receiver = organ.receiver().<TransportEndpoint>map(pos -> endpoint(pos, liquid, Direction.NORTH));
		TransportResource.Split split = stock.split(amount);
		TransportCargo cargo = TransportCargo.create(split.taken(), origin, receiver, 0);
		BallisticMedium medium = TransportReg.BALLISTIC.get();
		BallisticMedium.PathChecks checks = new BallisticMedium.PathChecks();
		Optional<TransportCargo> fired = medium.start(this.level, cargo, new TransportMedium.Launch(receiver,
				organ.velocity().orElse(organ.high() ? new Vec3(0, 1, 0) : Vec3.ZERO)), checks);
		return fired.map(shot -> new Shot(shot, liquid, split.remainder(), organ, definitions, checks)).orElse(null);
	}

	private boolean reusable(Organ organ, Shot shot)
	{
		// Organ records are replaced on every stock, settings or aim change.
		TransportCargo cargo = shot.cargo();
		if (organ != shot.source() || TransportDefinitions.get(this.level) != shot.definitions() ||
				waitingAt(organ.pos()) >= MAX_WAITING_PER_LAUNCHER ||
				shot.remainder().isPresent() && this.data.resources() >= BallisticData.MAX_RESOURCES ||
				!cargo.origin().position().isAvailable(this.level) || organ.receiver().filter(pos -> !live(pos, false)).isPresent())
			return false;
		Optional<UUID> owner = owner(organ.pos());
		Flight flight = (Flight)cargo.movement().orElseThrow();
		return owner.equals(cargo.origin().owner()) &&
				TransportDomainResolver.resolve(this.level, organ.pos(), owner).equals(cargo.origin().domain()) &&
				ShellProfile.get(this.level, organ.profile()).filter(flight.profile() :: equals).isPresent() &&
				shot.checks().valid(this.level, cargo);
	}

	private void finishCharges(long time)
	{
		int free = MAX_FLIGHTS - flights();
		Iterator<Map.Entry<BlockPos, BallisticNetwork.Charge>> iterator = this.charges.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<BlockPos, BallisticNetwork.Charge> entry = iterator.next();
			BallisticNetwork.Charge charge = entry.getValue();
			if (charge.fireAt() > time)
				continue;
			BlockPos pos = entry.getKey();
			if (!live(pos, true) || !(this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity launcher))
			{
				iterator.remove();
				continue;
			}
			BallisticData.Organ organ = organ(pos);
			Shot shot = null;
			if (free > 0)
				shot = reusable(organ, charge.shot()) ? charge.shot() : prepareShot(organ);
			if (shot == null || !shot.cargo().origin().domain().equals(charge.domain()))
			{
				launcher.stopCharging();
				iterator.remove();
				continue;
			}
			Vec3 velocity = shot.velocity();
			if (!charge.shot().velocity().equals(velocity))
			{
				entry.setValue(new Charge(time + BioBallisticOrganBlockEntity.CHARGE_TICKS, shot));
				launcher.charge(velocity);
				continue;
			}
			this.data.put(organ.launched(shot.liquid(), shot.remainder()));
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
		for (BlockPos pos : this.data.serviceBatch(time))
		{
			if (live(pos, false))
			{
				pushPayload(pos, false);
				pushPayload(pos, true);
				continue;
			}
			BallisticData.Organ organ = organ(pos);
			if (!live(pos, true) || organ.velocity().isEmpty() && organ.receiver().filter(receiver -> live(receiver, false)).isEmpty())
				continue;
			pullPayload(pos, false);
			pullPayload(pos, true);
			if (free <= 0 || this.charges.containsKey(pos) ||
					!(this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity launcher) || launcher.recovering())
				continue;
			this.requests.put(pos, TransportDomainResolver.resolve(this.level, pos, owner(pos)));
		}
	}

	private static int limit(String name, int fallback)
	{
		return Math.clamp(Integer.getInteger("biomorphosis.ballistics." + name, fallback), 1, BallisticData.MAX_RESOURCES);
	}

	private static final int DOMAIN_FLIGHTS = limit("flights", 64);
	private static final int DOMAIN_WAITING = limit("waiting", 32);
	private static final int DOMAIN_CHARGES = limit("charges", 16);
	private static final int DOMAIN_RECORDS = limit("records", 256);
	private static final int DOMAIN_HELD = limit("held", 128);
	private static final int STARTS = limit("starts", 4);
	private static final int LOCAL_CHARGES = limit("localCharges", 8);

	private static final class Usage
	{
		private int active;
		private int charging;
		private int waiting;
		private int records;
		private int starts;

		private boolean available(TransportDomain domain)
		{
			return this.active + this.charging < flightLimit(domain) && this.charging < DOMAIN_CHARGES && this.waiting < DOMAIN_WAITING &&
					this.records + this.charging < Math.min(DOMAIN_RECORDS, DOMAIN_HELD) && this.starts < STARTS;
		}
	}

	private record Request(BallisticNetwork network, BlockPos pos)
	{
	}

	private record Budget(int free, Map<TransportDomain, Usage> usage, Map<GlobalPos, Integer> local)
	{
	}

	private Budget budget()
	{
		HashMap<TransportDomain, BallisticNetwork.Usage> usage = new HashMap<TransportDomain, Usage>();
		HashMap<GlobalPos, Integer> local = new HashMap<GlobalPos, Integer>();
		int free = MAX_FLIGHTS;
		for (ServerLevel level : this.level.getServer().getAllLevels())
		{
			BallisticNetwork network = get(level);
			for (TransportCargo cargo : network.data.cargoes.values())
			{
				BallisticNetwork.Usage count = usage.computeIfAbsent(cargo.origin().domain(), ignored -> new Usage());
				count.records++;
				if (network.data.waiting.containsKey(cargo.id()))
					count.waiting++;
				else if (cargo.movement().isPresent())
				{
					count.active++;
					free--;
				}
			}
			for (Map.Entry<BlockPos, BallisticNetwork.Charge> entry : network.charges.entrySet())
			{
				usage.computeIfAbsent(entry.getValue().domain(), ignored -> new Usage()).charging++;
				local.merge(network.region(entry.getKey()), 1, Integer :: sum);
				free--;
			}
		}
		return new Budget(free, usage, local);
	}

	boolean admitsProducts(List<TransportCargo> products, Map<UUID, Optional<TransportCargo>> changes)
	{
		if (products.isEmpty())
			return true;
		BallisticNetwork.Budget budget = budget();
		int free = budget.free();
		for (Map.Entry<UUID, Optional<TransportCargo>> change : changes.entrySet())
			if (change.getValue().isEmpty())
			{
				TransportCargo source = this.data.cargoes.get(change.getKey());
				BallisticNetwork.Usage count = budget.usage().get(source.origin().domain());
				count.records--;
				if (source.movement().isPresent() && !this.data.waiting.containsKey(source.id()))
				{
					count.active--;
					free++;
				}
			}
		for (TransportCargo product : products)
		{
			TransportDomain domain = product.origin().domain();
			BallisticNetwork.Usage count = budget.usage().computeIfAbsent(domain, ignored -> new Usage());
			if (++count.records + count.charging > Math.min(DOMAIN_RECORDS, DOMAIN_HELD))
				return false;
			if (product.movement().isPresent() && (--free < 0 || ++count.active + count.charging > flightLimit(domain)))
				return false;
		}
		return true;
	}

	private static int flightLimit(TransportDomain domain)
	{
		return domain.equals(TransportDomain.NEUTRAL) ? Math.min(16, DOMAIN_FLIGHTS) : DOMAIN_FLIGHTS;
	}

	/** Rebuild from all dimensional ledgers before awarding any new reservations. */
	private static void schedule(ServerTickEvent.Post event)
	{
		BallisticNetwork root = get(event.getServer().overworld());
		LinkedHashMap<TransportDomain, ArrayDeque<BallisticNetwork.Request>> queues = new LinkedHashMap<TransportDomain, ArrayDeque<Request>>();
		for (ServerLevel level : event.getServer().getAllLevels())
		{
			BallisticNetwork network = get(level);
			network.requests.forEach((pos, domain) ->
					queues.computeIfAbsent(domain, ignored -> new ArrayDeque<>()).addLast(new Request(network, pos)));
			network.requests.clear();
		}
		if (queues.isEmpty())
			return;
		BallisticNetwork.Budget budget = root.budget();
		Map<GlobalPos, Integer> local = budget.local();
		Map<TransportDomain, BallisticNetwork.Usage> usage = budget.usage();
		int free = budget.free();
		ArrayDeque<TransportDomain> order = new ArrayDeque<>(queues.keySet().stream().
				sorted(Comparator.comparingLong(domain -> root.lastCharge.getOrDefault(domain, 0L))).toList());
		while (free > 0 && !order.isEmpty())
		{
			TransportDomain domain = order.removeFirst();
			BallisticNetwork.Usage count = usage.computeIfAbsent(domain, ignored -> new Usage());
			if (!count.available(domain) || free <= 4 && count.active + count.charging > 0)
				continue;
			ArrayDeque<BallisticNetwork.Request> queue = queues.get(domain);
			BallisticNetwork.Request request = queue.removeFirst();
			if (!queue.isEmpty())
				order.addLast(domain);
			BallisticNetwork network = request.network();
			GlobalPos region = network.region(request.pos());
			if (local.getOrDefault(region, 0) >= LOCAL_CHARGES || !network.startCharge(request.pos(), domain))
				continue;
			local.merge(region, 1, Integer :: sum);
			count.charging++;
			count.starts++;
			free--;
			root.lastCharge.put(domain, ++root.chargeSequence);
		}
		root.lastCharge.keySet().retainAll(usage.keySet());
	}

	private GlobalPos region(BlockPos pos)
	{
		return GlobalPos.of(this.level.dimension(), new BlockPos(pos.getX() >> 4, 0, pos.getZ() >> 4));
	}

	private boolean startCharge(BlockPos pos, TransportDomain domain)
	{
		if (!live(pos, true) || this.charges.containsKey(pos) ||
				!(this.level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity launcher) || launcher.recovering())
			return false;
		BallisticNetwork.Shot shot = prepareShot(organ(pos));
		if (shot == null || !shot.cargo().origin().domain().equals(domain) ||
				shot.remainder().isPresent() && this.data.resources() + this.charges.size() >= BallisticData.MAX_RESOURCES)
			return false;
		Vec3 velocity = shot.velocity();
		this.charges.put(pos, new Charge(this.level.getGameTime() + BioBallisticOrganBlockEntity.CHARGE_TICKS, shot));
		launcher.charge(velocity);
		return true;
	}

	// A phase shell only uses already loaded, aligned portal pairs. Never ask PortalForcer to locate or create a portal.
	private boolean transfer(Movement move, TransportCargo cargo, Flight flight)
	{
		if (this.level.dimension() != Level.OVERWORLD && this.level.dimension() != Level.NETHER)
			return false;
		Vec3 from = move.before().position().position();
		Vec3 to = cargo.position().position();
		BlockPos entry = BallisticSweep.portalEntry(this.level, from, to).map(BlockPos :: containing).orElse(null);
		if (entry == null)
			return false;
		ServerLevel other = this.level.getServer().getLevel(this.level.dimension() == Level.NETHER ? Level.OVERWORLD : Level.NETHER);
		if (other == null)
			return false;
		double scale = DimensionType.getTeleportationScale(this.level.dimensionType(), other.dimensionType());
		BlockPos center = BlockPos.containing((entry.getX() + 0.5) * scale, entry.getY(), (entry.getZ() + 0.5) * scale);
		for (BlockPos cursor : BlockPos.withinManhattan(center, 4, 2, 4))
		{
			BlockState portal = LoadedBlockShapes.state(other, cursor).orElse(null);
			if (portal == null || !portal.is(Blocks.NETHER_PORTAL))
				continue;
			Vec3 speed = flight.velocity();
			Direction side = portal.getValue(NetherPortalBlock.AXIS) == Direction.Axis.X ?
					(speed.z < 0 ? Direction.NORTH : Direction.SOUTH) : (speed.x < 0 ? Direction.WEST : Direction.EAST);
			BlockPos exit = cursor.relative(side);
			Vec3 at = Vec3.atCenterOf(exit);
			if (!other.isInWorldBounds(exit) || !other.isAreaLoaded(exit, 1) || !other.getWorldBorder().isWithinBounds(exit) ||
					!other.noCollision(AABB.ofSize(at, 0.28, 0.28, 0.28)) || other.getBlockState(exit).is(Blocks.NETHER_PORTAL))
				continue;
			BallisticNetwork target = get(other);
			return this.data.transferTo(target.data, cargo, target.location(at), this.level.getServer().getTickCount());
		}
		return false;
	}

	private void indexWaiting(TransportCargo cargo, long chunk)
	{
		if (!this.waitingByChunk.computeIfAbsent(chunk, ignored -> new LinkedHashSet<>()).add(cargo.id()))
			return;
		if (cargo.origin().endpoint().orElse(null) instanceof BlockTransportEndpoint endpoint &&
				endpoint.block().dimension().equals(this.level.dimension()))
			this.waitingByLauncher.merge(endpoint.block().pos(), 1, Integer :: sum);
	}

	void waitFor(TransportCargo cargo, long chunk)
	{
		if (!this.data.writable || this.data.cargoes.get(cargo.id()) != cargo || !(cargo.movement().orElse(null) instanceof Flight) ||
				this.data.waiting.putIfAbsent(cargo.id(), chunk) != null)
			return;
		indexWaiting(cargo, chunk);
		this.data.setDirty();
	}

	int waitingAt(BlockPos launcher)
	{
		return this.waitingByLauncher.getOrDefault(launcher, 0);
	}

	void resume(UUID id)
	{
		if (this.data.waiting.containsKey(id))
			resume(id, budget());
	}

	private boolean resume(UUID id, Budget budget)
	{
		TransportCargo cargo = this.data.cargoes.get(id);
		TransportDomain domain = cargo.origin().domain();
		Usage count = budget.usage().get(domain);
		if (budget.free() <= 0 || count.active + count.charging >= flightLimit(domain))
			return false;
		Flight flight = (Flight)cargo.movement().orElseThrow();
		Vec3 from = cargo.position().position();
		ChunkPos missing = BallisticSweep.missingChunk(this.level, from, from.add(flight.velocity()));
		if (missing != null)
		{
			if (this.data.waiting.get(id) != missing.toLong())
			{
				unindexWaiting(id);
				waitFor(cargo, missing.toLong());
			}
			return false;
		}
		unindexWaiting(id);
		count.active++;
		return true;
	}

	void unindexWaiting(UUID id)
	{
		Long chunk = this.data.waiting.remove(id);
		if (chunk == null)
			return;
		SequencedSet<UUID> ids = this.waitingByChunk.get(chunk);
		ids.remove(id);
		if (ids.isEmpty())
			this.waitingByChunk.remove(chunk);
		TransportCargo cargo = this.data.cargoes.get(id);
		if (cargo.origin().endpoint().orElse(null) instanceof BlockTransportEndpoint endpoint &&
				endpoint.block().dimension().equals(this.level.dimension()))
			this.waitingByLauncher.computeIfPresent(endpoint.block().pos(), (pos, count) -> count == 1 ? null : count - 1);
		this.data.setDirty();
	}

	private void resumeWaiting()
	{
		BallisticNetwork.Budget usage = budget();
		int free = usage.free();
		int budget = Math.min(16, this.waitingByChunk.size());
		while (budget-- > 0 && free > 0)
		{
			Map.Entry<Long, SequencedSet<UUID>> entry = this.waitingByChunk.firstEntry();
			ChunkPos chunk = new ChunkPos(entry.getKey());
			SequencedSet<UUID> ids = entry.getValue();
			if (this.level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null)
			{
				UUID id = ids.getFirst();
				if (resume(id, usage))
					free--;
				else if (ids.contains(id))
					ids.addLast(id);
			}
			if (!ids.isEmpty())
				this.waitingByChunk.putLast(entry.getKey(), ids);
		}
	}

	int flights()
	{
		return this.data.flights();
	}

	private void tick()
	{
		if (!this.data.writable)
			return;
		int tick = this.level.getServer().getTickCount();
		this.data.beginTick(tick);
		if (!this.waitingByChunk.isEmpty())
			resumeWaiting();
		ArrayList<BallisticNetwork.Movement> moves = new ArrayList<Movement>();
		for (TransportCargo cargo : this.data.cargoes.values())
			if (!this.data.waiting.containsKey(cargo.id()) && !this.reactions.deferred(cargo.id()) &&
					cargo.movement().orElse(null) instanceof Flight flight &&
					!this.data.arrived(cargo.id(), tick))
			{
				BallisticMedium.Motion motion = flight.medium().move(this.level, cargo, flight);
				if (motion.step().sweep().size() > 1)
					moves.add(new Movement(cargo, motion));
				else
				{
					Vec3 from = cargo.position().position();
					ChunkPos missing = BallisticSweep.missingChunk(this.level, from, from.add(flight.velocity()));
					if (missing != null)
						waitFor(cargo, missing.toLong());
				}
			}
		ArrayList<InteractionContact> samples = new ArrayList<InteractionContact>();
		// Resolve using pre-tick positions and clips before updating either of the two owners.
		Map<UUID, BallisticNetwork.Collision> collisions = pairCollisions(moves);
		HashMap<UUID, TransportCargo> moments = new HashMap<UUID, TransportCargo>();
		for (BallisticNetwork.Movement move : moves)
		{
			BallisticNetwork.Collision collision = collisions.get(move.before().id());
			TransportCargo cargo = collision == null ? move.before().advanced(move.motion().step()) : collide(move, collision);
			this.data.cargoes.put(cargo.id(), cargo);
			this.data.setDirty();
			moments.put(cargo.id(), cargo);
		}
		for (BallisticNetwork.Movement move : moves)
		{
			TransportCargo cargo = moments.get(move.before().id());
			BallisticNetwork.Collision collision = collisions.get(cargo.id());
			this.reactions.observe(move, cargo, Optional.ofNullable(collision).map(Collision :: at), samples);
			if (collision != null)
			{
				TransportCargo other = moments.get(collision.other());
				if (cargo.id().compareTo(other.id()) < 0)
					samples.add(this.reactions.contact(cargo, cargo.position().position().lerp(other.position().position(), 0.5),
							List.of(other), List.of()));
			}
		}
		this.reactions.process(samples);
		HashSet<UUID> caught = new HashSet<UUID>();
		for (BallisticNetwork.Movement move : moves)
		{
			TransportCargo cargo = this.data.cargoes.get(move.before().id());
			if (cargo == null || cargo.movement().isEmpty())
				continue;
			BallisticMedium.Flight flight = (Flight)cargo.movement().orElseThrow();
			if (!collisions.containsKey(cargo.id()) && sameFlight(cargo, moments.get(cargo.id())) &&
					flight.shell().filter(ShellProfile.STANDARD :: equals).isPresent() && !flight.exposed())
			{
				BallisticImpactResolver.Impact impact = BallisticImpactResolver.select(move, Optional.empty()).orElse(null);
				if (impact != null && penetrate(impact, cargo, flight))
					continue;
				if (impact != null && this.reactions.impact(impact, cargo))
				{
					TransportCargo remaining = this.data.cargoes.get(cargo.id());
					if (remaining != null)
						finish(remaining);
					continue;
				}
				if (impact != null)
					BallisticImpactResolver.kinetic(this.level, impact);
			}
			if (flight.profile().portal() && flight.integrity() > 0 && flight.age() < BallisticMedium.MAX_AGE && !collisions.containsKey(cargo.id()) &&
					sameFlight(cargo, moments.get(cargo.id())) && transfer(move, cargo, flight))
				continue;
			TransportCargo moment = moments.get(cargo.id());
			boolean physical = !collisions.containsKey(cargo.id()) && cargo.movement().equals(moment.movement()) &&
					cargo.position().equals(moment.position());
			Motion motion = move.motion();
			if (physical && motion.capture().isPresent())
			{
				if (catchCargo(motion.capture().get().pos(), cargo))
				{
					caught.add(cargo.id());
					continue;
				}
				// A reaction or a block callback can invalidate admission after the sweep.
				motion = Objects.requireNonNull(motion.bypass());
				flight = motion.step().state();
				cargo = cargo.revise(cargo.resource(), cargo.recipient(), location(motion.step().sweep().getLast()),
						cargo.returning(), Optional.of(flight));
				this.data.cargoes.put(cargo.id(), cargo);
				moments.put(cargo.id(), cargo);
			}
			BallisticMedium.Flight before = (Flight)move.before().movement().orElseThrow();
			if (flight.age() >= BallisticMedium.MAX_AGE || before.integrity() > 0 && flight.integrity() <= 0 ||
					physical && motion.step().arrived())
				finish(cargo);
		}
		if (!moves.isEmpty() && !this.level.players().isEmpty())
			sendFlights(moves, moments, caught);
		serviceOrgans();
	}

	private static final int DOMAIN_BREAKS = limit("domainBreaks", 2);
	private static final int SERVER_BREAKS = limit("serverBreaks", 8);
	static final double GLASS_COST = 2;
	private final Map<TransportDomain, Integer> breaks = new HashMap<>();
	private int breakTick = -1;
	private int broken;

	private boolean penetrate(BallisticImpactResolver.Impact impact, TransportCargo cargo, Flight flight)
	{
		ServerPlayer player = cargo.origin().owner().map(this.level.getServer().getPlayerList() :: getPlayer).orElse(null);
		return player != null && penetrate(impact, cargo, flight, player);
	}

	boolean penetrate(BallisticImpactResolver.Impact impact, TransportCargo cargo, Flight flight, ServerPlayer player)
	{
		if (!penetrationEnabled() || !impact.cargo().id().equals(cargo.id()) ||
				cargo.movement().filter(flight :: equals).isEmpty() || this.data.cargoes.get(cargo.id()) != cargo ||
				!(impact.target() instanceof InteractionParticipant.BlockView block) ||
				!block.state().is(BioBlockTags.BALLISTIC_FRAGILE) || block.state().hasBlockEntity() ||
				block.state().getDestroySpeed(this.level, block.pos()) < 0 || !block.present(this.level))
			return false;
		double energy = BallisticImpactResolver.energy(this.level, impact);
		if (energy <= GLASS_COST)
			return false;
		MinecraftServer server = this.level.getServer();
		if (cargo.origin().owner().filter(player.getUUID() :: equals).isEmpty() || player.level() != this.level || player.isSpectator() ||
				player.blockActionRestricted(this.level, block.pos(), player.gameMode.getGameModeForPlayer()) || !this.level.mayInteract(player, block.pos()) ||
				!this.level.getWorldBorder().isWithinBounds(block.pos()))
			return false;
		BallisticNetwork root = get(server.overworld());
		if (root.breakTick != server.getTickCount())
		{
			root.breakTick = server.getTickCount();
			root.breaks.clear();
			root.broken = 0;
		}
		TransportDomain domain = cargo.origin().domain();
		if (root.broken >= SERVER_BREAKS || root.breaks.getOrDefault(domain, 0) >= DOMAIN_BREAKS ||
				!BlockActions.mayBreak(this.level, block.pos(), block.state(), player) || this.data.cargoes.get(cargo.id()) != cargo ||
				!this.level.destroyBlock(block.pos(), true, player))
			return false;
		root.broken++;
		root.breaks.merge(domain, 1, Integer :: sum);
		double lost = impact.normalSpeed() * (1 - Math.sqrt(1 - GLASS_COST / energy));
		Vec3 velocity = BallisticMedium.nextVelocity(impact.incoming().add(impact.normal().scale(lost)));
		BallisticMedium.Flight next = new Flight(velocity, flight.shell(), flight.profile(), Math.max(0, impact.before() - 0.5), flight.age());
		TransportCargo updated = cargo.withMovement(next);
		this.data.cargoes.put(cargo.id(), updated);
		this.data.setDirty();
		if (next.integrity() == 0 || next.age() >= BallisticMedium.MAX_AGE)
			finish(updated);
		return true;
	}

	/** Remove the moving record before invoking callbacks. Only an undelivered remainder becomes recoverable. */
	void finish(TransportCargo cargo)
	{
		ServerPlayer owner = cargo.origin().owner().map(this.level.getServer().getPlayerList() :: getPlayer).orElse(null);
		finish(cargo, owner);
	}

	void finish(TransportCargo cargo, @Nullable ServerPlayer owner)
	{
		if (!this.data.writable || cargo.movement().isEmpty() || this.data.cargoes.get(cargo.id()) != cargo || this.data.waiting.containsKey(cargo.id()))
			return;
		this.data.cargoes.remove(cargo.id());
		this.data.setDirty();
		TransportLocation at = cargo.position();
		Optional<TransportResource> remainder = Optional.of(cargo.resource());
		try
		{
			if (!at.isAvailable(this.level) || !this.level.noCollision(AABB.ofSize(at.position(), 0.25, 0.25, 0.25)))
				return;
			if (cargo.resource() instanceof StackResources.Fluid fluid)
			{
				BlockPos pos = BlockPos.containing(at.position());
				if (owner != null && cargo.origin().owner().filter(owner.getUUID() :: equals).isPresent() &&
						owner.level() == this.level && !owner.isSpectator() &&
						!owner.blockActionRestricted(this.level, pos, owner.gameMode.getGameModeForPlayer()) && fluid.canReleaseAt(this.level, at) &&
						fluid.stack().getFluid() == net.minecraft.world.level.material.Fluids.WATER &&
						BlockActions.place(this.level, pos, Blocks.WATER.defaultBlockState(), owner))
					remainder = fluid.reducedBy(1000);
				if (remainder.orElse(null) instanceof StackResources.Fluid rest)
				{
					ItemStack shell = new ItemStack(ItemReg.CAPSULE_RESIDUE.get());
					shell.set(DataComponentsReg.FLUID_CAPSULE.get(),
							new FluidCapsuleItem.CapsuleContainer(rest.stack(), rest.amount()));
					if (new StackResources.Item(shell).release(this.level, at) == 1)
						remainder = Optional.empty();
				}
			}
			else if (cargo.resource() instanceof StackResources.Item item)
				remainder = item.reducedBy(item.release(this.level, at));
		}
		catch (RuntimeException error)
		{
			Database.LOGGER.error("Could not release ballistic cargo {}", cargo.id(), error);
		}
		finally
		{
			remainder.ifPresent(resource -> this.data.cargoes.put(cargo.id(),
					rewrite(cargo, resource, cargo.recipient(), Optional.empty())));
		}
	}

	/** Recording exposure alone must not prevent portal travel. */
	private static boolean sameFlight(TransportCargo current, TransportCargo moved)
	{
		return current == moved || current.resource() == moved.resource() && current.movement().equals(moved.movement()) &&
				current.position().equals(moved.position()) && current.recipient().equals(moved.recipient());
	}

	// Include the final segment even when a reaction or receiver consumes the cargo this tick.
	private void sendFlights(List<Movement> moves, Map<UUID, TransportCargo> moments, Set<UUID> caught)
	{
		ArrayList<S2CBallisticFlight.Segment> segments = new ArrayList<S2CBallisticFlight.Segment>(moves.size());
		for (BallisticNetwork.Movement move : moves)
		{
			// Only a successful catch pulls the capsule from the capture boundary into the cup.
			Vec3 end = caught.contains(move.before().id()) ? BallisticSweep.membrane(move.motion().capture().orElseThrow().pos()) :
					moments.get(move.before().id()).position().position();
			BallisticMedium.Flight flight = (Flight)move.before().movement().orElseThrow();
			segments.add(new S2CBallisticFlight.Segment(move.start(), end.subtract(move.start()).toVector3f(), flight.age()));
		}
		for (ServerPlayer player : this.level.players())
		{
			ArrayList<S2CBallisticFlight.Segment> visible = new ArrayList<S2CBallisticFlight.Segment>();
			for (S2CBallisticFlight.Segment segment : segments)
				if (player.distanceToSqr(segment.start()) <= 64 * 64)
					visible.add(segment);
			if (!visible.isEmpty())
				NetworkEngine.sendToPlayer(player, new S2CBallisticFlight(this.level.dimension().location(), visible));
		}
	}

	/** Resolve arrivals and pair impacts in time order, using only this tick's receiver contents. */
	private final class Arrivals
	{
		private final List<Movement> moves;
		private final PriorityQueue<Integer> pending;
		private final Map<BlockPos, Organ> buffers = new HashMap<>();
		private final Set<UUID> captured = new HashSet<>();

		private Arrivals(List<Movement> moves)
		{
			this.moves = moves;
			this.pending = new PriorityQueue<>(Comparator.comparingDouble((Integer i) -> moves.get(i).stopTime()).
					thenComparing(i -> moves.get(i).before().id()));
		}

		private void before(double time, Map<UUID, Collision> collisions)
		{
			while (!this.pending.isEmpty() && this.moves.get(this.pending.element()).stopTime() < time)
			{
				int index = this.pending.remove();
				Movement move = this.moves.get(index);
				TransportCargo cargo = move.before();
				if (collisions.containsKey(cargo.id()))
					continue;
				BlockPos pos = move.motion().capture().orElseThrow().pos();
				Organ receiver = this.buffers.computeIfAbsent(pos, BallisticNetwork.this :: organ);
				TransportResource resource = cargo.resource();
				boolean liquid = liquid(resource);
				Optional<TransportResource> stock = receiver.resource(liquid);
				if (accepted(stock, resource) != resource.amount())
				{
					this.moves.set(index, new Movement(cargo, Objects.requireNonNull(move.motion().bypass())));
					continue;
				}
				int total = stock.map(TransportResource :: amount).orElse(0) + resource.amount();
				this.buffers.put(pos, receiver.withResource(liquid, Optional.of(resource.withAmount(total))));
				this.captured.add(cargo.id());
			}
		}
	}

	private Map<UUID, Collision> pairCollisions(List<Movement> moves)
	{
		Arrivals arrivals = null;
		for (int i = 0; i < moves.size(); i++)
			if (moves.get(i).motion().bypass() != null)
			{
				if (arrivals == null)
					arrivals = new Arrivals(moves);
				arrivals.pending.add(i);
			}
		return pairCollisions(moves, true, arrivals).collisions();
	}

	/** The exhaustive path is retained as a reference for GameTests. */
	static CollisionReport pairCollisions(List<Movement> moves, boolean indexed)
	{
		return pairCollisions(moves, indexed, null);
	}

	private static CollisionReport pairCollisions(List<Movement> moves, boolean indexed, @Nullable Arrivals arrivals)
	{
		int candidates = 0;
		int clips = 0;
		Map<UUID, Collision> result = new HashMap<>();
		ArrayList<BallisticNetwork.Pair> ordered = new ArrayList<Pair>();
		HashMap<BlockPos, List<BallisticNetwork.Movement>> cells = new HashMap<BlockPos, List<Movement>>();
		Geometries.Sphere radius = new Geometries.Sphere(Vec3.ZERO, 2 * BallisticSweep.RADIUS);
		for (Movement candidate : moves)
		{
			// A rejected capture can still collide later along the original sweep.
			Motion bypass = candidate.motion().bypass();
			Movement move = arrivals == null || bypass == null ? candidate : new Movement(candidate.before(), bypass);
			HashSet<UUID> seen = new HashSet<UUID>();
			AABB bounds = new AABB(move.start(), move.at(move.stopTime())).inflate(BallisticSweep.RADIUS);
			BlockPos min = indexed ? BlockPos.containing(bounds.minX / 2, bounds.minY / 2, bounds.minZ / 2) : BlockPos.ZERO;
			BlockPos max = indexed ? BlockPos.containing(bounds.maxX / 2, bounds.maxY / 2, bounds.maxZ / 2) : BlockPos.ZERO;
			for (BlockPos cell : BlockPos.betweenClosed(min, max))
			{
				List<BallisticNetwork.Movement> bucket = cells.computeIfAbsent(cell.immutable(), ignored -> new ArrayList<>());
				for (BallisticNetwork.Movement other : bucket)
				{
					if (!seen.add(other.before().id()))
						continue;
					candidates++;
					boolean first = move.before().id().compareTo(other.before().id()) < 0;
					BallisticNetwork.Movement a = first ? move : other;
					BallisticNetwork.Movement b = first ? other : move;
					Vec3 initial = a.start().subtract(b.start());
					Vec3 delta = a.velocity().subtract(b.velocity());
					if (initial.dot(delta) >= 0)
						continue;
					double limit = Math.min(a.stopTime(), b.stopTime());
					clips++;
					double hit = radius.clip(initial, initial.add(delta.scale(limit)));
					if (Double.isFinite(hit))
						ordered.add(new Pair(a, b, hit * limit));
				}
				bucket.add(move);
			}
		}
		ordered.sort(Comparator.comparingDouble(Pair :: at).thenComparing(pair -> pair.first().before().id()).
				thenComparing(pair -> pair.second().before().id()));
		for (BallisticNetwork.Pair pair : ordered)
		{
			UUID a = pair.first().before().id();
			UUID b = pair.second().before().id();
			if (arrivals != null)
			{
				arrivals.before(pair.at(), result);
				if (arrivals.captured.contains(a) || arrivals.captured.contains(b))
					continue;
			}
			if (result.containsKey(a) || result.containsKey(b))
				continue;
			Vec3 normal = pair.first().at(pair.at()).subtract(pair.second().at(pair.at())).normalize();
			if (normal.lengthSqr() < 1e-8)
				normal = pair.first().velocity().subtract(pair.second().velocity()).normalize().reverse();
			double speed = Math.max(0, -pair.first().velocity().subtract(pair.second().velocity()).dot(normal));
			result.put(a, new Collision(b, normal, speed, pair.at()));
			result.put(b, new Collision(a, normal.reverse(), speed, pair.at()));
		}
		if (arrivals != null)
			arrivals.before(Double.POSITIVE_INFINITY, result);
		return new CollisionReport(result, candidates, clips);
	}

	record CollisionReport(Map<UUID, Collision> collisions, int candidates, int clips)
	{
	}

	private static TransportCargo collide(Movement move, Collision collision)
	{
		BallisticMedium.Flight flight = (Flight)move.before().movement().orElseThrow();
		Vec3 normal = collision.normal();
		double impulse = (1 + flight.profile().elasticity()) * collision.speed() * 0.5;
		Vec3 velocity = BallisticMedium.limit(flight.velocity().add(normal.scale(impulse)).add(0, -BallisticMedium.GRAVITY, 0));
		BallisticMedium.Flight state = new Flight(velocity, flight.shell(), flight.profile(), Math.max(0, flight.integrity() - collision.speed() * 0.35),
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
		GlobalPos block = GlobalPos.of(this.level.dimension(), pos);
		return liquid ? BlockTransportEndpoint.fluids(block, side) : BlockTransportEndpoint.items(block, side);
	}

	static TransportCargo rewrite(TransportCargo cargo, TransportResource resource, Optional<TransportEndpoint> recipient,
								  Optional<TransportMedium.State> movement)
	{
		return cargo.revise(resource, recipient, cargo.position(), cargo.returning(), movement);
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

	record Collision(UUID other, Vec3 normal, double speed, double at)
	{
	}

	private record Pair(Movement first, Movement second, double at)
	{
	}

	private record Charge(long fireAt, Shot shot)
	{
		TransportDomain domain()
		{
			return this.shot.cargo().origin().domain();
		}
	}

	private record Shot(TransportCargo cargo, boolean liquid, Optional<TransportResource> remainder,
						Organ source, TransportDefinitions definitions, BallisticMedium.PathChecks checks)
	{
		Vec3 velocity()
		{
			return ((Flight)this.cargo.movement().orElseThrow()).velocity();
		}
	}
}
