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
import com.arcanc.biomorphosis.content.network.packets.S2CVesselFlow;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.EXECUTE;
import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.SIMULATE;

/** One authoritative peristaltic cargo and order store per dimension. */
public final class PeristalticNetwork
{
	private static final int SHIPMENT_BUDGET = 256;
	static final int DEFAULT_SHIPMENT_LIMIT = 4;
	private static final int ORDER_BUDGET = 24;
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
	private final ArrayDeque<UUID> moving = new ArrayDeque<>();
	private final ArrayDeque<UUID> returning = new ArrayDeque<>();
	private final LinkedHashSet<UUID> orders = new LinkedHashSet<>();
	private final Map<UUID, Long> deadlines = new HashMap<>();
	private final Map<UUID, Integer> byOrder = new HashMap<>();
	private final Map<UUID, Set<UUID>> routesByVessel = new HashMap<>();
	private final Map<UUID, Set<UUID>> byVessel = new HashMap<>();
	private final Map<TransportEndpoint, Set<UUID>> inbound = new HashMap<>();
	private final Map<UUID, Double> reserved = new HashMap<>();
	private final Map<VesselTopology.Component, Power> power = new HashMap<>();
	private final List<FlowSample> flowSamples = new ArrayList<>();
	private boolean topologyReady;
	private long powerTick = Long.MIN_VALUE;
	private long lastTick = Long.MIN_VALUE;
	private int claimBudget;

	private PeristalticNetwork(ServerLevel level)
	{
		this.level = level;
		this.topology = new VesselTopology(level);
		this.data = PeristalticData.get(level);
		this.receptors = new ReceptorPlanner(level, this.topology, this, this.data);
		this.reactions = new PeristalticReactions(level, this.topology, this);
		this.orders.addAll(this.data.orders.keySet());
		for (PeristalticData.Shipment shipment : this.data.shipments.values())
			index(shipment);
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
		if (!this.data.writable())
			return Optional.empty();
		List<Runnable> updates = new ArrayList<>();
		for (UUID id : this.routesByVessel.getOrDefault(old.id(), Set.of()))
		{
			var shipment = this.data.shipments.get(id);
			var cargo = shipment.cargo();
			var state = (PeristalticMedium.State)cargo.movement().orElseThrow();
			var moved = state.remap(old.id(), old.topologyVersion(), map);
			var position = cargo.position();
			if (state.leg().vessel().equals(old.id()) && state.leg().topologyVersion() == old.topologyVersion())
			{
				double physical = VesselPathRemap.physical(moved.distance(), replacement.path().length(), moved.leg().forward());
				position = new TransportLocation(this.level.dimension(), replacement.along(physical, 0).orElseThrow().position());
			}
			var updated = copy(cargo, cargo.resource(), position, cargo.returning(), Optional.of(moved));
			updates.add(() -> replace(shipment, updated, shipment.reservedVolume()));
		}
		return Optional.of(() -> updates.forEach(Runnable :: run));
	}

	public void vesselSpliced(VesselObject original, VesselObject first, VesselObject second, double firstEnd, double secondStart)
	{
		if (!this.level.getServer().isSameThread())
			throw new IllegalStateException("Peristaltic transport requires the server thread");
		if (!this.data.writable())
			return;
		var splice = new VesselSplice(original, first, second, firstEnd, secondStart);
		for (UUID id : List.copyOf(this.routesByVessel.getOrDefault(original.id(), Set.of())))
		{
			var shipment = this.data.shipments.get(id);
			var cargo = shipment.cargo();
			if (!(cargo.movement().orElse(null) instanceof PeristalticMedium.State state) ||
					state.legs().stream().noneMatch(splice :: changes))
				continue;
			var movement = splice.remap(state);
			if (movement.isPresent())
				replace(shipment, copy(cargo, cargo.resource(), cargo.position(), cargo.returning(), Optional.of(movement.get())),
						shipment.reservedVolume());
			else
				strand(shipment);
		}
	}

	public boolean canConnect(BlockTransportEndpoint endpoint)
	{
		return this.topologyReady && this.topology.terminal(endpoint).isPresent() && endpoint.available(this.level);
	}

	public Optional<UUID> configure(UUID owner, BlockTransportEndpoint source, BlockTransportEndpoint destination,
									ResourcePredicate predicate, int amount, int interval, int priority)
	{
		if (!this.data.writable() || source.sameFace(destination) || !canConnect(source) || !canConnect(destination))
			return Optional.empty();
		if (amount < 1 || amount > 64000 || interval < 1 || interval > 1200 || priority < -1000 || priority > 1000)
			throw new IllegalArgumentException("Invalid peristaltic order quantities");
		for (PeristalticData.Order order : this.data.orders.values())
			if (order.source().equals(source) && order.destination().equals(destination))
			{
				if (!owner.equals(order.owner()))
					return Optional.empty();
				saveOrder(new PeristalticData.Order(order.id(), owner, source, destination, predicate, amount, interval, priority, false));
				return Optional.of(order.id());
			}
		if (this.data.orders.size() >= PeristalticData.MAX_ORDERS)
			return Optional.empty();
		UUID id = UUID.randomUUID();
		saveOrder(new PeristalticData.Order(id, owner, source, destination, predicate, amount, interval, priority, false));
		return Optional.of(id);
	}

	private void saveOrder(PeristalticData.Order order)
	{
		this.data.orders.put(order.id(), order);
		this.orders.add(order.id());
		this.deadlines.remove(order.id());
		this.data.setDirty();
	}

	public boolean removeOrder(UUID id)
	{
		if (!this.data.writable() || this.data.orders.remove(id) == null)
			return false;
		this.orders.remove(id);
		this.deadlines.remove(id);
		this.data.setDirty();
		return true;
	}

	public boolean removeOrder(UUID owner, BlockTransportEndpoint source, BlockTransportEndpoint destination)
	{
		var id = this.data.orders.values().stream().filter(order -> order.owner().equals(owner) &&
				order.source().equals(source) && order.destination().equals(destination)).map(PeristalticData.Order :: id).findFirst();
		return id.isPresent() && removeOrder(id.get());
	}

	public List<OrderStatus> orders()
	{
		return this.data.orders.values().stream().map(order -> new OrderStatus(order.id(), order.source(), order.destination(),
				order.paused(), this.byOrder.getOrDefault(order.id(), 0))).toList();
	}

	public List<TransportCargo> heldCargo()
	{
		return this.data.shipments.values().stream().map(PeristalticData.Shipment :: cargo).
				filter(cargo -> cargo.movement().isEmpty()).toList();
	}

	public Optional<TransportCargo> cargo(UUID id)
	{
		var shipment = this.data.shipments.get(id);
		return shipment == null ? Optional.empty() : Optional.of(shipment.cargo());
	}

	public boolean recover(UUID id, TransportEndpoint endpoint)
	{
		PeristalticData.Shipment shipment = this.data.shipments.get(id);
		if (!this.data.writable() || shipment == null || shipment.cargo().movement().isPresent() || !endpoint.available(this.level))
			return false;
		var resource = shipment.cargo().resource();
		var remainder = endpoint.insert(this.level, resource, EXECUTE);
		if (remainder.isPresent() && remainder.get().amount() == resource.amount())
			return false;
		if (remainder.isEmpty())
			remove(shipment);
		else
			replace(shipment, copy(shipment.cargo(), remainder.get(), shipment.cargo().position(), true, Optional.empty()), 0);
		return true;
	}

	void tick()
	{
		long time = this.level.getGameTime();
		if (this.lastTick == time || !this.data.writable())
			return;
		this.lastTick = time;
		long revision = this.topology.revision();
		this.topologyReady = this.topology.update();
		if (revision != this.topology.revision())
			this.receptors.invalidate();
		if (!this.topologyReady)
			return;
		this.power.clear();
		this.powerTick = time;
		this.claimBudget = 32;
		int returned = tickQueue(this.returning, SHIPMENT_BUDGET);
		tickQueue(this.moving, Math.max(SHIPMENT_BUDGET / 4, SHIPMENT_BUDGET - returned));
		this.receptors.tick(time);
		int count = Math.min(ORDER_BUDGET, this.orders.size());
		for (int index = 0; index < count; index++)
		{
			UUID id = this.orders.removeFirst();
			var order = this.data.orders.get(id);
			if (order != null && !order.paused())
			{
				this.orders.add(id);
				if (time >= this.deadlines.getOrDefault(id, Long.MIN_VALUE))
					dispatch(order, time);
			}
		}
		this.reactions.tick();
		sendFlowSamples();
	}

	private int tickQueue(ArrayDeque<UUID> queue, int budget)
	{
		int count = Math.min(budget, queue.size());
		List<PeristalticData.Shipment> batch = new ArrayList<>(count);
		for (int i = 0; i < count; i++)
		{
			var shipment = this.data.shipments.get(queue.removeFirst());
			if (shipment != null)
				batch.add(shipment);
		}
		batch.sort(Comparator.comparingInt((PeristalticData.Shipment shipment) -> shipment.cargo().priority()).reversed());
		for (var shipment : batch)
		{
			move(shipment);
			var after = this.data.shipments.get(shipment.cargo().id());
			if (after != null && after.cargo().movement().isPresent())
				(after.cargo().returning() ? this.returning : this.moving).addLast(after.cargo().id());
		}
		return count;
	}

	private void dispatch(PeristalticData.Order order, long time)
	{
		this.deadlines.put(order.id(), time + order.interval());
		send(order.id(), order.source(), Optional.of(order.destination()), order.predicate(), order.amount(),
				order.priority(), false, Vec3.ZERO, DEFAULT_SHIPMENT_LIMIT);
	}

	boolean send(UUID id, BlockTransportEndpoint source, Optional<BlockTransportEndpoint> destination, ResourcePredicate predicate,
				 int limit, int priority, boolean automatic, Vec3 preferred, int shipmentLimit)
	{
		if (limit <= 0 || this.data.shipments.size() >= PeristalticData.MAX_SHIPMENTS || this.byOrder.getOrDefault(id, 0) >= shipmentLimit ||
				!canConnect(source) || destination.filter(target -> source.sameFace(target) || !canConnect(target)).isPresent())
			return false;
		var simulated = source.extract(this.level, predicate, limit, SIMULATE);
		if (simulated.isEmpty())
			return false;
		var offered = simulated.get();
		int quantity = destination.filter(target -> target.resourceTypes().contains(offered.type())).
				map(target -> capacity(target, offered)).orElse(offered.amount());
		if (quantity <= 0)
			return false;
		var legs = destination.isPresent() ? route(source, destination.get(), offered.withAmount(quantity)) : initialLeg(source);
		if (legs.isEmpty())
			return false;
		quantity = Math.min(quantity, spaceFor(legs.get(), offered));
		if (quantity <= 0 || !predicate.test(offered.withAmount(quantity)) || prepare(legs.get(), offered.withAmount(quantity)).isEmpty())
			return false;

		var actual = source.extract(this.level, predicate, quantity, EXECUTE);
		if (actual.isEmpty())
			return false;

		var origin = new TransportCargo.Origin(source.connection(), Optional.of(source));
		var recipient = destination.map(target -> (TransportEndpoint)target);
		var created = TransportCargo.create(actual.get(), origin, recipient, priority);
		long expires = destination.isEmpty() ? this.level.getGameTime() + FREE_LIFETIME : 0;
		var shipment = new PeristalticData.Shipment(id, created, 0, automatic, preferred, expires);
		this.data.shipments.put(created.id(), shipment);
		index(shipment);
		this.data.setDirty();

		// Take custody of the EXECUTE result before rechecking the actual resource.
		try
		{
			var admission = predicate.test(created.resource()) ? prepare(legs.get(), created.resource()) : Optional.<Admission>empty();
			if (admission.isPresent())
			{
				Admission admitted = admission.get();
				replace(shipment, copy(created, created.resource(), admitted.position, false, Optional.of(admitted.state)), admitted.volume);
				this.moving.addLast(created.id());
				return true;
			}
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.error("Could not admit peristaltic cargo {} for controller {}", created.id(), id, exception);
		}
		pause(shipment);
		return false;
	}

	private Optional<List<Leg>> initialLeg(BlockTransportEndpoint source)
	{
		return this.topology.terminal(source).flatMap(end -> Optional.ofNullable(this.topology.edge(end.vessel())).
				map(edge -> List.of(new Leg(end.vessel(), edge.vessel().topologyVersion(), !end.last()))));
	}

	private int spaceFor(List<Leg> legs, TransportResource resource)
	{
		double unit = TransportDefinitions.get(this.level).unitVolume(resource);
		int quantity = resource.amount();
		for (var leg : legs)
		{
			var edge = this.topology.edge(leg.vessel());
			if (edge == null)
				return 0;
			double capacity = edge.vessel().path().length() * edge.vessel().tissue().volumePerBlock();
			quantity = Math.min(quantity, (int)Math.floor(Math.max(0, capacity - this.reserved.getOrDefault(leg.vessel(), 0.0)) / unit));
		}
		return quantity;
	}

	Optional<List<Leg>> route(BlockTransportEndpoint source, BlockTransportEndpoint destination, TransportResource resource)
	{
		if (!this.topologyReady)
			return Optional.empty();
		var from = this.topology.terminal(source);
		var to = this.topology.terminal(destination);
		if (from.isEmpty() || to.isEmpty())
			return Optional.empty();
		var edge = this.topology.edge(from.get().vessel());
		var component = edge == null ? null : this.topology.component(edge);
		return component == null ? Optional.empty() : this.topology.route(from.get(), to.get(), this.receptors.blocked(component, resource)).
				filter(legs -> !legs.isEmpty());
	}

	Optional<Admission> prepare(BlockTransportEndpoint source, BlockTransportEndpoint destination, TransportResource resource)
	{
		return route(source, destination, resource).flatMap(legs -> prepare(legs, resource));
	}

	private Optional<Admission> prepare(List<Leg> legs, TransportResource resource)
	{
		var first = this.topology.edge(legs.getFirst().vessel());
		if (first == null)
			return Optional.empty();
		var power = power(first);
		if (power == null || power.remaining <= EPSILON ||
				power.remaining < VesselProfiles.peristalsis(this.level).admissionPower())
			return Optional.empty();
		double volume = resource.volume(TransportDefinitions.get(this.level));
		var component = this.topology.component(first);
		var blocked = component == null ? Set.<VesselTopology.Directed>of() : this.receptors.blocked(component, resource);
		for (var leg : legs)
		{
			var edge = this.topology.edge(leg.vessel());
			if (edge == null || edge.vessel().topologyVersion() != leg.topologyVersion() ||
					blocked.contains(new VesselTopology.Directed(leg)) ||
					this.reserved.getOrDefault(leg.vessel(), 0.0) + volume >
							edge.vessel().path().length() * edge.vessel().tissue().volumePerBlock())
				return Optional.empty();
		}
		var state = new PeristalticMedium.State(legs, 0, 0);
		return Optional.of(new Admission(state, new TransportLocation(this.level.dimension(), first.point(state.leg(), 0)), volume));
	}

	private void move(PeristalticData.Shipment shipment)
	{
		TransportCargo cargo = shipment.cargo();
		if (!(cargo.movement().orElse(null) instanceof PeristalticMedium.State state))
			return;
		var leg = state.leg();
		var edge = this.topology.edge(leg.vessel());
		if (!this.topology.exists(leg) || edge == null && this.topology.isLoaded(leg.vessel()))
		{
			strand(shipment);
			return;
		}
		if (edge == null || !this.topology.isLoaded(leg.vessel()))
			return;

		if (!cargo.returning() && (!shipment.automatic() && !this.data.orders.containsKey(shipment.order()) ||
				cargo.recipient().isEmpty() && this.level.getGameTime() >= shipment.expires()))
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
		var onVessel = new TransportLocation(this.level.dimension(), edge.point(state.leg(), state.distance()));
		boolean aligned = onVessel.position().distanceToSqr(cargo.position().position()) <= EPSILON * EPSILON;
		if (aligned)
			this.reactions.observe(cargo, edge, state, 0);
		var power = power(edge);
		if (power == null || power.remaining <= EPSILON)
			return;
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
			if (approach(shipment, onVessel, edge.vessel().tissue(), power))
				replace(shipment, copy(cargo, cargo.resource(), onVessel, cargo.returning(), cargo.movement()),
						shipment.reservedVolume());
			return;
		}
		if (!cargo.returning() && cargo.recipient().isEmpty() && (this.level.getGameTime() + cargo.id().hashCode()) % 5 == 0 &&
				claim(shipment, state, edge, visited(state)))
			return;
		var step = TransportRegistries.PERISTALTIC.get().advance(this.level, cargo, state);
		if (step.state() == state)
			return;
		if (!cargo.returning())
		{
			var rejected = this.receptors.rejection(leg, edge.vessel(), length, state.distance(), step.state().distance(), cargo.resource());
			if (rejected.isPresent())
			{
				double distance = rejected.getAsDouble();
				power.remaining += movementCost(edge, cargo.resource()) * (step.state().distance() - distance);
				var at = new TransportLocation(this.level.dimension(), edge.point(leg, distance));
				var stopped = state.at(state.cursor(), distance);
				replace(shipment, copy(cargo, cargo.resource(), at, true, Optional.of(stopped)), 0);
				observeFlow(edge, state, distance, at.position(), cargo.resource());
				pause(shipment);
				return;
			}
		}
		var updated = cargo.advanced(step);
		this.reactions.observe(cargo, edge, state, step.state().distance() - state.distance());
		replace(shipment, updated, shipment.reservedVolume());
		observeFlow(edge, state, step.state().distance(), updated.position().position(), cargo.resource());
	}

	private void observeFlow(VesselTopology.Edge edge, PeristalticMedium.State state, double next, Vec3 position, TransportResource resource)
	{
		if (this.level.players().isEmpty() || Math.abs(next - state.distance()) <= EPSILON)
			return;
		var leg = state.leg();
		double length = edge.vessel().path().length();
		float from = (float)(leg.forward() ? state.distance() : length - state.distance());
		float to = (float)(leg.forward() ? next : length - next);
		double volume = resource.volume(TransportDefinitions.get(this.level));
		float strength = (float)(0.55 + 0.45 * Math.min(1, Math.sqrt(volume / 12)));
		var type = TransportRegistries.RESOURCES.getKey(resource.type());
		if (type != null)
			this.flowSamples.add(new FlowSample(position, leg.vessel(), edge.vessel().geometryVersion(), new S2CVesselFlow.Appearance(type, resource.variant()),
					new S2CVesselFlow.Motion(from, to, strength, (float)volume)));
	}

	private void sendFlowSamples()
	{
		if (this.flowSamples.isEmpty())
			return;
		for (var player : this.level.players())
		{
			var palette = new ArrayList<S2CVesselFlow.Appearance>();
			var paletteIndices = new HashMap<S2CVesselFlow.Appearance, Byte>();
			var pulses = new ArrayList<S2CVesselFlow.Pulse>();
			for (var sample : this.flowSamples)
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
		var cargo = shipment.cargo();
		var selection = this.reactions.productDestination(cargo, edge, Map.of());
		if (selection.pending())
			return;
		var target = selection.target().orElse(null);
		if (target == null)
		{
			replace(shipment.resolvedReceiver(), cargo, shipment.reservedVolume());
			return;
		}
		if (target.legs().size() >= VesselTopology.MAX_ROUTE_EDGES ||
				spaceFor(target.legs(), cargo.resource()) < cargo.resource().amount())
			return;
		var leg = state.leg();
		boolean forward = selection.forward();
		double distance = forward == leg.forward() ? state.distance() : edge.vessel().path().length() - state.distance();
		var route = new ArrayList<Leg>();
		route.add(new Leg(leg.vessel(), leg.topologyVersion(), forward));
		route.addAll(target.legs());
		var movement = new PeristalticMedium.State(route, 0, distance, distance);
		var routed = new TransportCargo(cargo.id(), cargo.resource(), cargo.origin(), Optional.of(target.endpoint()), cargo.position(),
				cargo.priority(), false, cargo.history(), Optional.of(movement));
		replace(shipment, routed, shipment.reservedVolume());
		this.receptors.served(target.receptor().id());
	}

	TransportMedium.Step<PeristalticMedium.State> advance(TransportCargo cargo, PeristalticMedium.State state)
	{
		var edge = this.topology.edge(state.leg().vessel());
		var power = edge == null ? null : power(edge);
		if (power == null || power.remaining <= EPSILON || edge.vessel().topologyVersion() != state.leg().topologyVersion())
			return new TransportMedium.Step<>(state, List.of(cargo.position().position()), false);

		var path = edge.vessel().path();
		var tissue = edge.vessel().tissue();
		double cost = movementCost(edge, cargo.resource());
		double grant = Math.min(tissue.speed(), power.remaining / cost);
		double stop = cargo.returning() ? state.legStart(state.cursor(), path.length()) : state.legEnd(state.cursor(), path.length());
		double to = cargo.returning() ? Math.max(stop, state.distance() - grant) : Math.min(stop, state.distance() + grant);
		boolean forward = state.leg().forward();
		var sweep = path.sweep(forward ? state.distance() : path.length() - state.distance(),
				forward ? to : path.length() - to, 64);
		double distance = sweep.points().size() < 64 ? to : forward ? sweep.distance() : path.length() - sweep.distance();
		if (distance == state.distance())
			return new TransportMedium.Step<>(state, List.of(cargo.position().position()), false);
		power.spend(cost * Math.abs(distance - state.distance()));

		// The cached cargo position is authoritative at the start of the sweep.
		var points = new ArrayList<>(sweep.points());
		points.set(0, cargo.position().position());
		var next = state.at(state.cursor(), distance);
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
		var leg = state.legs().get(cursor);
		var next = this.topology.edge(leg.vessel());
		if (!this.topology.exists(leg) || next == null && this.topology.isLoaded(leg.vessel()))
		{
			if (cargo.returning())
				strand(shipment);
			else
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
			else
				beginReturn(shipment);
			return;
		}
		double length = next.vessel().path().length();
		double distance = cargo.returning() ? state.legEnd(cursor, length) : state.legStart(cursor, length);
		var position = new TransportLocation(this.level.dimension(), next.point(leg, distance));
		if (!approach(shipment, position, next.vessel().tissue(), power))
			return;
		replace(shipment, copy(cargo, cargo.resource(), position, cargo.returning(),
				Optional.of(state.at(cursor, distance))), shipment.reservedVolume());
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
						  Set<VesselTopology.Directed> visited)
	{
		if (this.claimBudget <= 0)
			return false;
		this.claimBudget--;
		var choice = this.receptors.claim(shipment.cargo(), edge, state.leg(), visited).target().orElse(null);
		if (choice == null || !extend(shipment, state, choice.legs(), Optional.of(choice.endpoint())))
			return false;
		this.receptors.served(choice.receptor().id());
		return true;
	}

	private void extendFree(PeristalticData.Shipment shipment, PeristalticMedium.State state, VesselTopology.Edge edge)
	{
		var visited = visited(state);
		if (claim(shipment, state, edge, visited))
			return;
		var component = this.topology.component(edge);
		if (component == null)
			return;
		var leg = state.leg();
		var blocked = this.receptors.blocked(component, shipment.cargo().resource());
		var outgoing = this.topology.outgoing(edge.at(leg.forward()), leg.vessel());
		Vec3 direction = state.cursor() == 0 && shipment.preferred().lengthSqr() > EPSILON ?
				shipment.preferred().normalize() : heading(edge, leg, true);
		List<Leg> ties = new ArrayList<>();
		double best = Double.NEGATIVE_INFINITY;
		for (Leg candidate : outgoing)
		{
			var key = new VesselTopology.Directed(candidate);
			var next = this.topology.edge(candidate.vessel());
			if (visited.size() / 2 >= FREE_HOPS || visited.contains(key) || blocked.contains(key) || next == null ||
					spaceFor(List.of(candidate), shipment.cargo().resource()) < shipment.cargo().resource().amount())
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
		var cargo = shipment.cargo();
		var route = new ArrayList<>(state.legs().subList(0, state.cursor() + 1));
		if (route.size() + suffix.size() > VesselTopology.MAX_ROUTE_EDGES ||
				spaceFor(suffix, cargo.resource()) < cargo.resource().amount())
			return false;
		route.addAll(suffix);
		var turns = state.turns().stream().filter(turn -> turn.leg() < state.cursor()).toList();
		var movement = new PeristalticMedium.State(route, state.cursor(), state.distance(), state.entryDistance(), turns);
		replace(shipment, new TransportCargo(cargo.id(), cargo.resource(), cargo.origin(), recipient, cargo.position(),
				cargo.priority(), false, cargo.history(), Optional.of(movement)), shipment.reservedVolume());
		return true;
	}

	/** Places an already owned free product in a vessel. A rejected insertion leaves ownership with the caller. */
	public Optional<UUID> enqueueFree(UUID vessel, double distance, boolean forward, TransportResource resource,
									 TransportCargo.Origin origin, int priority)
	{
		if (!this.level.getServer().isSameThread() || !this.data.writable() || !this.topologyReady ||
				this.data.shipments.size() >= PeristalticData.MAX_SHIPMENTS || !origin.position().dimension().equals(this.level.dimension()))
			return Optional.empty();
		var edge = this.topology.edge(vessel);
		if (edge == null || !(distance >= 0 && distance <= edge.vessel().path().length()))
			return Optional.empty();
		var leg = new Leg(vessel, edge.vessel().topologyVersion(), forward);
		if (spaceFor(List.of(leg), resource) < resource.amount())
			return Optional.empty();
		double along = forward ? distance : edge.vessel().path().length() - distance;
		var state = new PeristalticMedium.State(List.of(leg), 0, along, along);
		var at = new TransportLocation(this.level.dimension(), edge.point(leg, along));
		var created = TransportCargo.create(resource, origin, Optional.empty(), priority);
		var cargo = copy(created, resource, at, false, Optional.of(state));
		var shipment = new PeristalticData.Shipment(cargo.id(), cargo, resource.volume(TransportDefinitions.get(this.level)),
				true, Vec3.ZERO, this.level.getGameTime() + FREE_LIFETIME);
		this.data.shipments.put(cargo.id(), shipment);
		index(shipment);
		this.data.setDirty();
		return Optional.of(cargo.id());
	}

	private boolean approach(PeristalticData.Shipment shipment, TransportLocation target, VesselProfiles.Vessel tissue, Power power)
	{
		TransportCargo cargo = shipment.cargo();
		var start = cargo.position().position();
		double distance = start.distanceTo(target.position());
		double cost = tissue.movementCost() * cargo.resource().volume(TransportDefinitions.get(this.level));
		double travelled = Math.min(distance, Math.min(tissue.speed(), power.remaining / cost));
		power.spend(cost * travelled);
		if (travelled >= distance)
			return true;
		var position = new TransportLocation(this.level.dimension(), start.lerp(target.position(), travelled / distance));
		replace(shipment, copy(cargo, cargo.resource(), position, cargo.returning(), cargo.movement()), shipment.reservedVolume());
		return false;
	}

	private void deliver(PeristalticData.Shipment shipment, PeristalticMedium.State state)
	{
		var cargo = shipment.cargo();
		var target = cargo.returning() ? cargo.origin().endpoint() : cargo.recipient();
		var end = new VesselTopology.End(state.leg().vessel(), state.leg().forward() != cargo.returning());
		Optional<TransportResource> remainder = Optional.of(cargo.resource());
		if (target.orElse(null) instanceof BlockTransportEndpoint endpoint &&
				this.topology.terminal(endpoint).filter(end :: equals).isPresent())
			remainder = cargo.returning() ? endpoint.returnResource(this.level, cargo.resource(), EXECUTE) :
					endpoint.insert(this.level, cargo.resource(), EXECUTE);
		if (remainder.isEmpty())
			remove(shipment);
		else
		{
			var remaining = copy(cargo, remainder.get(), cargo.position(), true,
					cargo.returning() ? Optional.empty() : cargo.movement());
			replace(shipment, remaining, 0);
			if (cargo.returning() || !incompatibleRecipient(cargo))
				pause(shipment);
		}
	}

	void returnUnreacted(PeristalticData.Shipment shipment)
	{
		returnCargo(shipment);
		if (!incompatibleRecipient(shipment.cargo()))
			pause(shipment);
	}

	private static boolean incompatibleRecipient(TransportCargo cargo)
	{
		return cargo.recipient().filter(endpoint -> !endpoint.resourceTypes().contains(cargo.resource().type())).isPresent();
	}

	void beginReturn(PeristalticData.Shipment shipment)
	{
		returnCargo(shipment);
		pause(shipment);
	}

	private void returnCargo(PeristalticData.Shipment shipment)
	{
		var cargo = shipment.cargo();
		replace(shipment, copy(cargo, cargo.resource(), cargo.position(), true, cargo.movement()), 0);
	}

	private void strand(PeristalticData.Shipment shipment)
	{
		var cargo = shipment.cargo();
		replace(shipment, copy(cargo, cargo.resource(), cargo.position(), true, Optional.empty()), 0);
		pause(shipment);
	}

	private void pause(PeristalticData.Shipment shipment)
	{
		UUID orderId = shipment.order();
		if (shipment.automatic())
		{
			this.receptors.pause(orderId);
			return;
		}
		var order = this.data.orders.get(orderId);
		if (order != null && !order.paused())
		{
			this.data.orders.put(orderId, order.pause());
			this.orders.remove(orderId);
			this.data.setDirty();
		}
	}

	private @Nullable Power power(VesselTopology.Edge edge)
	{
		long tick = this.level.getGameTime();
		if (this.powerTick != tick)
		{
			this.power.clear();
			this.powerTick = tick;
		}
		var component = this.topology.component(edge);
		if (component == null)
			return null;
		return this.power.computeIfAbsent(component, key ->
		{
			double generated = 0;
			double perOrgan = VesselProfiles.peristalsis(this.level).transmitterPower();
			for (BlockPos pos : key.organs)
			{
				var chunk = this.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
				if (chunk != null && chunk.getBlockEntity(pos) instanceof BioFluidTransmitter organ && organ.suppliesPower(this.level))
					generated += perOrgan;
			}
			return new Power(generated, key.maintenance);
		});
	}

	public Optional<PowerStatus> powerAt(BlockTransportEndpoint endpoint)
	{
		var terminal = this.topology.terminal(endpoint).orElse(null);
		var edge = terminal == null ? null : this.topology.edge(terminal.vessel());
		var power = edge == null ? null : power(edge);
		return power == null ? Optional.empty() : Optional.of(new PowerStatus(power.generated, power.maintenance, power.remaining));
	}

	List<PeristalticMedium.LumenContact> contacts(TransportCargo cargo, TransportMedium.Step<PeristalticMedium.State> step, int limit)
	{
		if (cargo.returning() || limit <= 0 || !(cargo.movement().orElse(null) instanceof PeristalticMedium.State before))
			return List.of();
		var leg = before.leg();
		var edge = this.topology.edge(leg.vessel());
		if (edge == null || !leg.equals(step.state().leg()))
			return List.of();
		return this.reactions.probe(cargo, edge, before, step.state().distance() - before.distance(), limit);
	}

	Set<UUID> inLumen(UUID vessel)
	{
		return this.byVessel.getOrDefault(vessel, Set.of());
	}

	Optional<PeristalticData.Shipment> shipment(UUID id)
	{
		return Optional.ofNullable(this.data.shipments.get(id));
	}

	ReceptorPlanner.ReceiverSearch reactionReceiver(TransportCargo cargo, VesselTopology.Edge edge, Leg leg)
	{
		var component = this.topology.component(edge);
		if (component == null || this.receptors.blocked(component, cargo.resource()).contains(new VesselTopology.Directed(leg)))
			return ReceptorPlanner.ReceiverSearch.NONE;
		return this.receptors.claim(cargo, edge, leg, Set.of(new VesselTopology.Directed(leg.vessel(), true),
				new VesselTopology.Directed(leg.vessel(), false)));
	}

	Optional<List<Leg>> reactionRoute(VesselTopology.Edge edge, Leg leg, BlockTransportEndpoint destination, TransportResource resource)
	{
		var component = this.topology.component(edge);
		var terminal = this.topology.terminal(destination).orElse(null);
		if (component == null || terminal == null)
			return Optional.empty();
		var blocked = new HashSet<>(this.receptors.blocked(component, resource));
		if (blocked.contains(new VesselTopology.Directed(leg)))
			return Optional.empty();
		blocked.add(new VesselTopology.Directed(leg.vessel(), true));
		blocked.add(new VesselTopology.Directed(leg.vessel(), false));
		return this.topology.route(edge.at(leg.forward()), terminal, Set.copyOf(blocked));
	}

	boolean commitReaction(Map<UUID, Optional<PeristalticData.Shipment>> changes, List<PeristalticData.Shipment> products)
	{
		if (changes.isEmpty() && products.isEmpty())
			return this.data.writable();
		int size = this.data.shipments.size() + products.size();
		var reservations = new HashMap<UUID, Double>();
		for (var entry : changes.entrySet())
		{
			var before = this.data.shipments.get(entry.getKey());
			if (before == null)
				return false;
			reactionVolume(reservations, before, -1);
			if (entry.getValue().isPresent())
				reactionVolume(reservations, entry.getValue().get(), 1);
			else
				size--;
		}
		if (!this.data.writable() || size > PeristalticData.MAX_SHIPMENTS)
			return false;
		for (var product : products)
		{
			if (this.data.shipments.containsKey(product.cargo().id()))
				return false;
			reactionVolume(reservations, product, 1);
		}
		for (var entry : reservations.entrySet())
		{
			if (entry.getValue() <= EPSILON)
				continue;
			var edge = this.topology.edge(entry.getKey());
			if (edge == null || this.reserved.getOrDefault(entry.getKey(), 0d) + entry.getValue() >
					edge.vessel().path().length() * edge.vessel().tissue().volumePerBlock() + EPSILON)
				return false;
		}
		for (var entry : changes.entrySet())
		{
			var before = this.data.shipments.get(entry.getKey());
			if (entry.getValue().isEmpty())
				remove(before);
			else
			{
				var after = entry.getValue().get();
				replace(before, after.cargo(), after.reservedVolume());
				this.data.shipments.put(entry.getKey(), after);
			}
		}
		for (var product : products)
		{
			this.data.shipments.put(product.cargo().id(), product);
			index(product);
		}
		this.data.setDirty();
		return true;
	}

	private static void reactionVolume(Map<UUID, Double> changes, PeristalticData.Shipment shipment, int sign)
	{
		if (shipment.reservedVolume() > 0 && shipment.cargo().movement().orElse(null) instanceof PeristalticMedium.State state)
			for (UUID vessel : state.legs().stream().map(Leg :: vessel).distinct().toList())
				changes.merge(vessel, sign * shipment.reservedVolume(), Double :: sum);
	}

	boolean releaseReaction(PeristalticData.Shipment held)
	{
		var cargo = held.cargo();
		int released = cargo.resource().release(this.level, cargo.position());
		var remainder = cargo.resource().reducedBy(released);
		if (remainder.isEmpty())
			remove(held);
		else if (released > 0)
			replace(held, copy(cargo, remainder.get(), cargo.position(), true, Optional.empty()), 0);
		return released == cargo.resource().amount();
	}

	private static TransportCargo copy(TransportCargo cargo, TransportResource resource, TransportLocation position,
									   boolean returning, Optional<TransportMedium.State> state)
	{
		return new TransportCargo(cargo.id(), resource, cargo.origin(), cargo.recipient(), position, cargo.priority(),
				returning, cargo.history(), state);
	}

	private void index(PeristalticData.Shipment shipment)
	{
		var cargo = shipment.cargo();
		this.byOrder.merge(shipment.order(), 1, Integer :: sum);
		if (cargo.movement().orElse(null) instanceof PeristalticMedium.State state)
		{
			inboundRecipient(cargo).ifPresent(endpoint -> this.inbound.computeIfAbsent(endpoint, unused -> new LinkedHashSet<>()).add(cargo.id()));
			this.byVessel.computeIfAbsent(state.leg().vessel(), unused -> new LinkedHashSet<>()).add(cargo.id());
			indexRoute(state, cargo.id(), true);
			reserve(state, shipment.reservedVolume());
			(cargo.returning() ? this.returning : this.moving).addLast(cargo.id());
		}
	}

	private void indexRoute(PeristalticMedium.State state, UUID id, boolean add)
	{
		for (var leg : state.legs())
			if (add)
				this.routesByVessel.computeIfAbsent(leg.vessel(), unused -> new HashSet<>()).add(id);
			else
				this.routesByVessel.computeIfPresent(leg.vessel(), (key, ids) ->
				{
					ids.remove(id);
					return ids.isEmpty() ? null : ids;
				});
	}

	private void reserve(PeristalticMedium.State state, double change)
	{
		if (change != 0)
			for (UUID vessel : state.legs().stream().map(Leg :: vessel).distinct().toList())
				this.reserved.compute(vessel, (id, before) ->
				{
					double amount = (before == null ? 0 : before) + change;
					return amount <= EPSILON ? null : amount;
				});
	}

	private void removeIndex(PeristalticMedium.State state, UUID id)
	{
		var ids = this.byVessel.get(state.leg().vessel());
		ids.remove(id);
		if (ids.isEmpty())
			this.byVessel.remove(state.leg().vessel());
	}

	private void replace(PeristalticData.Shipment old, TransportCargo cargo, double volume)
	{
		var previousState = old.cargo().movement().orElse(null);
		var nextState = cargo.movement().orElse(null);
		if (!(previousState instanceof PeristalticMedium.State before && nextState instanceof PeristalticMedium.State after &&
				before.legs().equals(after.legs())))
		{
			if (previousState instanceof PeristalticMedium.State state)
				indexRoute(state, cargo.id(), false);
			if (nextState instanceof PeristalticMedium.State state)
				indexRoute(state, cargo.id(), true);
		}
		if (previousState instanceof PeristalticMedium.State state)
		{
			if (!(nextState instanceof PeristalticMedium.State next) || !state.leg().vessel().equals(next.leg().vessel()))
				removeIndex(state, cargo.id());
			if (nextState instanceof PeristalticMedium.State next && !state.legs().equals(next.legs()))
			{
				reserve(state, -old.reservedVolume());
				reserve(next, volume);
			}
			else
				reserve(state, volume - old.reservedVolume());
		}
		else if (nextState instanceof PeristalticMedium.State state)
			reserve(state, volume);
		if (nextState instanceof PeristalticMedium.State state)
			this.byVessel.computeIfAbsent(state.leg().vessel(), unused -> new LinkedHashSet<>()).add(cargo.id());
		var before = inboundRecipient(old.cargo());
		var after = inboundRecipient(cargo);
		if (!before.equals(after))
		{
			removeInbound(old.cargo());
			after.ifPresent(endpoint -> this.inbound.computeIfAbsent(endpoint, unused -> new LinkedHashSet<>()).add(cargo.id()));
		}
		this.data.shipments.put(cargo.id(), old.withCargo(cargo, volume));
		this.data.setDirty();
	}

	private void remove(PeristalticData.Shipment shipment)
	{
		var cargo = shipment.cargo();
		removeInbound(cargo);
		if (cargo.movement().orElse(null) instanceof PeristalticMedium.State state)
		{
			removeIndex(state, cargo.id());
			indexRoute(state, cargo.id(), false);
			reserve(state, -shipment.reservedVolume());
		}
		this.data.shipments.remove(cargo.id());
		this.byOrder.computeIfPresent(shipment.order(), (id, count) -> count == 1 ? null : count - 1);
		this.data.setDirty();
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
			var resource = this.data.shipments.get(id).cargo().resource();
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
		int pending = inbound(endpoint, new ResourcePredicates.Sample(resource), Integer.MAX_VALUE - requested);
		int available = endpoint.capacity(this.level, resource, pending + requested) - pending;
		return Math.clamp(available, 0, requested);
	}

	public ReceptorNetwork receptorNetwork(UUID receptor, UUID vessel)
	{
		var edge = this.topologyReady ? this.topology.edge(vessel) : null;
		var component = edge == null ? null : this.topology.component(edge);
		boolean paused = this.data.pausedReceptors.contains(receptor);
		if (component == null)
			return new ReceptorNetwork(Optional.empty(), false, paused, List.of());
		List<BlockTransportEndpoint> endpoints = new ArrayList<>();
		for (var end : component.terminals)
		{
			if (endpoints.size() >= 64)
				break;
			this.receptors.endpoint(end, TransportRegistries.BLOCK_ITEM.get()).filter(endpoint -> endpoint.available(this.level)).ifPresent(endpoints :: add);
			this.receptors.endpoint(end, TransportRegistries.BLOCK_FLUID.get()).filter(endpoint -> endpoint.available(this.level)).ifPresent(endpoints :: add);
		}
		var power = power(edge);
		return new ReceptorNetwork(Optional.ofNullable(component.representative), power != null && power.generated > power.maintenance,
				paused, endpoints.stream().limit(64).toList());
	}

	public boolean inReceptorNetwork(UUID vessel, BlockTransportEndpoint endpoint)
	{
		var edge = this.topologyReady ? this.topology.edge(vessel) : null;
		var component = edge == null ? null : this.topology.component(edge);
		return component != null && this.receptors.belongs(endpoint, component);
	}

	public record ReceptorNetwork(Optional<UUID> id, boolean powered, boolean paused, List<BlockTransportEndpoint> endpoints)
	{
	}

	record Admission(PeristalticMedium.State state, TransportLocation position, double volume)
	{
	}

	public record OrderStatus(UUID id, BlockTransportEndpoint source, BlockTransportEndpoint destination,
							  boolean paused, int shipments)
	{
	}

	public record PowerStatus(double generated, double maintenance, double remaining)
	{
	}

	private static final class Power
	{
		private final double generated;
		private final double maintenance;
		private double remaining;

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
