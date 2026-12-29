/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus.Face;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselFlow;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionBehaviors;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.SpleenInventory;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.EXECUTE;
import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.SIMULATE;

/** One authoritative peristaltic cargo store per dimension. */
public final class PeristalticNetwork
{
	private static final ResourceLocation HEATING = Database.rl("heat");
	static final int DEFAULT_SHIPMENT_LIMIT = 4;
	private static final int FLOW_VIEW_DISTANCE = 96;
	private static final double EPSILON = 1e-8;
	private static final int FREE_HOPS = 64;
	private static final int FREE_LIFETIME = 4800;
	private static final Map<ServerLevel, PeristalticNetwork> LEVELS = new HashMap<>();

	private final ServerLevel level;
	private final VesselTopology topology;
	private final PeristalticData data;
	private final ReceptorPlanner receptors;
	private final PeristalticReactions reactions;
	private final ShipmentQueues movement;
	private final Map<UUID, Set<UUID>> byReceptor = new HashMap<>();
	private final Map<UUID, Set<UUID>> routesByVessel = new HashMap<>();
	private final Map<TransportEndpoint, Set<UUID>> inbound = new HashMap<>();
	private record Stimulus(double factor, long until)
	{
	}

	private final LinkedHashMap<UUID, Stimulus> stimuli = new LinkedHashMap<>();
	private final Map<VesselTopology.Component, Power> power = new HashMap<>();
	private final List<FlowSample> flowSamples = new ArrayList<>();
	private final Set<BlockPos> credited = new HashSet<>();
	private long powerTick = Long.MIN_VALUE;
	private long lastTick = Long.MIN_VALUE;
	private final Map<UUID, Long> waitingSince = new HashMap<>();
	private final Map<UUID, VesselTopology.RouteProgress> pendingRoutes = new HashMap<>();
	private int claimBudget;

	private final Map<UUID, SpleenInventory> organs = new LinkedHashMap<>();

	private PeristalticNetwork(ServerLevel level)
	{
		this.level = level;
		this.data = PeristalticData.get(level);
		this.movement = new ShipmentQueues(this.data.shipments);
		this.topology = new VesselTopology(level, this.movement);
		WorldObjectManager objects = WorldObjectManager.get(level);
		SpleenInventory.reconcile(level, this.data.spleens, this :: releaseSpleen);
		for (WorldObjectSnapshot snapshot : objects.ofType(VesselTypeReg.TROPHIC_NODE.get()))
			track((TrophicNodeObject)snapshot.object());
		objects.observe(change ->
		{
			TrophicNodeObject next = change.after().isPresent() && change.after().get().object() instanceof TrophicNodeObject node &&
					node.induction().isPresent() ? node : null;
			if (change.before().isPresent() && change.before().get().object() instanceof TrophicNodeObject previous &&
					(next == null || !previous.owner().equals(next.owner())) && this.organs.remove(previous.id()) != null)
			{
				UUID id = change.before().get().id();
				releaseSpleen(id);
				BallisticNetwork.get(level).releaseSpleen(id);
			}
			if (next != null)
				track(next);
		});
		this.receptors = new ReceptorPlanner(level, this.topology, this, this.data);
		this.reactions = new PeristalticReactions(level, this.topology, this, this.receptors);
		for (PeristalticData.Shipment shipment : this.data.shipments.values())
			index(shipment);
	}

	private void track(TrophicNodeObject node)
	{
		if (node.induction().isPresent())
			this.organs.put(node.id(), new SpleenInventory(this.level, node));
	}

	public static PeristalticNetwork get(ServerLevel level)
	{
		if (!level.getServer().isSameThread())
			throw new IllegalStateException("Peristaltic transport requires the server thread");
		return LEVELS.computeIfAbsent(level, PeristalticNetwork :: new);
	}

	static void unload(ServerLevel level)
	{
		LEVELS.remove(level);
	}

	static void chunkChanged(ServerLevel level, long chunk, boolean load)
	{
		PeristalticNetwork network = LEVELS.get(level);
		if (network != null)
			network.topology.chunkChanged(chunk, load);
	}

	public static void organChanged(ServerLevel level, BlockPos pos)
	{
		if (!level.getServer().isSameThread())
		{
			BlockPos stable = pos.immutable();
			level.getServer().execute(() -> organChanged(level, stable));
			return;
		}
		PeristalticNetwork network = LEVELS.get(level);
		if (network != null)
			network.topology.organChanged(pos);
	}

	/** All coordinates are prepared before the world object batch can become visible. */
	public Optional<Runnable> prepareRepair(VesselObject old, VesselObject replacement, VesselPathRemap map)
	{
		return prepareMovement(old, replacement, replacement,
				state -> Optional.of(state.remap(old.id(), old.topologyVersion(), map)));
	}

	public Optional<Runnable> prepareSplice(VesselObject original, VesselObject first, VesselObject second, double firstEnd, double secondStart)
	{
		VesselSplice splice = new VesselSplice(original, first, second, firstEnd, secondStart);
		return prepareMovement(original, first, second, splice :: remap);
	}

	private Optional<Runnable> prepareMovement(VesselObject original, VesselObject first, VesselObject second,
			Function<PeristalticMedium.State, Optional<PeristalticMedium.State>> transform)
	{
		if (!this.level.getServer().isSameThread() || !this.data.writable())
			return Optional.empty();
		List<Runnable> updates = new ArrayList<>();
		for (UUID id : this.routesByVessel.getOrDefault(original.id(), Set.of()))
		{
			PeristalticData.Shipment shipment = this.data.shipments.get(id);
			TransportCargo cargo = shipment.cargo();
			PeristalticMedium.State state = (PeristalticMedium.State)cargo.movement().orElseThrow();
			Optional<PeristalticMedium.State> movement = transform.apply(state);
			if (movement.isEmpty())
			{
				updates.add(() -> strand(shipment));
				continue;
			}
			PeristalticMedium.State moved = movement.get();
			TransportLocation position = cargo.position();
			if (state.leg().vessel().equals(original.id()) && state.leg().topologyVersion() == original.topologyVersion())
			{
				VesselPath path = moved.leg().vessel().equals(first.id()) ? first.path() : second.path();
				double physical = VesselPathRemap.physical(moved.distance(), path.length(), moved.leg().forward());
				position = new TransportLocation(this.level.dimension(), path.position(physical));
			}
			TransportCargo updated = copy(cargo, cargo.resource(), position, cargo.returning(), Optional.of(moved));
			updates.add(() -> replace(shipment, updated));
		}
		return Optional.of(() -> updates.forEach(Runnable :: run));
	}

	public boolean canConnect(BlockTransportEndpoint endpoint)
	{
		return this.topology.terminal(endpoint).isPresent() && endpoint.available(this.level);
	}

	public List<TransportCargo> heldCargo()
	{
		return this.data.shipments.values().stream().map(PeristalticData.Shipment :: cargo).
				filter(cargo -> cargo.movement().isEmpty()).toList();
	}

	public Optional<TransportCargo> cargo(UUID id)
	{
		PeristalticData.Shipment shipment = this.data.shipments.get(id);
		return shipment == null ? Optional.empty() : Optional.of(shipment.cargo());
	}

	public boolean connectedToSource(UUID node, TransportCargo cargo)
	{
		return cargo.origin().endpoint().orElse(null) instanceof BlockTransportEndpoint source && this.topology.connected(node, source);
	}

	public CargoRecovery spleens()
	{
		return this.data.spleens;
	}

	public boolean storeInSpleen(UUID node, int slot, TransportCargo cargo)
	{
		PeristalticData.Shipment shipment = this.data.shipments.get(cargo.id());
		if (shipment == null || shipment.cargo() != cargo || !SpleenInventory.canStore(this.level, node, slot, cargo) ||
				!this.data.spleens.store(node, slot, cargo))
			return false;
		remove(shipment);
		return true;
	}

	public void releaseSpleen(UUID node)
	{
		for (TransportCargo cargo : this.data.spleens.release(node))
			this.data.shipments.put(cargo.id(), new PeristalticData.Shipment(Optional.empty(), cargo, 0));
	}

	public boolean recover(UUID id, TransportEndpoint endpoint)
	{
		PeristalticData.Shipment shipment = this.data.shipments.get(id);
		if (shipment == null)
			return false;
		TransportResource resource = shipment.cargo().resource();
		Optional<TransportResource> remainder = this.data.spleens.transfer(shipment.cargo(), () ->
				endpoint.available(this.level) ? endpoint.insert(this.level, resource, EXECUTE) : Optional.of(resource));
		if (remainder.isPresent() && remainder.get().amount() == resource.amount())
			return false;
		if (remainder.isEmpty())
			remove(shipment);
		else
			replace(shipment, copy(shipment.cargo(), remainder.get(), shipment.cargo().position(), true, Optional.empty()));
		return true;
	}

	public int signal(UUID vessel)
	{
		if (this.topology.edge(vessel) == null)
			return 15;
		return Math.clamp(this.movement.inLumen(vessel).size(), 1, 15);
	}

	public boolean stimulate(UUID vessel, double factor)
	{
		if (this.topology.edge(vessel) == null || factor <= 0 || factor > 3)
			return false;
		this.stimuli.putLast(vessel, new Stimulus(factor, this.level.getGameTime() + 20));
		if (this.stimuli.size() > 4096)
			this.stimuli.pollFirstEntry();
		return true;
	}

	void tick()
	{
		long time = this.level.getGameTime();
		if (this.lastTick == time || !this.data.writable() || !WorldObjectManager.get(this.level).writable())
			return;
		this.lastTick = time;
		beginPowerTick(time);
		for (int i = 0; i < 64 && !this.stimuli.isEmpty() && this.stimuli.firstEntry().getValue().until() <= time; i++)
			this.stimuli.pollFirstEntry();
		this.topology.update();
		if (time % 20 == 0)
			for (SpleenInventory organ : this.organs.values())
				organ.collect(time % 40 == 0);
		this.claimBudget = 32;
		this.movement.tick(this :: move);
		this.receptors.tick(time);
		this.reactions.tick();
		sendFlowSamples();
	}

	ReceptorStatus send(UUID id, BlockTransportEndpoint source, Optional<BlockTransportEndpoint> destination, ResourcePredicate predicate,
						int limit, int priority, int shipmentLimit)
	{
		if (!this.data.writable())
			return ReceptorStatus.READ_ONLY;
		if (this.data.resources() >= PeristalticData.MAX_SHIPMENTS)
			return ReceptorStatus.NETWORK_LIMIT;
		Set<UUID> active = this.byReceptor.getOrDefault(id, Set.of());
		if (active.size() >= shipmentLimit)
			return ReceptorStatus.LIMIT;
		for (UUID shipment : active)
			if (this.data.shipments.get(shipment).cargo().returning())
				return ReceptorStatus.WAITING;
		if (limit <= 0 || !canConnect(source))
			return ReceptorStatus.SOURCE;
		if (destination.filter(target -> source.sameFace(target) || !canConnect(target)).isPresent())
			return ReceptorStatus.DESTINATION;
		Optional<TransportResource> simulated = source.extract(this.level, predicate, limit, SIMULATE);
		if (simulated.isEmpty())
			return ReceptorStatus.NO_MATCH;
		TransportResource offered = simulated.get();
		int quantity = destination.filter(target -> target.resourceTypes().contains(offered.type())).
				map(target -> capacity(target, offered)).orElse(offered.amount());
		if (quantity <= 0)
			return ReceptorStatus.FULL;
		TransportResource portion = offered.withAmount(quantity);
		Optional<List<PeristalticMedium.Leg>> legs = destination.isPresent() ? route(source, destination.get(), portion) : initialLeg(source);
		if (legs.isEmpty())
			return this.receptors.routeFailure(source, destination.orElse(null), portion);
		if (!predicate.test(portion))
			return ReceptorStatus.NO_MATCH;
		if (prepare(legs.get(), portion).isEmpty())
		{
			VesselTopology.Edge first = this.topology.edge(legs.get().getFirst().vessel());
			PeristalticNetwork.Power budget = first == null ? null : power(first);
			if (budget == null)
				return ReceptorStatus.SEARCHING;
			if (!budget.canAdmit(admissionDemand(first, portion)))
				return ReceptorStatus.POWER_LIMIT;
			return ReceptorStatus.BLOCKED;
		}

		Optional<UUID> owner = this.receptors.receptor(id).map(ReceptorObject :: owner);
		TransportDomain domain = TransportDomainResolver.resolve(this.level, source.block().pos(), owner);
		Optional<TransportResource> actual = source.extract(this.level, predicate, quantity, EXECUTE);
		if (actual.isEmpty())
			return ReceptorStatus.EMPTY;

		TransportCargo.Origin origin = new TransportCargo.Origin(source.connection(), Optional.of(source), owner, domain);
		Optional<TransportEndpoint> recipient = destination.map(target -> (TransportEndpoint)target);
		TransportCargo created = TransportCargo.create(actual.get(), origin, recipient, priority);
		long expires = destination.isEmpty() ? this.level.getGameTime() + FREE_LIFETIME : 0;
		PeristalticData.Shipment shipment = new PeristalticData.Shipment(Optional.of(id), created, expires);
		this.data.shipments.put(created.id(), shipment);
		index(shipment);
		this.data.setDirty();

		// Take custody of the EXECUTE result before rechecking the actual resource.
		try
		{
			TransportResource extracted = created.resource();
			Optional<Admission> admission = extracted.amount() <= quantity && offered.sameVariant(extracted) && predicate.test(extracted) ?
					prepare(legs.get(), extracted) : Optional.empty();
			if (admission.isPresent())
			{
				Admission admitted = admission.get();
				replace(shipment, copy(created, created.resource(), admitted.position, false, Optional.of(admitted.state)));
				admitted.commit();
				return ReceptorStatus.SENT;
			}
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.error("Could not admit peristaltic cargo {} for controller {}", created.id(), id, exception);
		}
		Optional<TransportResource> remainder = this.data.spleens.transfer(created, () ->
				source.returnResource(this.level, created.resource(), EXECUTE));
		if (remainder.isEmpty())
		{
			remove(shipment);
			this.receptors.retry(id, ReceptorStatus.WAITING);
			return ReceptorStatus.WAITING;
		}
		replace(shipment, copy(created, remainder.get(), created.position(), true, Optional.empty()));
		pause(shipment);
		return ReceptorStatus.PAUSED;
	}

	private Optional<List<Leg>> initialLeg(BlockTransportEndpoint source)
	{
		return this.topology.terminal(source).flatMap(end -> Optional.ofNullable(this.topology.edge(end.vessel())).
				map(edge -> List.of(new Leg(end.vessel(), edge.vessel().topologyVersion(), !end.last()))));
	}

	Optional<List<Leg>> route(BlockTransportEndpoint source, BlockTransportEndpoint destination, TransportResource resource)
	{
		Optional<VesselTopology.End> from = this.topology.terminal(source);
		Optional<VesselTopology.End> to = this.topology.terminal(destination);
		if (from.isEmpty() || to.isEmpty())
			return Optional.empty();
		VesselTopology.Edge edge = this.topology.edge(from.get().vessel());
		VesselTopology.Component component = edge == null ? null : this.topology.component(edge);
		return component == null ? Optional.empty() : this.topology.route(from.get(), to.get(), this.receptors.blocked(component, resource)).
				filter(legs -> !legs.isEmpty());
	}

	Optional<Admission> prepare(BlockTransportEndpoint source, BlockTransportEndpoint destination, TransportResource resource)
	{
		return route(source, destination, resource).flatMap(legs -> prepare(legs, resource));
	}

	private Optional<Admission> prepare(List<Leg> legs, TransportResource resource)
	{
		VesselTopology.Edge first = this.topology.edge(legs.getFirst().vessel());
		if (first == null)
			return Optional.empty();
		PeristalticNetwork.Power power = power(first);
		double demand = admissionDemand(first, resource);
		if (power == null || !power.canAdmit(demand))
			return Optional.empty();
		VesselTopology.Component component = this.topology.component(first);
		Set<VesselTopology.Directed> blocked = component == null ? Set.<VesselTopology.Directed>of() : this.receptors.blocked(component, resource);
		for (PeristalticMedium.Leg leg : legs)
		{
			VesselTopology.Edge edge = this.topology.edge(leg.vessel());
			if (edge == null || edge.vessel().topologyVersion() != leg.topologyVersion() ||
					blocked.contains(new VesselTopology.Directed(leg)))
				return Optional.empty();
		}
		PeristalticMedium.State state = new PeristalticMedium.State(legs, 0, 0);
		return Optional.of(new Admission(state, new TransportLocation(this.level.dimension(), first.point(state.leg(), 0)), power, demand));
	}

	// Estimate one normal tick of travel. Actual movement is still billed by distance.
	private double admissionDemand(VesselTopology.Edge edge, TransportResource resource)
	{
		return Math.max(VesselProfiles.peristalsis(this.level).admissionPower(),
				movementCost(edge, resource) * edge.vessel().tissue().speed());
	}

	private void move(PeristalticData.Shipment shipment)
	{
		TransportCargo cargo = shipment.cargo();
		if (!cargo.returning() && this.reactions.deferred(cargo.id()))
			return;
		if (!(cargo.movement().orElse(null) instanceof PeristalticMedium.State state))
			return;
		PeristalticMedium.Leg leg = state.leg();
		VesselTopology.Edge edge = this.topology.edge(leg.vessel());
		if (!this.topology.exists(leg) || edge == null && this.topology.isLoaded(leg.vessel()))
		{
			strand(shipment);
			return;
		}
		if (edge == null || !this.topology.isLoaded(leg.vessel()))
			return;

		if (!cargo.returning() && cargo.recipient().isEmpty() && this.level.getGameTime() >= shipment.expires())
		{
			beginReturn(shipment);
			return;
		}

		double length = edge.vessel().path().length();
		if (state.distance() > length)
		{
			strand(shipment);
			return;
		}
		PeristalticNetwork.Power power = power(edge);
		if (power == null || cargo.returning() && power.remaining <= EPSILON)
			return;
		Vec3 point = edge.point(leg, state.distance());
		boolean aligned = point.distanceToSqr(cargo.position().position()) <= EPSILON * EPSILON;
		if (aligned)
			this.reactions.observe(cargo, edge, state, 0);
		if (power.remaining <= EPSILON)
			return;
		VesselTopology.RouteProgress pending = this.pendingRoutes.get(cargo.id());
		if (pending != null)
		{
			if (pending.active())
				return;
			this.pendingRoutes.remove(cargo.id());
		}
		if (shipment.awaitingReceiver())
		{
			resolveProductReceiver(shipment, state, edge);
			return;
		}
		if (cargo.returning() ? state.distance() == state.legStart(state.cursor(), length) :
				state.distance() == state.legEnd(state.cursor(), length))
		{
			next(shipment, state, edge, power);
			return;
		}
		if (!aligned)
		{
			TransportLocation onVessel = new TransportLocation(this.level.dimension(), point);
			if (approach(shipment, onVessel, edge.vessel().tissue(), power))
				replace(shipment, copy(cargo, cargo.resource(), onVessel, cargo.returning(), cargo.movement()));
			return;
		}
		if (!cargo.returning() && cargo.recipient().isEmpty() && (this.level.getGameTime() + cargo.id().hashCode()) % 5 == 0 &&
				claim(shipment, state, edge, visited(state), false))
			return;
		TransportMedium.Step<PeristalticMedium.State> step = TransportReg.PERISTALTIC.get().advance(this.level, cargo, state);
		if (step.state() == state)
			return;
		if (!cargo.returning())
		{
			ReceptorPlanner.PassageCheck passage = this.receptors.passage(cargo, leg, edge.vessel(), state.distance(), step.state().distance());
			if (passage.pending() || passage.rejected().isPresent())
			{
				double distance = passage.rejected().orElse(state.distance());
				power.remaining += movementCost(edge, cargo.resource()) * (step.state().distance() - distance);
				if (passage.pending())
					return;
				TransportLocation at = new TransportLocation(this.level.dimension(), edge.point(leg, distance));
				PeristalticMedium.State stopped = state.at(state.cursor(), distance);
				beginReturn(shipment, copy(cargo, cargo.resource(), at, true, Optional.of(stopped)), ReceptorStatus.BLOCKED);
				observeFlow(edge, state, distance, at.position(), cargo.resource());
				return;
			}
		}
		TransportCargo updated = cargo.advanced(step);
		this.reactions.observe(cargo, edge, state, step.state().distance() - state.distance());
		replace(shipment, updated);
		observeFlow(edge, state, step.state().distance(), updated.position().position(), cargo.resource());
	}

	private void observeFlow(VesselTopology.Edge edge, PeristalticMedium.State state, double next, Vec3 position, TransportResource resource)
	{
		if (this.level.players().isEmpty() || Math.abs(next - state.distance()) <= EPSILON)
			return;
		PeristalticMedium.Leg leg = state.leg();
		double length = edge.vessel().path().length();
		float from = (float)(leg.forward() ? state.distance() : length - state.distance());
		float to = (float)(leg.forward() ? next : length - next);
		double volume = resource.volume(TransportDefinitions.get(this.level));
		float strength = (float)(0.55 + 0.45 * Math.min(1, Math.sqrt(volume / 12)));
		ResourceLocation type = TransportReg.RESOURCES.getKey(resource.type());
		if (type != null)
			this.flowSamples.add(new FlowSample(position, leg.vessel(), edge.vessel().geometryVersion(), new S2CVesselFlow.Appearance(type, resource.variant()),
					new S2CVesselFlow.Motion(from, to, strength, (float)volume)));
	}

	private void sendFlowSamples()
	{
		if (this.flowSamples.isEmpty())
			return;
		for (ServerPlayer player : this.level.players())
		{
			ArrayList<S2CVesselFlow.Appearance> palette = new ArrayList<S2CVesselFlow.Appearance>();
			HashMap<S2CVesselFlow.Appearance, Byte> paletteIndices = new HashMap<S2CVesselFlow.Appearance, Byte>();
			ArrayList<S2CVesselFlow.Pulse> pulses = new ArrayList<S2CVesselFlow.Pulse>();
			for (PeristalticNetwork.FlowSample sample : this.flowSamples)
			{
				if (player.distanceToSqr(sample.position()) <= FLOW_VIEW_DISTANCE * FLOW_VIEW_DISTANCE)
				{
					byte index = paletteIndices.computeIfAbsent(sample.appearance(), appearance ->
					{
						byte next = (byte)palette.size();
						palette.add(appearance);
						return next;
					});
					pulses.add(new S2CVesselFlow.Pulse(sample.vessel(), sample.version(), sample.motion(), index));
				}
				if (pulses.size() == S2CVesselFlow.MAX_PULSES)
					break;
			}
			if (!pulses.isEmpty())
				NetworkEngine.sendToPlayer(player, new S2CVesselFlow(this.level.dimension().location(), palette, pulses));
		}
		this.flowSamples.clear();
	}

	private record FlowSample(Vec3 position, UUID vessel, int version, S2CVesselFlow.Appearance appearance, S2CVesselFlow.Motion motion)
	{
	}

	private void resolveProductReceiver(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge)
	{
		TransportCargo cargo = shipment.cargo();
		PeristalticReactions.ProductDestination selection = this.reactions.productDestination(cargo.id(), cargo, edge, Map.of());
		if (selection.pending())
			return;
		ReceptorPlanner.TargetChoice target = selection.target().orElse(null);
		if (target == null)
		{
			replace(shipment.resolvedReceiver(), cargo);
			return;
		}
		PeristalticMedium.Leg leg = state.leg();
		boolean forward = selection.forward();
		double distance = forward == leg.forward() ? state.distance() : edge.vessel().path().length() - state.distance();
		ArrayList<PeristalticMedium.Leg> route = new ArrayList<Leg>();
		route.add(new Leg(leg.vessel(), leg.topologyVersion(), forward));
		route.addAll(target.legs());
		PeristalticMedium.State movement = new PeristalticMedium.State(route, 0, distance, distance);
		TransportCargo routed = cargo.revise(cargo.resource(), Optional.of(target.endpoint()), cargo.position(), false, Optional.of(movement));
		replace(shipment, routed);
		this.receptors.served(target.receptor().id());
	}

	TransportMedium.Step<PeristalticMedium.State> advance(TransportCargo cargo, PeristalticMedium.State state)
	{
		VesselTopology.Edge edge = this.topology.edge(state.leg().vessel());
		PeristalticNetwork.Power power = edge == null ? null : power(edge);
		if (power == null || power.remaining <= EPSILON || edge.vessel().topologyVersion() != state.leg().topologyVersion())
			return new TransportMedium.Step<>(state, List.of(cargo.position().position()), false);

		VesselPath path = edge.vessel().path();
		VesselProfiles.Vessel tissue = edge.vessel().tissue();
		double cost = movementCost(edge, cargo.resource());
		PeristalticNetwork.Stimulus stimulus = this.stimuli.get(edge.vessel().id());
		double factor = stimulus != null && stimulus.until() > this.level.getGameTime() ? stimulus.factor() : 1;
		double grant = Math.min(tissue.speed() * factor, power.remaining / cost);
		double stop = cargo.returning() ? state.legStart(state.cursor(), path.length()) : state.legEnd(state.cursor(), path.length());
		double to = cargo.returning() ? Math.max(stop, state.distance() - grant) : Math.min(stop, state.distance() + grant);
		boolean forward = state.leg().forward();
		VesselPath.Sweep sweep = path.sweep(forward ? state.distance() : path.length() - state.distance(),
				forward ? to : path.length() - to, 64);
		double distance = sweep.points().size() < 64 ? to : forward ? sweep.distance() : path.length() - sweep.distance();
		if (distance == state.distance())
			return new TransportMedium.Step<>(state, List.of(cargo.position().position()), false);
		power.spend(cost * Math.abs(distance - state.distance()));

		// The cached cargo position is authoritative at the start of the sweep.
		ArrayList<Vec3> points = new ArrayList<>(sweep.points());
		points.set(0, cargo.position().position());
		PeristalticMedium.State next = state.at(state.cursor(), distance);
		return new TransportMedium.Step<>(next, points, distance == stop);
	}

	private double movementCost(VesselTopology.Edge edge, TransportResource resource)
	{
		return edge.vessel().tissue().movementCost() * resource.volume(TransportDefinitions.get(this.level));
	}

	private void next(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge, Power power)
	{
		TransportCargo cargo = shipment.cargo();
		int cursor = state.cursor() + (cargo.returning() ? -1 : 1);
		if (cursor < 0 || cursor >= state.legs().size())
		{
			if (!cargo.returning() && cargo.recipient().isEmpty())
				extendFree(shipment, state, edge);
			else
				deliver(shipment, state);
			return;
		}
		PeristalticMedium.Leg leg = state.legs().get(cursor);
		if (this.movement.suspended(leg.vessel()))
			return;
		VesselTopology.Edge next = this.topology.edge(leg.vessel());
		if (!this.topology.exists(leg) || next == null && this.topology.isLoaded(leg.vessel()))
		{
			if (cargo.returning())
				strand(shipment);
			else if (!reroute(shipment, state, edge))
				beginReturn(shipment);
			return;
		}
		if (next == null || !this.topology.isLoaded(leg.vessel()))
			return;
		if (state.turn(Math.min(cursor, state.cursor())).isEmpty() &&
				!edge.at(state.leg().forward() != cargo.returning()).equals(next.at(leg.forward() == cargo.returning())))
		{
			if (cargo.returning())
				strand(shipment);
			else if (!reroute(shipment, state, edge))
				beginReturn(shipment);
			return;
		}
		double length = next.vessel().path().length();
		double distance = cargo.returning() ? state.legEnd(cursor, length) : state.legStart(cursor, length);
		TransportLocation position = new TransportLocation(this.level.dimension(), next.point(leg, distance));
		if (!approach(shipment, position, next.vessel().tissue(), power))
			return;
		replace(shipment, copy(cargo, cargo.resource(), position, cargo.returning(),
				Optional.of(state.at(cursor, distance))));
	}

	private static Set<VesselTopology.Directed> visited(PeristalticMedium.State state)
	{
		Set<VesselTopology.Directed> visited = new HashSet<>();
		for (int index = 0; index <= state.cursor(); index++)
		{
			UUID vessel = state.legs().get(index).vessel();
			visited.add(new VesselTopology.Directed(vessel, true));
			visited.add(new VesselTopology.Directed(vessel, false));
		}
		return visited;
	}

	private boolean claim(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge,
						  Set<VesselTopology.Directed> visited, boolean atEnd)
	{
		if (this.claimBudget <= 0)
			return atEnd;
		this.claimBudget--;
		ReceptorPlanner.ReceiverSearch search = this.receptors.claim(shipment.cargo(), edge, state.leg(), visited);
		if (search.pending())
			return atEnd;
		this.waitingSince.remove(shipment.cargo().id());
		ReceptorPlanner.TargetChoice choice = search.target().orElse(null);
		if (choice == null || !extend(shipment, state, choice.legs(), Optional.of(choice.endpoint())))
			return false;
		this.receptors.served(choice.receptor().id());
		return true;
	}

	private boolean waiting(PeristalticData.Shipment shipment)
	{
		long now = this.level.getGameTime();
		if (now - this.waitingSince.computeIfAbsent(shipment.cargo().id(), ignored -> now) >= 400)
			beginReturn(shipment);
		return true;
	}

	private boolean reroute(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge)
	{
		TransportCargo cargo = shipment.cargo();
		if (!(cargo.recipient().orElse(null) instanceof BlockTransportEndpoint endpoint))
			return false;
		VesselTopology.End terminal = this.topology.terminal(endpoint).orElse(null);
		VesselTopology.Component component = this.topology.component(edge);
		if (component == null)
			return true;
		if (terminal == null)
			return waiting(shipment);
		VesselTopology.Vertex from = edge.at(state.leg().forward());
		Set<VesselTopology.Directed> blocked = visited(state);
		blocked.addAll(this.receptors.blocked(component, cargo.resource()));
		Set<VesselTopology.Directed> exclusions = Set.copyOf(blocked);
		Optional<List<PeristalticMedium.Leg>> path = this.topology.route(from, terminal, exclusions);
		if (path.isEmpty() && this.topology.routePending(from, terminal, exclusions))
		{
			VesselTopology.RouteProgress pending = component.pending(from, terminal, exclusions);
			if (pending != null)
				this.pendingRoutes.put(cargo.id(), pending);
			return true;
		}
		this.waitingSince.remove(cargo.id());
		return path.isPresent() && extend(shipment, state, path.get(), cargo.recipient());
	}

	private void extendFree(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge)
	{
		Set<VesselTopology.Directed> visited = visited(state);
		if (claim(shipment, state, edge, visited, true))
			return;
		VesselTopology.Component component = this.topology.component(edge);
		if (component == null)
			return;
		PeristalticMedium.Leg leg = state.leg();
		Set<VesselTopology.Directed> blocked = this.receptors.blocked(component, shipment.cargo().resource());
		List<PeristalticMedium.Leg> outgoing = this.topology.outgoing(edge.at(leg.forward()), leg.vessel());
		Vec3 direction = heading(edge, leg, true);
		List<Leg> ties = new ArrayList<>();
		double best = Double.NEGATIVE_INFINITY;
		for (Leg candidate : outgoing)
		{
			VesselTopology.Directed key = new VesselTopology.Directed(candidate);
			VesselTopology.Edge next = this.topology.edge(candidate.vessel());
			if (visited.size() / 2 >= FREE_HOPS || visited.contains(key) || blocked.contains(key) || next == null)
				continue;
			double score = direction.dot(heading(next, candidate, false));
			if (score > best + EPSILON)
			{
				ties.clear();
				best = score;
			}
			if (score >= best - EPSILON)
				ties.add(candidate);
		}
		if (ties.isEmpty() || !extend(shipment, state, List.of(ties.get(this.level.random.nextInt(ties.size()))), Optional.empty()))
			beginReturn(shipment);
	}

	private static Vec3 heading(VesselTopology.Edge edge, Leg leg, boolean end)
	{
		double length = edge.vessel().path().length();
		double step = Math.min(length, 0.05);
		return end ? edge.point(leg, length).subtract(edge.point(leg, length - step)).normalize() :
				edge.point(leg, step).subtract(edge.point(leg, 0)).normalize();
	}

	private boolean extend(PeristalticData.Shipment shipment, PeristalticMedium.State state, List<Leg> suffix,
						   Optional<TransportEndpoint> recipient)
	{
		TransportCargo cargo = shipment.cargo();
		ArrayList<PeristalticMedium.Leg> route = new ArrayList<>(state.legs().subList(0, state.cursor() + 1));
		if (route.size() + suffix.size() > VesselTopology.MAX_ROUTE_EDGES)
			return false;
		route.addAll(suffix);
		List<PeristalticMedium.Turn> turns = state.turns().stream().filter(turn -> turn.leg() < state.cursor()).toList();
		PeristalticMedium.State movement = new PeristalticMedium.State(route, state.cursor(), state.distance(), state.entryDistance(), turns);
		replace(shipment, cargo.revise(cargo.resource(), recipient, cargo.position(), false, Optional.of(movement)));
		return true;
	}

	/** Places an already owned free product in a vessel. A rejected insertion leaves ownership with the caller. */
	public Optional<UUID> enqueueFree(UUID vessel, double distance, boolean forward, TransportResource resource,
									 TransportCargo.Origin origin, int priority)
	{
		if (!this.level.getServer().isSameThread() || !this.data.writable() ||
				this.data.resources() >= PeristalticData.MAX_SHIPMENTS || !origin.position().dimension().equals(this.level.dimension()))
			return Optional.empty();
		VesselTopology.Edge edge = this.topology.edge(vessel);
		if (edge == null || !(distance >= 0 && distance <= edge.vessel().path().length()))
			return Optional.empty();
		PeristalticMedium.Leg leg = new Leg(vessel, edge.vessel().topologyVersion(), forward);
		PeristalticNetwork.Power power = power(edge);
		double demand = admissionDemand(edge, resource);
		if (power == null || !power.canAdmit(demand))
			return Optional.empty();
		double along = forward ? distance : edge.vessel().path().length() - distance;
		PeristalticMedium.State state = new PeristalticMedium.State(List.of(leg), 0, along, along);
		TransportLocation at = new TransportLocation(this.level.dimension(), edge.point(leg, along));
		TransportCargo created = TransportCargo.create(resource, origin, Optional.empty(), priority);
		TransportCargo cargo = copy(created, resource, at, false, Optional.of(state));
		PeristalticData.Shipment shipment = new PeristalticData.Shipment(Optional.empty(), cargo, this.level.getGameTime() + FREE_LIFETIME);
		this.data.shipments.put(cargo.id(), shipment);
		index(shipment);
		this.data.setDirty();
		power.admitted += demand;
		return Optional.of(cargo.id());
	}

	private boolean approach(PeristalticData.Shipment shipment, TransportLocation target, VesselProfiles.Vessel tissue, Power power)
	{
		TransportCargo cargo = shipment.cargo();
		Vec3 start = cargo.position().position();
		double distance = start.distanceTo(target.position());
		double cost = tissue.movementCost() * cargo.resource().volume(TransportDefinitions.get(this.level));
		double travelled = Math.min(distance, Math.min(tissue.speed(), power.remaining / cost));
		power.spend(cost * travelled);
		if (travelled >= distance)
			return true;
		TransportLocation position = new TransportLocation(this.level.dimension(), start.lerp(target.position(), travelled / distance));
		replace(shipment, copy(cargo, cargo.resource(), position, cargo.returning(), cargo.movement()));
		return false;
	}

	private void deliver(PeristalticData.Shipment shipment, PeristalticMedium.State state)
	{
		TransportCargo cargo = shipment.cargo();
		Optional<TransportEndpoint> target = cargo.returning() ? cargo.origin().endpoint() : cargo.recipient();
		VesselTopology.End end = new VesselTopology.End(state.leg().vessel(), state.leg().forward() != cargo.returning());
		Optional<TransportResource> remainder = Optional.of(cargo.resource());
		ReceptorStatus reason = ReceptorStatus.DESTINATION;
		if (target.orElse(null) instanceof BlockTransportEndpoint endpoint &&
				this.topology.terminal(endpoint).filter(end :: equals).isPresent())
		{
			if (!cargo.returning() && endpoint.available(this.level))
				reason = ReceptorStatus.FULL;
			remainder = cargo.returning() ? endpoint.returnResource(this.level, cargo.resource(), EXECUTE) :
					endpoint.insert(this.level, cargo.resource(), EXECUTE);
		}
		if (remainder.isEmpty())
		{
			if (cargo.returning())
				shipment.receptor().ifPresent(this.receptors :: returned);
			else
				shipment.receptor().ifPresent(this.receptors :: delivered);
			remove(shipment);
		}
		else if (cargo.returning())
		{
			replace(shipment, copy(cargo, remainder.get(), cargo.position(), true, Optional.empty()));
			pause(shipment);
		}
		else
			beginReturn(shipment, copy(cargo, remainder.get(), cargo.position(), true, cargo.movement()), reason);
	}

	void beginReturn(PeristalticData.Shipment shipment)
	{
		TransportCargo cargo = shipment.cargo();
		beginReturn(shipment, copy(cargo, cargo.resource(), cargo.position(), true, cargo.movement()), ReceptorStatus.WAITING);
	}

	private void beginReturn(PeristalticData.Shipment shipment, TransportCargo returning, ReceptorStatus reason)
	{
		if (shipment.cargo().returning() || this.data.shipments.get(returning.id()) != shipment)
			return;
		replace(shipment, returning);
		shipment.receptor().ifPresent(id -> this.receptors.retry(id, reason));
	}

	private void strand(PeristalticData.Shipment shipment)
	{
		TransportCargo cargo = shipment.cargo();
		replace(shipment, copy(cargo, cargo.resource(), cargo.position(), true, Optional.empty()));
		pause(shipment);
	}

	private void pause(PeristalticData.Shipment shipment)
	{
		shipment.receptor().ifPresent(this.receptors :: pause);
	}

	private void beginPowerTick(long tick)
	{
		if (this.powerTick != tick)
		{
			this.power.clear();
			this.credited.clear();
			this.powerTick = tick;
		}
	}

	private @Nullable Power power(VesselTopology.Edge edge)
	{
		beginPowerTick(this.level.getGameTime());
		VesselTopology.Component component = this.topology.component(edge);
		if (component == null)
			return null;
		return this.power.computeIfAbsent(component, key ->
		{
			double generated = key.generation(VesselProfiles.peristalsis(this.level).transmitterPower(), this.credited, this :: suppliesPower);
			return new Power(generated, key.maintenance);
		});
	}

	private boolean suppliesPower(BlockPos pos)
	{
		LevelChunk chunk = this.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		return chunk != null && chunk.getBlockEntity(pos) instanceof BioFluidTransmitter organ && organ.suppliesPower(this.level);
	}

	public Optional<PowerStatus> powerAt(BlockPos transmitter)
	{
		return powerStatus(this.topology.transmitterComponent(transmitter));
	}

	public Optional<PowerStatus> powerAt(BlockTransportEndpoint endpoint)
	{
		VesselTopology.End terminal = this.topology.terminal(endpoint).orElse(null);
		VesselTopology.Edge edge = terminal == null ? null : this.topology.edge(terminal.vessel());
		return edge == null ? Optional.empty() : powerStatus(this.topology.component(edge));
	}

	private Optional<PowerStatus> powerStatus(@Nullable VesselTopology.Component component)
	{
		if (component == null)
			return Optional.empty();
		// Jade requests can arrive before the next simulation step. Never reset or claim the tick budget here.
		PeristalticNetwork.Power budget = this.powerTick == this.lastTick ? this.power.get(component) : null;
		if (budget != null)
			return Optional.of(new PowerStatus(budget.generated, budget.maintenance, budget.remaining));
		double generated = component.generation(VesselProfiles.peristalsis(this.level).transmitterPower(), this :: suppliesPower);
		return Optional.of(new PowerStatus(generated, component.maintenance, Math.max(0, generated - component.maintenance)));
	}

	List<PeristalticMedium.LumenContact> contacts(TransportCargo cargo, TransportMedium.Step<PeristalticMedium.State> step, int limit)
	{
		if (cargo.returning() || limit <= 0 || !(cargo.movement().orElse(null) instanceof PeristalticMedium.State before))
			return List.of();
		PeristalticMedium.Leg leg = before.leg();
		VesselTopology.Edge edge = this.topology.edge(leg.vessel());
		if (edge == null || !leg.equals(step.state().leg()))
			return List.of();
		return this.reactions.probe(cargo, edge, before, step.state().distance() - before.distance(), limit);
	}

	/** Only current legs count, including returns and stopped cargo. Reservations also cover future legs. */
	public S2CVesselContents contents(VesselObject vessel, Vec3 hit)
	{
		EnumSet<S2CVesselContents.Condition> conditions = PeristalticContacts.conditions(this.level, vessel, hit);
		PeristalticNetwork.Stimulus stimulus = this.stimuli.get(vessel.id());
		if (stimulus != null && stimulus.until() > this.level.getGameTime() && stimulus.factor() != 1)
			conditions.add(stimulus.factor() > 1 ? S2CVesselContents.Condition.STIMULATED : S2CVesselContents.Condition.SLOWED);
		return contents(vessel.id(), List.copyOf(conditions));
	}

	public S2CVesselContents contents(UUID vessel)
	{
		return contents(vessel, List.of());
	}

	private S2CVesselContents contents(UUID vessel, List<S2CVesselContents.Condition> conditions)
	{
		ArrayList<TransportResource> variants = new ArrayList<TransportResource>();
		long[] amounts = new long[S2CVesselContents.MAX_ENTRIES];
		S2CVesselContents.Progress[] progress = new S2CVesselContents.Progress[amounts.length];
		InteractionCatalog catalog = InteractionCatalog.get(this.level);
		long now = this.level.getGameTime();
		int omitted = 0;
		for (UUID id : inLumen(vessel))
		{
			PeristalticData.Shipment shipment = this.data.shipments.get(id);
			if (shipment == null)
				continue;
			TransportResource resource = shipment.cargo().resource();
			int index = 0;
			while (index < variants.size() && (variants.get(index).type() != resource.type() ||
					!variants.get(index).sameVariant(resource)))
				index++;
			if (index == amounts.length)
			{
				omitted++;
				continue;
			}
			if (index == variants.size())
				variants.add(resource);
			amounts[index] += resource.amount();
			if (shipment.cargo().returning())
				continue;
			if (shipment.heat().stored() > 0)
				updateProgress(progress, index, HEATING, shipment.heat().remaining(now), PeristalticData.Heat.REQUIRED);
			for (TransportCargo.Exposure sample : shipment.cargo().exposures())
			{
				InteractionReaction reaction = catalog.get(sample.reaction()).orElse(null);
				if (reaction != null && reaction.trigger() instanceof InteractionBehaviors.Accumulated trigger)
					updateProgress(progress, index, sample.reaction(), sample.remaining(now, trigger.decay()), trigger.ticks());
			}
		}
		ArrayList<S2CVesselContents.Entry> entries = new ArrayList<S2CVesselContents.Entry>(variants.size());
		for (int i = 0; i < variants.size(); i++)
		{
			TransportResource resource = variants.get(i);
			entries.add(new S2CVesselContents.Entry(resource.displayName(), amounts[i],
					resource.type() == TransportReg.FLUID.get(), Optional.ofNullable(progress[i])));
		}
		return new S2CVesselContents(this.level.dimension().location(), vessel, entries, omitted, conditions);
	}

	private static void updateProgress(S2CVesselContents.Progress[] entries, int index, ResourceLocation reaction,
									   double stored, double threshold)
	{
		int percent = Math.min(100, (int)(stored * 100 / threshold));
		if (percent > 0 && (entries[index] == null || entries[index].percent() < percent))
			entries[index] = new S2CVesselContents.Progress(reaction, percent);
	}

	Set<UUID> inLumen(UUID vessel)
	{
		return this.movement.inLumen(vessel);
	}

	Optional<PeristalticData.Shipment> shipment(UUID id)
	{
		return Optional.ofNullable(this.data.shipments.get(id));
	}

	Optional<List<Leg>> reactionRoute(VesselTopology.Edge edge, Leg leg, BlockTransportEndpoint destination, TransportResource resource)
	{
		VesselTopology.Component component = this.topology.component(edge);
		VesselTopology.End terminal = this.topology.terminal(destination).orElse(null);
		if (component == null || terminal == null)
			return Optional.empty();
		HashSet<VesselTopology.Directed> blocked = new HashSet<>(this.receptors.blocked(component, resource));
		if (blocked.contains(new VesselTopology.Directed(leg)))
			return Optional.empty();
		blocked.add(new VesselTopology.Directed(leg.vessel(), true));
		blocked.add(new VesselTopology.Directed(leg.vessel(), false));
		return this.topology.route(edge.at(leg.forward()), terminal, Set.copyOf(blocked));
	}

	void recordExposure(UUID id, TransportCargo.Exposure exposure)
	{
		PeristalticData.Shipment shipment = this.data.shipments.get(id);
		if (shipment == null || !this.data.writable())
			return;
		this.data.shipments.put(id, shipment.withCargo(shipment.cargo().withExposure(exposure)));
		this.data.setDirty();
	}

	public boolean heat(InteractionExecutionPlan plan, InteractionParticipant.Cargo actor, double power, BooleanSupplier process)
	{
		UUID id = actor.cargo().id();
		PeristalticData.Shipment shipment = this.data.shipments.get(id);
		if (shipment == null || power <= 0 || !Double.isFinite(power) || shipment.cargo().returning() ||
				!(shipment.cargo().movement().orElse(null) instanceof PeristalticMedium.State state) ||
				!state.leg().vessel().equals(plan.contact().space()))
			return false;
		PeristalticData.Heat heat = shipment.heat().expose(this.level.getGameTime(), power);
		if (heat == shipment.heat())
			return false;
		if (heat.stored() >= PeristalticData.Heat.REQUIRED)
			return process.getAsBoolean();
		return plan.act(() ->
		{
			if (plan.changes().containsKey(actor.key()) || this.data.shipments.get(id) != shipment)
				return false;
			this.data.shipments.put(id, shipment.withHeat(heat));
			this.data.setDirty();
			return true;
		});
	}

	boolean commitReaction(VesselTopology.Edge edge, InteractionExecutionPlan plan,
						   Map<UUID, Optional<PeristalticData.Shipment>> changes,
						   List<PeristalticData.Shipment> products)
	{
		if (changes.isEmpty() && products.isEmpty())
			return this.data.writable() && plan.applyAction();
		int size = this.data.resources() + products.size();
		for (Map.Entry<UUID, Optional<PeristalticData.Shipment>> entry : changes.entrySet())
		{
			if (!this.data.shipments.containsKey(entry.getKey()))
				return false;
			if (entry.getValue().isEmpty())
				size--;
		}
		if (!this.data.writable() || size > PeristalticData.MAX_SHIPMENTS)
			return false;

		// Check the whole product batch before a pickup can remove anything from the world.
		double demand = 0;
		Set<UUID> ids = new HashSet<>();
		for (PeristalticData.Shipment product : products)
		{
			TransportCargo cargo = product.cargo();
			if (!ids.add(cargo.id()) || this.data.shipments.containsKey(cargo.id()))
				return false;
			if (cargo.movement().isPresent())
				demand += admissionDemand(edge, cargo.resource());
		}
		PeristalticNetwork.Power power = demand > 0 ? power(edge) : null;
		if (demand > 0 && (power == null || !power.canAdmit(demand)))
			return false;
		if (!plan.applyAction())
			return false;
		if (power != null)
			power.admitted += demand;
		for (Map.Entry<UUID, Optional<PeristalticData.Shipment>> entry : changes.entrySet())
		{
			PeristalticData.Shipment before = this.data.shipments.get(entry.getKey());
			if (entry.getValue().isEmpty())
				remove(before);
			else
			{
				PeristalticData.Shipment after = entry.getValue().get();
				replace(before, after.cargo());
				this.data.shipments.put(entry.getKey(), after);
			}
		}
		for (PeristalticData.Shipment product : products)
		{
			this.data.shipments.put(product.cargo().id(), product);
			index(product);
		}
		this.data.setDirty();
		return true;
	}

	boolean releaseReaction(PeristalticData.Shipment held)
	{
		TransportCargo cargo = held.cargo();
		int released = cargo.resource().release(this.level, cargo.position());
		Optional<TransportResource> remainder = cargo.resource().reducedBy(released);
		if (remainder.isEmpty())
			remove(held);
		else if (released > 0)
			replace(held, copy(cargo, remainder.get(), cargo.position(), true, Optional.empty()));
		return released == cargo.resource().amount();
	}

	private static TransportCargo copy(TransportCargo cargo, TransportResource resource, TransportLocation position,
									   boolean returning, Optional<TransportMedium.State> state)
	{
		return cargo.revise(resource, cargo.recipient(), position, returning, state);
	}

	private void index(PeristalticData.Shipment shipment)
	{
		TransportCargo cargo = shipment.cargo();
		if (cargo.movement().orElse(null) instanceof PeristalticMedium.State state)
		{
			indexReceptor(shipment, true);
			inboundRecipient(cargo).ifPresent(endpoint -> this.inbound.computeIfAbsent(endpoint, unused -> new LinkedHashSet<>()).add(cargo.id()));
			this.movement.add(cargo, state);
			indexRoute(state, cargo.id(), true);
		}
	}

	private void indexRoute(PeristalticMedium.State state, UUID id, boolean add)
	{
		for (PeristalticMedium.Leg leg : state.legs())
			if (add)
				this.routesByVessel.computeIfAbsent(leg.vessel(), unused -> new HashSet<>()).add(id);
			else
				this.routesByVessel.computeIfPresent(leg.vessel(), (key, ids) ->
				{
					ids.remove(id);
					return ids.isEmpty() ? null : ids;
				});
	}

	private void replace(PeristalticData.Shipment old, TransportCargo cargo)
	{
		this.pendingRoutes.remove(cargo.id());
		TransportMedium.State previousState = old.cargo().movement().orElse(null);
		TransportMedium.State nextState = cargo.movement().orElse(null);
		if (!(previousState instanceof PeristalticMedium.State before && nextState instanceof PeristalticMedium.State after &&
				before.legs().equals(after.legs())))
		{
			if (previousState instanceof PeristalticMedium.State state)
				indexRoute(state, cargo.id(), false);
			if (nextState instanceof PeristalticMedium.State state)
				indexRoute(state, cargo.id(), true);
		}
		if (old.cargo().movement().isPresent() != cargo.movement().isPresent())
			indexReceptor(old, cargo.movement().isPresent());
		if (cargo.movement().isEmpty() || cargo.returning() != old.cargo().returning() ||
				!old.cargo().recipient().equals(cargo.recipient()) || old.cargo().resource() != cargo.resource() ||
				previousState instanceof PeristalticMedium.State previous && nextState instanceof PeristalticMedium.State next &&
						!previous.leg().equals(next.leg()))
		{
			this.receptors.forget(cargo.id());
			this.waitingSince.remove(cargo.id());
		}
		this.movement.replace(old.cargo(), cargo);
		Optional<TransportEndpoint> before = inboundRecipient(old.cargo());
		Optional<TransportEndpoint> after = inboundRecipient(cargo);
		if (!before.equals(after))
		{
			removeInbound(old.cargo());
			after.ifPresent(endpoint -> this.inbound.computeIfAbsent(endpoint, unused -> new LinkedHashSet<>()).add(cargo.id()));
		}
		this.data.shipments.put(cargo.id(), old.withCargo(cargo));
		this.data.setDirty();
	}

	private void remove(PeristalticData.Shipment shipment)
	{
		this.waitingSince.remove(shipment.cargo().id());
		TransportCargo cargo = shipment.cargo();
		this.pendingRoutes.remove(cargo.id());
		this.receptors.forget(cargo.id());
		removeInbound(cargo);
		if (cargo.movement().orElse(null) instanceof PeristalticMedium.State state)
		{
			this.movement.remove(cargo.id(), state);
			indexRoute(state, cargo.id(), false);
		}
		this.data.shipments.remove(cargo.id());
		indexReceptor(shipment, false);
		this.data.setDirty();
	}

	private void indexReceptor(PeristalticData.Shipment shipment, boolean add)
	{
		if (shipment.receptor().isEmpty())
			return;
		UUID receptor = shipment.receptor().get();
		UUID id = shipment.cargo().id();
		if (add)
			this.byReceptor.computeIfAbsent(receptor, key -> new LinkedHashSet<>()).add(id);
		else
			this.byReceptor.computeIfPresent(receptor, (key, ids) ->
			{
				ids.remove(id);
				return ids.isEmpty() ? null : ids;
			});
	}

	private static Optional<TransportEndpoint> inboundRecipient(TransportCargo cargo)
	{
		return cargo.returning() || cargo.movement().isEmpty() ? Optional.empty() : cargo.recipient();
	}

	private void removeInbound(TransportCargo cargo)
	{
		inboundRecipient(cargo).ifPresent(endpoint -> this.inbound.computeIfPresent(endpoint, (key, ids) ->
		{
			ids.remove(cargo.id());
			return ids.isEmpty() ? null : ids;
		}));
	}

	int inbound(BlockTransportEndpoint endpoint, ResourcePredicate predicate, int limit)
	{
		int count = 0;
		for (UUID id : this.inbound.getOrDefault(endpoint, Set.of()))
		{
			if (count >= limit)
				break;
			TransportResource resource = this.data.shipments.get(id).cargo().resource();
			if (predicate.test(resource))
				count += Math.min(limit - count, resource.amount());
		}
		return count;
	}

	int capacity(BlockTransportEndpoint endpoint, TransportResource resource)
	{
		return capacity(endpoint, resource, resource.amount());
	}

	int capacity(BlockTransportEndpoint endpoint, TransportResource resource, int requested)
	{
		if (requested <= 0)
			return 0;
		ArrayList<TransportResource> reservations = new ArrayList<TransportResource>();
		for (Direction side : Direction.values())
		{
			BlockTransportEndpoint face = new BlockTransportEndpoint(endpoint.block(), side, endpoint.adapter());
			for (UUID id : this.inbound.getOrDefault(face, Set.of()))
			{
				TransportResource reserved = this.data.shipments.get(id).cargo().resource();
				if (reserved.type() != resource.type())
					continue;
				// Other faces may expose the same slots in a different order.
				if (side != endpoint.side())
					return 0;
				reservations.add(reserved);
			}
		}
		return endpoint.capacity(this.level, resource, requested, reservations);
	}

	/** Reads only the inspected receptor and its indexed deliveries. Never starts a route search. */
	public S2CReceptorStatus inspect(ReceptorObject object, long revision)
	{
		ReceptorMode mode = object.configuration().mode();
		ReceptorSettings settings = object.configuration().settings();
		ReceptorStatus status = this.receptors.status(object);
		Set<UUID> shipments = this.byReceptor.getOrDefault(object.id(), Set.of());
		int active = shipments.size();
		int limit = mode == ReceptorTypes.SERVO.get() ? ReceptorPlanner.SERVO_SHIPMENT_LIMIT : DEFAULT_SHIPMENT_LIMIT;
		UUID vessel = object.anchor().object();
		if (!this.data.writable() || !WorldObjectManager.get(this.level).writable())
			status = ReceptorStatus.READ_ONLY;
		else if (status != ReceptorStatus.PAUSED && status != ReceptorStatus.UNCONFIGURED &&
				status != ReceptorStatus.INVALID_FILTER && status != ReceptorStatus.FILTER)
		{
			VesselTopology.Component component = this.topology.indexedComponent(vessel);
			if (!this.topology.isLoaded(vessel))
				status = ReceptorStatus.UNLOADED;
			else if (component == null || !component.ready())
				status = ReceptorStatus.SEARCHING;
			else if (powerStatus(component).orElseThrow().generated() <= component.maintenance)
				status = ReceptorStatus.NO_POWER;
			else if (active >= limit)
				status = ReceptorStatus.LIMIT;
		}
		int stored = -1;
		int incoming = 0;
		BlockTransportEndpoint endpoint = settings.recipient().orElse(null);
		if (mode == ReceptorTypes.RETRIEVER.get() && endpoint != null && settings.defined(this.level) && endpoint.available(this.level))
		{
			ResourcePredicate predicate = this.receptors.predicate(object);
			stored = endpoint.stock(this.level, predicate, Integer.MAX_VALUE, true);
			incoming = inbound(endpoint, predicate, Integer.MAX_VALUE);
		}
		List<Face> sources = mode == ReceptorTypes.RETRIEVER.get() ? settings.sources().stream().map(Face :: of).toList() :
				settings.source().stream().map(Face :: of).toList();
		Optional<S2CReceptorStatus.Face> destination = settings.recipient().map(Face :: of);
		List<Leg> route = List.of();
		for (UUID id : shipments)
		{
			TransportCargo cargo = this.data.shipments.get(id).cargo();
			if (cargo.returning() || !(cargo.movement().orElse(null) instanceof PeristalticMedium.State state))
				continue;
			route = state.legs();
			if (destination.isEmpty() && cargo.recipient().orElse(null) instanceof BlockTransportEndpoint recipient)
				destination = Optional.of(Face.of(recipient));
			break;
		}
		return new S2CReceptorStatus(this.level.dimension().location(), object.id(), revision, status, active, limit,
				settings.amount(), settings.interval(), settings.stock(), stored, incoming, settings.direction(), settings.deny(),
				sources, destination, route);
	}

	public ReceptorNetwork receptorNetwork(UUID receptor, UUID vessel)
	{
		VesselTopology.Edge edge = this.topology.edge(vessel);
		VesselTopology.Component component = edge == null ? null : this.topology.component(edge);
		boolean paused = this.data.pausedReceptors.contains(receptor);
		if (component == null)
			return new ReceptorNetwork(Optional.empty(), false, paused, List.of());
		List<BlockTransportEndpoint> endpoints = new ArrayList<>();
		for (VesselTopology.End end : component.terminals)
		{
			if (endpoints.size() >= 64)
				break;
			this.receptors.endpoint(end, TransportReg.BLOCK_ITEM.get()).filter(endpoint -> endpoint.available(this.level)).ifPresent(endpoints :: add);
			this.receptors.endpoint(end, TransportReg.BLOCK_FLUID.get()).filter(endpoint -> endpoint.available(this.level)).ifPresent(endpoints :: add);
		}
		PeristalticNetwork.Power power = power(edge);
		return new ReceptorNetwork(Optional.ofNullable(component.representative), power != null && power.generated > power.maintenance,
				paused, endpoints.stream().limit(64).toList());
	}

	public boolean inReceptorNetwork(UUID vessel, BlockTransportEndpoint endpoint)
	{
		VesselTopology.Edge edge = this.topology.edge(vessel);
		VesselTopology.Component component = edge == null ? null : this.topology.component(edge);
		return component != null && this.receptors.belongs(endpoint, component);
	}

	public record ReceptorNetwork(Optional<UUID> id, boolean powered, boolean paused, List<BlockTransportEndpoint> endpoints)
	{
	}

	record Admission(PeristalticMedium.State state, TransportLocation position, Power power, double demand)
	{
		PeristalticMedium.State commit()
		{
			this.power.admitted += this.demand;
			return this.state;
		}
	}

	public record PowerStatus(double generated, double maintenance, double remaining)
	{
		public double load()
		{
			return Math.max(this.maintenance, this.generated - this.remaining);
		}

		public double movement()
		{
			return load() - this.maintenance;
		}
	}

	private static final class Power
	{
		private final double generated;
		private final double maintenance;
		private double remaining;
		private double admitted;

		private boolean canAdmit(double demand)
		{
			return this.remaining > EPSILON && this.admitted + demand <= this.remaining;
		}

		private Power(double generated, double maintenance)
		{
			this.generated = generated;
			this.maintenance = maintenance;
			this.remaining = Math.max(0, generated - maintenance);
		}

		private void spend(double amount)
		{
			this.remaining = Math.max(0, this.remaining - amount);
		}
	}
}
