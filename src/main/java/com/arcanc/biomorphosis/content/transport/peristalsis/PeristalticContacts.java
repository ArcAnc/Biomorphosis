/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEngine;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTypes;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Builds bounded contact samples from the swept distances of a single movement tick. */
final class PeristalticContacts
{
	private static final int MAX_SAMPLES = 256;
	private static final int MAX_CARGO_PER_LUMEN_QUERY = 48;
	private static final int MAX_PAIR_CHECKS = 2048;
	private static final double EPSILON = 1e-8;
	private final ServerLevel level;
	private final WorldObjectManager objects;
	private final PeristalticNetwork network;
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
		var sweep = sweep(cargo, edge, before, travelled);
		List<PeristalticMedium.LumenContact> matches = new ArrayList<>();
		for (var neighbor : neighbors(sweep, lumen(edge)))
		{
			if (matches.size() >= limit)
				break;
			var other = current(neighbor.id(), edge);
			if (other == null)
				continue;
			double time = contactTime(sweep, neighbor);
			var distance = contactDistance(sweep, neighbor, time, overlap(edge, cargo, other));
			if (distance.isPresent())
			{
				var point = edge.vessel().along(distance.getAsDouble(), 0).orElseThrow().position();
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

	Batch collect(InteractionCatalog catalog)
	{
		Map<UUID, NavigableMap<Double, List<Sweep>>> lumens = new HashMap<>();
		Map<SampleKey, InteractionContact> samples = new LinkedHashMap<>();
		Map<InteractionEngine.Pair, Collision> collisions = new LinkedHashMap<>();
		Set<InteractionEngine.Pair> checked = new HashSet<>();
		int pairChecks = 0;
		for (var sweep : this.sweeps.values())
		{
			var first = current(sweep.id(), sweep.edge());
			if (first == null)
				continue;
			var lumen = lumens.computeIfAbsent(sweep.edge().vessel().id(), ignored -> lumen(sweep.edge()));
			var neighbors = neighbors(sweep, lumen);
			for (var neighbor : neighbors)
			{
				if (pairChecks >= MAX_PAIR_CHECKS)
					break;
				var pair = new InteractionEngine.Pair(sweep.id(), neighbor.id());
				if (!checked.add(pair))
					continue;
				pairChecks++;
				var second = current(neighbor.id(), sweep.edge());
				if (second == null)
					continue;
				double at = contactTime(sweep, neighbor);
				double overlap = overlap(sweep.edge(), first, second);
				var intersection = contactDistance(sweep, neighbor, at, overlap);
				if (intersection.isEmpty())
					continue;
				double distance = intersection.getAsDouble();
				var participants = new ArrayList<InteractionParticipant>();
				participants.add(actor(first, sweep, distance));
				participants.add(actor(second, neighbor, distance));
				for (var extra : neighbors)
				{
					if (participants.size() >= 8)
						break;
					if (extra.id().equals(second.id()) || Math.abs(extra.at(at) - distance) > overlap)
						continue;
					var cargo = current(extra.id(), sweep.edge());
					if (cargo != null)
						participants.add(actor(cargo, extra, distance));
				}
				var contact = sample(catalog, sweep.edge(), distance, participants);
				add(samples, contact);
				if (sweep.forward() != neighbor.forward())
					collisions.put(pair, new Collision(contact, (InteractionParticipant.Cargo)participants.get(0),
							(InteractionParticipant.Cargo)participants.get(1)));
			}
			// Poll the enclosing tissue even for a stationary cargo. Sample the swept path for local world contacts.
			int steps = Math.clamp((int)Math.ceil(Math.abs(sweep.to() - sweep.from()) / 0.12), 0, 9);
			for (int step = 0; step <= steps && samples.size() < MAX_SAMPLES; step++)
			{
				double distance = sweep.at(steps == 0 ? 0 : step / (double)steps);
				var participants = new ArrayList<InteractionParticipant>();
				participants.add(actor(first, sweep, distance));
				add(samples, sample(catalog, sweep.edge(), distance, participants));
			}
		}
		this.sweeps.clear();
		return new Batch(List.copyOf(samples.values()), Map.copyOf(collisions));
	}

	private static void add(Map<SampleKey, InteractionContact> samples, InteractionContact contact)
	{
		if (samples.size() < MAX_SAMPLES)
		{
			var keys = new HashSet<InteractionParticipant.Key>();
			contact.participants().forEach(participant -> keys.add(participant.key()));
			samples.putIfAbsent(new SampleKey(contact.space(), Set.copyOf(keys)), contact);
		}
	}

	private NavigableMap<Double, List<Sweep>> lumen(VesselTopology.Edge edge)
	{
		NavigableMap<Double, List<Sweep>> along = new TreeMap<>();
		for (UUID id : this.network.inLumen(edge.vessel().id()))
		{
			var sweep = this.sweeps.get(id);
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
		var cargo = current(id, edge);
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
		var tissue = edge.vessel().tissue();
		return Math.max(tissue.radius(), Math.min(0.5, (volume(first) + volume(second)) / (2 * tissue.volumePerBlock())));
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
		var frame = sweep.edge().vessel().along(distance, 0).orElseThrow();
		return new InteractionParticipant.Cargo(cargo, frame.forward().scale(sweep.to() - sweep.from()), volume(cargo));
	}

	private InteractionContact sample(InteractionCatalog catalog, VesselTopology.Edge edge, double distance,
									  List<InteractionParticipant> participants)
	{
		var vessel = edge.vessel();
		var frame = vessel.along(distance, 0).orElseThrow();
		var position = frame.position();
		var center = BlockPos.containing(position);
		double radius = vessel.path().radius() + 0.015;
		var bounds = new AABB(position, position).inflate(radius);
		if (catalog.containsParticipantType(InteractionTypes.WORLD_OBJECT.get()))
		{
			this.objects.find(vessel.id()).ifPresent(snapshot -> participants.add(object(snapshot)));
			for (var near : this.objects.query(bounds))
			{
				if (participants.size() >= 10)
					break;
				if (!near.id().equals(vessel.id()) && this.objects.isActive(near.id()) &&
						(!(near.object() instanceof ReceptorObject receptor) || receptor.anchor().object().equals(vessel.id())) &&
						(!(near.object() instanceof WorldObject.Raytraceable exact) || exact.geometry().overlapsCapsule(position, position, radius)))
					participants.add(object(near));
			}
		}
		boolean blocks = catalog.containsParticipantType(InteractionTypes.BLOCK.get());
		boolean fluids = catalog.containsParticipantType(InteractionTypes.WORLD_FLUID.get());
		if (blocks || fluids)
			environment(center, bounds, participants, blocks, fluids);
		if (catalog.containsParticipantType(InteractionTypes.ENTITY.get()))
		{
			List<Entity> entities = new ArrayList<>();
			this.level.getEntities(EntityTypeTest.forClass(Entity.class), bounds, Entity :: isAlive, entities,
					InteractionContact.MAX_PARTICIPANTS - participants.size());
			entities.sort(Comparator.comparing(Entity :: getUUID));
			for (var entity : entities)
				participants.add(new InteractionParticipant.EntityView(entity.getUUID(), entity.getType().builtInRegistryHolder(), entity.getDeltaMovement()));
		}
		var environment = new InteractionContact.Environment(this.level.getGameTime(), this.level.isRaining(),
				this.level.isThundering(), this.level.getMaxLocalRawBrightness(center));
		return new InteractionContact(vessel.id(), new TransportLocation(this.level.dimension(), position), TransportRegistries.PERISTALTIC.get(),
				frame.forward(), environment, participants);
	}

	private void environment(BlockPos center, AABB bounds, List<InteractionParticipant> participants, boolean blocks, boolean fluids)
	{
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
				BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
		{
			if (participants.size() >= 12)
				break;
			var state = LoadedBlockShapes.state(this.level, pos).orElse(null);
			if (state == null)
				continue;
			// The path can cross plant blocks whose collision shape is empty.
			if (blocks && !state.isAir() && (pos.equals(center) || state.getCollisionShape(this.level, pos).toAabbs().stream().
					anyMatch(box -> box.move(pos).intersects(bounds))))
				participants.add(new InteractionParticipant.BlockView(pos.immutable(), state));
			var fluid = state.getFluidState();
			if (fluids && !fluid.isEmpty() && new AABB(pos.getX(), pos.getY(), pos.getZ(),
					pos.getX() + 1, pos.getY() + fluid.getOwnHeight(), pos.getZ() + 1).intersects(bounds))
				participants.add(new InteractionParticipant.FluidView(pos.immutable(), fluid));
		}
	}

	private InteractionParticipant.ObjectView object(WorldObjectSnapshot snapshot)
	{
		var object = snapshot.object();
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
