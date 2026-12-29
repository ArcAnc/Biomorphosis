/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents.Condition;
import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.interaction.*;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.geometry.GeometryDistances;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Builds bounded contact samples from the swept distances of a single movement tick. */
final class PeristalticContacts
{
	private static final TagKey<Block> COLD = TagKey.create(Registries.BLOCK, Database.rl("transport/cold"));
	private static final TagKey<Block> FURNACES = TagKey.create(Registries.BLOCK, Database.rl("transport/furnaces"));
	private static final double CONTACT_SATURATION_VOLUME = 12;
	private static final int MAX_SAMPLES = 256;
	private static final int MAX_CARGO_PER_LUMEN_QUERY = 48;
	private static final int MAX_PAIR_CHECKS = 2048;
	private static final double EPSILON = 1e-8;
	private final ServerLevel level;
	private final WorldObjectManager objects;
	private final PeristalticNetwork network;
	private final ArrayDeque<Work> backlog = new ArrayDeque<>();
	private final Set<UUID> held = new HashSet<>();
	private final Map<UUID, Sweep> sweeps = new LinkedHashMap<>();

	PeristalticContacts(ServerLevel level, PeristalticNetwork network)
	{
		this.level = level;
		this.objects = WorldObjectManager.get(level);
		this.network = network;
	}

	void observe(TransportCargo cargo, VesselTopology.Edge edge, PeristalticMedium.State state, double travelled)
	{
		if (cargo.returning())
			return;
		this.sweeps.put(cargo.id(), sweep(cargo, edge, state, travelled));
	}

	List<PeristalticMedium.LumenContact> probe(TransportCargo cargo, VesselTopology.Edge edge, PeristalticMedium.State before,
											  double travelled, int limit)
	{
		if (cargo.returning() || limit <= 0)
			return List.of();
		PeristalticContacts.Sweep sweep = sweep(cargo, edge, before, travelled);
		List<PeristalticMedium.LumenContact> matches = new ArrayList<>();
		for (PeristalticContacts.Sweep neighbor : neighbors(sweep, lumen(edge)))
		{
			if (matches.size() >= limit)
				break;
			TransportCargo other = current(neighbor.id(), edge);
			if (other == null)
				continue;
			double time = contactTime(sweep, neighbor);
			OptionalDouble distance = contactDistance(sweep, neighbor, time, overlap(edge, cargo, other));
			if (distance.isPresent())
			{
				Vec3 point = edge.vessel().along(distance.getAsDouble(), 0).orElseThrow().position();
				matches.add(new PeristalticMedium.LumenContact(other.id(), new TransportLocation(this.level.dimension(), point)));
			}
		}
		return List.copyOf(matches);
	}

	private static Sweep sweep(TransportCargo cargo, VesselTopology.Edge edge, PeristalticMedium.State state, double travelled)
	{
		boolean forward = state.leg().forward();
		double from = forward ? state.distance() : edge.vessel().path().length() - state.distance();
		return new Sweep(cargo.id(), edge, from, from + (forward ? travelled : -travelled), forward);
	}

	boolean deferred(UUID id)
	{
		return this.held.contains(id) || this.backlog.size() + this.sweeps.size() >= PeristalticData.MAX_SHIPMENTS;
	}

	Batch collect(InteractionCatalog catalog, int capacity, int collisionBudget, VesselTopology topology)
	{
		int limit = Math.min(MAX_SAMPLES, capacity);
		Map<UUID, NavigableMap<Double, List<Sweep>>> lumens = new HashMap<>();
		Map<SampleKey, InteractionContact> samples = new LinkedHashMap<>();
		Map<InteractionEngine.Pair, Collision> collisions = new LinkedHashMap<>();
		Set<InteractionEngine.Pair> checked = new HashSet<>();
		for (Sweep sweep : this.sweeps.values())
		{
			NavigableMap<Double, List<Sweep>> lumen = lumens.computeIfAbsent(sweep.edge().vessel().id(), ignored -> lumen(sweep.edge()));
			List<Sweep> nearby = neighbors(sweep, lumen);
			this.backlog.addLast(new Work(sweep, nearby, checked));
		}
		this.sweeps.clear();
		int pairChecks = 0;
		while (!this.backlog.isEmpty() && samples.size() < limit)
		{
			Work work = this.backlog.getFirst();
			Sweep sweep = work.sweep;
			TransportCargo first = current(sweep.id(), sweep.edge());
			if (first == null || !topology.isLoaded(sweep.edge().vessel().id()) ||
					!topology.exists(new PeristalticMedium.Leg(sweep.edge().vessel().id(), sweep.edge().vessel().topologyVersion(), true)))
			{
				this.backlog.removeFirst();
				continue;
			}
			while (work.pairs.hasNext() && pairChecks < MAX_PAIR_CHECKS && samples.size() < limit && collisions.size() < collisionBudget)
			{
				Sweep neighbor = work.pairs.next();
				InteractionEngine.Pair pair = new InteractionEngine.Pair(sweep.id(), neighbor.id());
				if (!work.checked.add(pair))
					continue;
				pairChecks++;
				TransportCargo second = current(neighbor.id(), sweep.edge());
				if (second == null)
					continue;
				double at = contactTime(sweep, neighbor);
				double overlap = overlap(sweep.edge(), first, second);
				OptionalDouble intersection = contactDistance(sweep, neighbor, at, overlap);
				if (intersection.isEmpty())
					continue;
				double distance = intersection.getAsDouble();
				ArrayList<InteractionParticipant> participants = new ArrayList<InteractionParticipant>();
				participants.add(actor(first, sweep, distance));
				participants.add(actor(second, neighbor, distance));
				for (PeristalticContacts.Sweep extra : work.nearby)
				{
					if (participants.size() >= 8)
						break;
					if (extra.id().equals(second.id()) || Math.abs(extra.at(at) - distance) > overlap)
						continue;
					TransportCargo cargo = current(extra.id(), sweep.edge());
					if (cargo != null)
						participants.add(actor(cargo, extra, distance));
				}
				InteractionContact contact = sample(catalog, sweep.edge(), distance, participants);
				add(samples, contact);
				if (sweep.forward() != neighbor.forward())
					collisions.put(pair, new Collision(contact, (InteractionParticipant.Cargo)participants.get(0),
							(InteractionParticipant.Cargo)participants.get(1)));
			}
			if (work.pairs.hasNext())
				break;
			// Poll the enclosing tissue even for a stationary cargo. Sample the swept path for local world contacts.
			int steps = Math.clamp((int)Math.ceil(Math.abs(sweep.to() - sweep.from()) / 0.12), 0, 9);
			while (work.step <= steps && samples.size() < limit)
			{
				double distance = sweep.at(steps == 0 ? 0 : work.step / (double)steps);
				work.step++;
				ArrayList<InteractionParticipant> participants = new ArrayList<InteractionParticipant>();
				participants.add(actor(first, sweep, distance));
				add(samples, sample(catalog, sweep.edge(), distance, participants));
			}
			if (work.step > steps)
				this.backlog.removeFirst();
		}
		this.held.clear();
		for (Work work : this.backlog)
		{
			this.held.add(work.sweep.id());
			for (Sweep neighbor : work.nearby)
				this.held.add(neighbor.id());
		}
		return new Batch(List.copyOf(samples.values()), collisions);
	}

	private static void add(Map<SampleKey, InteractionContact> samples, InteractionContact contact)
	{
		if (samples.size() < MAX_SAMPLES)
		{
			HashSet<InteractionParticipant.Key> keys = new HashSet<InteractionParticipant.Key>();
			contact.participants().forEach(participant -> keys.add(participant.key()));
			samples.putIfAbsent(new SampleKey(contact.space(), Set.copyOf(keys)), contact);
		}
	}

	private NavigableMap<Double, List<Sweep>> lumen(VesselTopology.Edge edge)
	{
		NavigableMap<Double, List<Sweep>> along = new TreeMap<>();
		for (UUID id : this.network.inLumen(edge.vessel().id()))
		{
			PeristalticContacts.Sweep sweep = this.sweeps.get(id);
			if (sweep == null || sweep.edge() != edge)
				sweep = stationary(id, edge);
			if (sweep != null)
				along.computeIfAbsent(sweep.at(0.5), ignored -> new ArrayList<>()).add(sweep);
		}
		return along;
	}

	private @Nullable TransportCargo current(UUID id, VesselTopology.Edge edge)
	{
		return this.network.cargo(id).filter(cargo -> !cargo.returning() &&
				cargo.movement().filter(state -> state instanceof PeristalticMedium.State move &&
						move.leg().vessel().equals(edge.vessel().id()) && move.leg().topologyVersion() == edge.vessel().topologyVersion()).isPresent()).
				orElse(null);
	}

	private @Nullable Sweep stationary(UUID id, VesselTopology.Edge edge)
	{
		TransportCargo cargo = current(id, edge);
		if (cargo == null || !(cargo.movement().orElse(null) instanceof PeristalticMedium.State state))
			return null;
		double distance = state.leg().forward() ? state.distance() : edge.vessel().path().length() - state.distance();
		return new Sweep(id, edge, distance, distance, state.leg().forward());
	}

	private static List<Sweep> neighbors(Sweep sweep, NavigableMap<Double, List<Sweep>> lumen)
	{
		return lumen.subMap(Math.min(sweep.from(), sweep.to()) - 1.05, true, Math.max(sweep.from(), sweep.to()) + 1.05, true).
				values().stream().flatMap(List :: stream).filter(other -> !other.id().equals(sweep.id())).
				limit(MAX_CARGO_PER_LUMEN_QUERY).toList();
	}

	private double overlap(VesselTopology.Edge edge, TransportCargo first, TransportCargo second)
	{
		VesselProfiles.Vessel tissue = edge.vessel().tissue();
		return Math.max(tissue.radius(), Math.min(0.5, 0.5 * (volume(first) + volume(second)) / CONTACT_SATURATION_VOLUME));
	}

	private static OptionalDouble contactDistance(Sweep first, Sweep second, double time, double overlap)
	{
		double a = first.at(time);
		double b = second.at(time);
		return Math.abs(a - b) <= overlap ? OptionalDouble.of((a + b) * 0.5) : OptionalDouble.empty();
	}

	private static double contactTime(Sweep first, Sweep second)
	{
		double from = first.from() - second.from();
		double rate = ((first.to() - second.to()) - from);
		if (Math.abs(rate) <= EPSILON)
			return 0.5;
		return Math.clamp(-from / rate, 0, 1);
	}

	private double volume(TransportCargo cargo)
	{
		return cargo.resource().volume(TransportDefinitions.get(this.level));
	}

	private InteractionParticipant.Cargo actor(TransportCargo cargo, Sweep sweep, double distance)
	{
		SpatialAttachment.Frame frame = sweep.edge().vessel().along(distance, 0).orElseThrow();
		return new InteractionParticipant.Cargo(cargo, frame.forward().scale(sweep.to() - sweep.from()), volume(cargo));
	}

	private InteractionContact sample(InteractionCatalog catalog, VesselTopology.Edge edge, double distance,
									  List<InteractionParticipant> participants)
	{
		VesselObject vessel = edge.vessel();
		SpatialAttachment.Frame frame = vessel.along(distance, 0).orElseThrow();
		Vec3 position = frame.position();
		VesselProfiles.Exchange exchange = VesselProfiles.vessel(this.level, vessel.profile()).orElse(vessel.tissue()).exchange();
		boolean external = exchange.external() && vessel.wall().external();
		boolean entitiesAllowed = external && catalog.samplesExternal(InteractionTypeReg.ENTITY.get(), vessel.wall());
		double pickup = entitiesAllowed && participants.size() == 1 &&
				participants.getFirst() instanceof InteractionParticipant.Cargo actor ? PeristalticMedium.pickupRadius(actor) : 0;
		if (external && participants.size() == 1 && catalog.samplesExternal(InteractionTypeReg.TRUNK.get(), vessel.wall()) &&
				participants.getFirst() instanceof InteractionParticipant.Cargo cargo)
		{
			TransportTree trunk = TransportTree.nearby(this.level, position, cargo);
			if (trunk != null)
				participants.add(trunk);
		}
		BlockPos center = BlockPos.containing(position);
		double radius = vessel.path().radius() + exchange.reach();
		AABB bounds = new AABB(position, position).inflate(radius);
		if (catalog.containsParticipantType(InteractionTypeReg.WORLD_OBJECT.get()))
		{
			this.objects.find(vessel.id()).ifPresent(snapshot -> participants.add(object(snapshot)));
			boolean nearby = external && catalog.samplesExternal(InteractionTypeReg.WORLD_OBJECT.get(), vessel.wall());
			for (WorldObjectSnapshot near : nearby ? this.objects.query(bounds) : List.<WorldObjectSnapshot>of())
			{
				if (participants.size() >= 10)
					break;
				if (!near.id().equals(vessel.id()) && this.objects.isActive(near.id()) &&
						(!(near.object() instanceof ReceptorObject receptor) || receptor.anchor().object().equals(vessel.id())) &&
						(!(near.object() instanceof WorldObject.Raytraceable exact) || exact.geometry().overlapsCapsule(position, position, radius)))
					participants.add(object(near));
			}
		}
		boolean blocks = external && catalog.samplesExternal(InteractionTypeReg.BLOCK.get(), vessel.wall());
		boolean fluids = external && catalog.samplesExternal(InteractionTypeReg.WORLD_FLUID.get(), vessel.wall());
		if (blocks || fluids)
			environment(this.level, center, bounds, participants, blocks, fluids);
		if (entitiesAllowed)
		{
			List<Entity> entities = new ArrayList<>();
			AABB search = pickup > radius ? new AABB(position, position).inflate(pickup) : bounds;
			this.level.getEntities(EntityTypeTest.forClass(Entity.class), search, entity -> entity.isAlive() &&
					(pickup <= radius || bounds.intersects(entity.getBoundingBox()) ||
							entity instanceof ItemEntity drop && !drop.hasPickUpDelay() && drop.getTarget() == null &&
									drop.getBoundingBox().distanceToSqr(position) <= pickup * pickup), entities,
					InteractionContact.MAX_PARTICIPANTS - participants.size());
			entities.sort(Comparator.comparing(Entity :: getUUID));
			for (Entity entity : entities)
				participants.add(new InteractionParticipant.EntityView(entity.getUUID(), entity.getType().builtInRegistryHolder(), entity.getDeltaMovement()));
		}
		InteractionContact.Environment environment = new InteractionContact.Environment(this.level.getGameTime(), this.level.isRaining(),
				this.level.isThundering(), this.level.getMaxLocalRawBrightness(center),
				this.level.isDay() && this.level.canSeeSky(center));
		return new InteractionContact(vessel.id(), new TransportLocation(this.level.dimension(), position), TransportReg.PERISTALTIC.get(),
				frame.forward(), environment, participants, exchange);
	}

	static EnumSet<Condition> conditions(ServerLevel level, VesselObject vessel, Vec3 hit)
	{
		EnumSet<S2CVesselContents.Condition> result = EnumSet.noneOf(Condition.class);
		VesselProfiles.Exchange exchange = VesselProfiles.vessel(level, vessel.profile()).orElse(vessel.tissue()).exchange();
		if (!exchange.external() || !vessel.wall().external())
			return result;
		VesselPath path = vessel.path();
		Vec3 point = path.position(path.distanceAt(hit));
		AABB bounds = new AABB(point, point).inflate(path.radius() + exchange.reach());
		ArrayList<InteractionParticipant> contacts = new ArrayList<InteractionParticipant>();
		environment(level, BlockPos.containing(point), bounds, contacts, true, true);
		for (InteractionParticipant contact : contacts)
			if (contact instanceof InteractionParticipant.BlockView block)
			{
				BlockState state = block.state();
				if (state.is(COLD))
					result.add(Condition.CHILLED);
				if (state.is(Blocks.MAGMA_BLOCK) || (state.is(FURNACES) || state.is(BlockTags.CAMPFIRES)) &&
						state.getOptionalValue(BlockStateProperties.LIT).orElse(false))
					result.add(Condition.HEATED);
			}
			else if (contact instanceof InteractionParticipant.FluidView fluid)
			{
				if (fluid.state().is(FluidTags.LAVA))
					result.add(Condition.HEATED);
				if (fluid.state().is(FluidTags.WATER))
					result.add(Condition.WET);
			}
		// The submerged section is often hidden behind the lava surface.
		if (!result.contains(Condition.HEATED) && touchesLava(level, path.points(), path.radius() + exchange.reach()))
			result.add(Condition.HEATED);
		return result;
	}

	private static boolean touchesLava(ServerLevel level, List<Vec3> points, double radius)
	{
		for (int i = 1; i < points.size(); i++)
		{
			Vec3 from = points.get(i - 1);
			Vec3 to = points.get(i);
			AABB bounds = new AABB(from, to).inflate(radius);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
					BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
			{
				BlockState state = LoadedBlockShapes.state(level, pos).orElse(null);
				if (state == null || !state.getFluidState().is(FluidTags.LAVA) || !level.isAreaLoaded(pos, 1))
					continue;
				AABB lava = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1,
						pos.getY() + state.getFluidState().getHeight(level, pos), pos.getZ() + 1);
				if (GeometryDistances.segmentToBoxSquared(from, to, lava) < radius * radius)
					return true;
			}
		}
		return false;
	}

	private static void environment(ServerLevel level, BlockPos center, AABB bounds,
									List<InteractionParticipant> participants, boolean blocks, boolean fluids)
	{
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
				BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
		{
			if (participants.size() >= 12)
				break;
			BlockState state = LoadedBlockShapes.state(level, pos).orElse(null);
			if (state == null)
				continue;
			// The path can cross plant blocks whose collision shape is empty.
			if (blocks && !state.isAir() && level.isAreaLoaded(pos, 1))
			{
				VoxelShape shape = state.getCollisionShape(level, pos);
				if (shape.isEmpty())
					shape = state.getShape(level, pos);
				if (pos.equals(center) || shape.toAabbs().stream().anyMatch(box -> box.move(pos).intersects(bounds)))
					participants.add(new InteractionParticipant.BlockView(pos.immutable(), state));
			}
			FluidState fluid = state.getFluidState();
			if (fluids && !fluid.isEmpty() && new AABB(pos.getX(), pos.getY(), pos.getZ(),
					pos.getX() + 1, pos.getY() + fluid.getOwnHeight(), pos.getZ() + 1).intersects(bounds))
				participants.add(new InteractionParticipant.FluidView(pos.immutable(), fluid));
		}
	}

	private InteractionParticipant.ObjectView object(WorldObjectSnapshot snapshot)
	{
		WorldObject object = snapshot.object();
		Optional<ResourceLocation> profile = Optional.empty();
		Set<ResourceLocation> tags = Set.of();
		if (object instanceof VesselObject vessel)
		{
			profile = Optional.of(vessel.profile());
			tags = Set.copyOf(VesselProfiles.vessel(this.level, vessel.profile()).orElse(vessel.tissue()).tags());
		}
		else if (object instanceof ReceptorObject receptor)
			profile = Optional.ofNullable(ReceptorTypes.MODES.getKey(receptor.configuration().mode()));
		return new InteractionParticipant.ObjectView(object.id(), snapshot.revision(), object.type(), profile, tags,
				object instanceof WorldObject.Damageable);
	}

	private static final class Work
	{
		private final Sweep sweep;
		private final List<Sweep> nearby;
		private final Iterator<Sweep> pairs;
		private final Set<InteractionEngine.Pair> checked;
		private int step;

		private Work(Sweep sweep, List<Sweep> nearby, Set<InteractionEngine.Pair> checked)
		{
			this.sweep = sweep;
			this.nearby = nearby;
			this.pairs = nearby.iterator();
			this.checked = checked;
		}
	}

	record Batch(List<InteractionContact> samples, Map<InteractionEngine.Pair, Collision> collisions)
	{
	}

	record Collision(InteractionContact contact, InteractionParticipant.Cargo first, InteractionParticipant.Cargo second)
	{
	}

	private record SampleKey(UUID vessel, Set<InteractionParticipant.Key> participants)
	{
	}

	private record Sweep(UUID id, VesselTopology.Edge edge, double from, double to, boolean forward)
	{
		double at(double fraction)
		{
			return Math.clamp(this.from + (this.to - this.from) * fraction, 0, this.edge.vessel().path().length());
		}
	}
}
