/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEngine;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan.ExternalStep;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.Presentation;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.State;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Turn;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.*;

final class PeristalticReactions implements InteractionEngine.ExposureHost
{
	private static final int COLLISION_BUDGET = 64;
	private static final int PRODUCT_LIFETIME = 4800;
	private final ServerLevel level;
	private final VesselTopology topology;
	private final PeristalticNetwork network;
	private final ReceptorPlanner receptors;
	private final PeristalticContacts contacts;
	private final WorldObjectManager objects;
	private final Map<InteractionEngine.Pair, PeristalticContacts.Collision> waiting = new LinkedHashMap<>();
	private final Set<UUID> held = new HashSet<>();
	private final InteractionEngine engine = new InteractionEngine();

	PeristalticReactions(ServerLevel level, VesselTopology topology, PeristalticNetwork network, ReceptorPlanner receptors)
	{
		this.level = level;
		this.topology = topology;
		this.network = network;
		this.receptors = receptors;
		this.contacts = new PeristalticContacts(level, network);
		this.objects = WorldObjectManager.get(level);
	}

	void observe(TransportCargo cargo, VesselTopology.Edge edge, State state, double travelled)
	{
		this.contacts.observe(cargo, edge, state, travelled);
	}

	List<PeristalticMedium.LumenContact> probe(TransportCargo cargo, VesselTopology.Edge edge, State before, double travelled, int limit)
	{
		return this.contacts.probe(cargo, edge, before, travelled, limit);
	}

	boolean deferred(UUID id)
	{
		return this.held.contains(id) || this.contacts.deferred(id) || this.engine.deferred(id);
	}

	@Override
	public boolean complete(UUID id)
	{
		return !this.contacts.deferred(id);
	}

	void tick()
	{
		InteractionCatalog catalog = InteractionCatalog.get(this.level);
		PeristalticContacts.Batch batch = this.contacts.collect(catalog, this.engine.capacity(),
				Math.min(COLLISION_BUDGET, PeristalticData.MAX_SHIPMENTS - this.waiting.size()), this.topology);
		this.waiting.putAll(batch.collisions());
		Set<InteractionEngine.Pair> matched = this.engine.process(catalog, this.level, batch.samples(), this);
		this.held.clear();
		int resolved = 0;
		Iterator<Map.Entry<InteractionEngine.Pair, PeristalticContacts.Collision>> iterator = this.waiting.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<InteractionEngine.Pair, PeristalticContacts.Collision> entry = iterator.next();
			InteractionEngine.Pair pair = entry.getKey();
			PeristalticContacts.Collision collision = entry.getValue();
			if (matched.contains(pair) || !collision.contact().location().isAvailable(this.level) ||
					!valid(collision.first()) || !valid(collision.second()))
				iterator.remove();
			else if (resolved < COLLISION_BUDGET && !this.engine.deferred(pair.first()) && !this.engine.deferred(pair.second()))
			{
				iterator.remove();
				resolved++;
				conflict(collision);
			}
			else
			{
				this.held.add(pair.first());
				this.held.add(pair.second());
			}
		}
	}

	private void conflict(PeristalticContacts.Collision collision)
	{
		InteractionParticipant.Cargo first = collision.first();
		InteractionParticipant.Cargo second = collision.second();
		if (precedes(second.cargo(), first.cargo()))
		{
			first = collision.second();
			second = collision.first();
		}
		InteractionExecutionPlan merge = InteractionEngine.mergePlan(this.level, collision.contact(), first, second);
		if (!merge.changes().isEmpty() && commit(merge))
			return;
		this.network.shipment(second.cargo().id()).ifPresent(this.network :: beginReturn);
	}

	private boolean precedes(TransportCargo first, TransportCargo second)
	{
		if (first.priority() != second.priority())
			return first.priority() > second.priority();
		boolean firstProduct = this.network.shipment(first.id()).filter(PeristalticData.Shipment :: reactionProduct).isPresent();
		boolean secondProduct = this.network.shipment(second.id()).filter(PeristalticData.Shipment :: reactionProduct).isPresent();
		if (firstProduct != secondProduct)
			return firstProduct;
		return first.id().compareTo(second.id()) < 0;
	}

	@Override
	public Optional<TransportCargo> current(UUID id)
	{
		return this.network.cargo(id).filter(cargo -> !cargo.returning() && cargo.movement().isPresent());
	}

	@Override
	public void recordExposure(UUID id, TransportCargo.Exposure exposure)
	{
		this.network.recordExposure(id, exposure);
	}

	@Override
	public VesselWall wall(UUID space)
	{
		VesselTopology.Edge edge = this.topology.edge(space);
		return edge == null ? VesselWall.CLOSED : edge.vessel().wall();
	}

	@Override
	public boolean valid(InteractionParticipant participant)
	{
		if (participant instanceof InteractionParticipant.Cargo cargo)
			return this.network.cargo(cargo.cargo().id()).filter(current -> !current.returning() &&
					current.movement().equals(cargo.cargo().movement()) && current.recipient().equals(cargo.cargo().recipient()) &&
					current.position().equals(cargo.cargo().position()) && current.movement().orElse(null) instanceof State state &&
					this.topology.isLoaded(state.leg().vessel()) && this.topology.exists(state.leg()) &&
					equivalent(current.resource(), cargo.cargo().resource())).isPresent();
		return participant.present(this.level);
	}

	private static boolean equivalent(TransportResource first, TransportResource second)
	{
		return first.type() == second.type() && first.amount() == second.amount() && first.sameVariant(second);
	}

	@Override
	public boolean commit(InteractionExecutionPlan plan)
	{
		if (plan.level() != this.level || !this.level.getServer().isSameThread() || !plan.contact().location().isAvailable(this.level) ||
				!plan.roles().values().stream().allMatch(this :: valid))
			return false;
		VesselTopology.Edge edge = this.topology.edge(plan.contact().space());
		if (edge == null || !this.topology.isLoaded(edge.vessel().id()) ||
				!this.topology.exists(new Leg(edge.vessel().id(), edge.vessel().topologyVersion(), true)))
			return false;
		LinkedHashMap<UUID, Optional<PeristalticData.Shipment>> changes = new LinkedHashMap<UUID, Optional<PeristalticData.Shipment>>();
		for (InteractionExecutionPlan.Change change : plan.changes().values())
		{
			if (!(change.participant() instanceof InteractionParticipant.Cargo before) || !valid(before))
				return false;
			PeristalticData.Shipment shipment = this.network.shipment(before.cargo().id()).orElseThrow();
			if (change.remaining().isEmpty())
				changes.put(shipment.cargo().id(), Optional.empty());
			else
			{
				Optional<PeristalticData.Shipment> drafted = revise(shipment, change.remaining().get(), change.route(), plan);
				if (drafted.isEmpty())
					return false;
				changes.put(shipment.cargo().id(), drafted);
			}
		}

		List<PeristalticData.Shipment> products = new ArrayList<>();
		HashMap<BlockTransportEndpoint, Integer> recipients = new HashMap<BlockTransportEndpoint, Integer>();
		for (InteractionExecutionPlan.Product request : plan.products())
		{
			Optional<PeristalticData.Shipment> product = product(plan, request, edge, recipients);
			if (product.isEmpty())
				return false;
			products.add(product.get());
		}

		List<ExternalStep> external = new ArrayList<>();
		for (InteractionExecutionPlan.Impact impact : plan.impacts())
		{
			if (!(impact.participant() instanceof InteractionParticipant.ObjectView object) ||
					!object.damageable() || !Float.isFinite(impact.damage()))
				return false;
			external.add(new ExternalStep(() -> valid(object), () -> impact.rupture() ?
					this.objects.remove(object.id(), object.revision()) :
					this.objects.damage(object.id(), object.revision(), this.level.damageSources().generic(), impact.damage())));
		}
		external.addAll(plan.externalSteps());
		if (!external.stream().allMatch(step -> step.validate().test(this.level)) ||
				!this.network.commitReaction(edge, plan, changes, products))
			return false;
		finish(plan, products, external);
		return true;
	}

	private void finish(InteractionExecutionPlan plan, List<PeristalticData.Shipment> products, List<ExternalStep> external)
	{
		// Release requests are committed as saved held cargo before the external operation.
		for (int index = 0; index < products.size(); index++)
			if (plan.products().get(index).release())
				try
				{
					if (!this.network.releaseReaction(products.get(index)))
						Database.LOGGER.debug("Transport reaction left a retained release remainder at {}", plan.contact().location());
				}
				catch (RuntimeException error)
				{
					Database.LOGGER.error("Transport reaction release failed at {}", plan.contact().location(), error);
				}
		for (ExternalStep step : external)
		{
			try
			{
				if (step.apply().test(this.level))
					continue;
				Database.LOGGER.warn("A transport reaction external effect was rejected after commit at {}", plan.contact().location());
			}
			catch (RuntimeException error)
			{
				Database.LOGGER.error("A transport reaction external effect failed after commit at {}", plan.contact().location(), error);
			}
			return;
		}
		for (Presentation presentation : plan.presentations())
			presentation.send(this.level, plan.contact().location().position());
	}

	private Optional<PeristalticData.Shipment> revise(PeristalticData.Shipment shipment, TransportResource resource,
													 Optional<InteractionExecutionPlan.Route> redirect, InteractionExecutionPlan plan)
	{
		TransportCargo cargo = shipment.cargo();
		if (!(cargo.movement().orElse(null) instanceof State state))
			return Optional.empty();
		Optional<TransportEndpoint> recipient = cargo.recipient();
		if (redirect.isPresent())
		{
			VesselTopology.Edge edge = this.topology.edge(state.leg().vessel());
			if (edge == null)
				return Optional.empty();
			InteractionExecutionPlan.Route route = redirect.get();
			recipient = route.recipient().or(cargo :: recipient);
			boolean forward = route.direction().map(direction -> direction.dot(plan.contact().axis()) >= 0).orElse(state.leg().forward());
			Optional<PeristalticMedium.State> redirected = redirect(state, edge, forward, recipient, resource);
			if (redirected.isEmpty() && route.direction().isEmpty())
				redirected = redirect(state, edge, !forward, recipient, resource);
			if (redirected.isEmpty())
				return Optional.empty();
			state = redirected.get();
		}
		return Optional.of(shipment.withCargo(cargo.revise(resource, recipient, cargo.position(), false, Optional.of(state))));
	}

	private Optional<State> redirect(State state, VesselTopology.Edge edge, boolean forward, Optional<TransportEndpoint> recipient,
									 TransportResource resource)
	{
		PeristalticMedium.Leg current = state.leg();
		PeristalticMedium.Leg leg = new Leg(current.vessel(), current.topologyVersion(), forward);
		ArrayList<PeristalticMedium.Leg> prefix = new ArrayList<>(state.legs().subList(0, state.cursor() + 1));
		ArrayList<PeristalticMedium.Turn> turns = new ArrayList<>(state.turns().stream().filter(turn -> turn.leg() < state.cursor()).toList());
		double distance = state.distance();
		if (forward != current.forward())
		{
			turns.add(new Turn(state.cursor(), distance));
			prefix.add(leg);
			distance = edge.vessel().path().length() - distance;
		}
		int cursor = prefix.size() - 1;
		Optional<List<PeristalticMedium.Leg>> suffix = suffix(edge, leg, recipient, resource);
		if (suffix.isEmpty() || prefix.size() + suffix.get().size() > VesselTopology.MAX_ROUTE_EDGES)
			return Optional.empty();
		prefix.addAll(suffix.get());
		return Optional.of(new State(prefix, cursor, distance, state.entryDistance(), turns));
	}

	private Optional<List<Leg>> suffix(VesselTopology.Edge edge, Leg leg, Optional<TransportEndpoint> recipient, TransportResource resource)
	{
		if (recipient.isEmpty())
			return Optional.of(List.of());
		if (!(recipient.get() instanceof BlockTransportEndpoint endpoint) || !endpoint.resourceTypes().contains(resource.type()))
			return Optional.empty();
		return this.network.reactionRoute(edge, leg, endpoint, resource);
	}

	private Optional<PeristalticData.Shipment> product(InteractionExecutionPlan plan, InteractionExecutionPlan.Product product,
													 VesselTopology.Edge edge, Map<BlockTransportEndpoint, Integer> assigned)
	{
		TransportLocation at = plan.contact().location();
		TransportCargo.Origin origin = plan.productOrigin(product);
		int priority = plan.roles().values().stream().filter(InteractionParticipant.Cargo.class :: isInstance).
				map(InteractionParticipant.Cargo.class :: cast).mapToInt(actor -> actor.cargo().priority()).max().orElse(0);
		TransportResource resource = product.resource();
		TransportCargo cargo = TransportCargo.create(resource, origin, product.route().recipient(), priority);
		if (product.release())
		{
			if (!resource.canReleaseAt(this.level, at))
				return Optional.empty();
			TransportCargo held = new TransportCargo(cargo.id(), resource, origin, Optional.empty(), at, priority, true, List.of(), Optional.empty());
			return Optional.of(new PeristalticData.Shipment(Optional.empty(), held, 0));
		}

		VesselObject vessel = edge.vessel();
		double distance = vessel.path().distanceAt(at.position());
		Optional<Vec3> direction = product.route().direction();
		Optional<TransportEndpoint> recipient = product.route().recipient();
		Optional<List<Leg>> continuation = Optional.empty();
		boolean awaitingReceiver = false;
		boolean forward = direction.map(explicit -> explicit.dot(plan.contact().axis()) >= 0).orElse(true);
		if (recipient.isPresent())
		{
			continuation = suffix(edge, new Leg(vessel.id(), vessel.topologyVersion(), forward), recipient, resource);
			if (continuation.isEmpty() && direction.isEmpty())
			{
				forward = !forward;
				continuation = suffix(edge, new Leg(vessel.id(), vessel.topologyVersion(), forward), recipient, resource);
			}
			if (continuation.isEmpty() || !(recipient.get() instanceof BlockTransportEndpoint endpoint) ||
					!reserveRecipient(endpoint, resource, assigned))
				return Optional.empty();
		}
		else if (direction.isEmpty())
		{
			// A collection draft is recreated until its world resource can be claimed.
			UUID requester = product.kind() == InteractionExecutionPlan.ProductKind.COLLECTION &&
					product.origin().orElse(null) instanceof InteractionParticipant.Cargo owner ? owner.cargo().id() : cargo.id();
			PeristalticReactions.ProductDestination destination = productDestination(requester, cargo, edge, assigned);
			awaitingReceiver = destination.pending();
			if (destination.target().isPresent())
			{
				ReceptorPlanner.TargetChoice receiver = destination.target().get();
				forward = destination.forward();
				recipient = Optional.of(receiver.endpoint());
				continuation = Optional.of(receiver.legs());
				assigned.merge(receiver.endpoint(), resource.amount(), Math :: addExact);
			}
			else if (product.kind() == InteractionExecutionPlan.ProductKind.COLLECTION)
			{
				// Keep the source in the world until a complete delivery can be reserved.
				if (awaitingReceiver || !(product.origin().orElse(null) instanceof InteractionParticipant.Cargo actor))
					return Optional.empty();
				TransportCargo collector = this.network.cargo(actor.cargo().id()).orElse(null);
				if (collector == null || collector.returning() ||
						!(collector.movement().orElse(null) instanceof State movement) ||
						!movement.leg().vessel().equals(vessel.id()) ||
						!(collector.recipient().orElse(null) instanceof BlockTransportEndpoint endpoint))
					return Optional.empty();
				recipient = collector.recipient();
				forward = movement.leg().forward();
				continuation = suffix(edge, movement.leg(), recipient, resource);
				if (continuation.isEmpty() || !reserveRecipient(endpoint, resource, assigned))
					return Optional.empty();
			}
			else
				forward = plan.routing().direction(plan.contact(), plan.roles().values(), this.level.random).dot(plan.contact().axis()) >= 0;
		}

		ArrayList<PeristalticMedium.Leg> route = new ArrayList<Leg>();
		route.add(new Leg(vessel.id(), vessel.topologyVersion(), forward));
		continuation.ifPresent(route :: addAll);
		if (route.size() > VesselTopology.MAX_ROUTE_EDGES)
			return Optional.empty();
		double start = forward ? distance : vessel.path().length() - distance;
		PeristalticMedium.State state = new State(route, 0, start, start);
		TransportCargo moved = new TransportCargo(cargo.id(), resource, origin, recipient, at, priority, false, List.of(), Optional.of(state));
		return Optional.of(new PeristalticData.Shipment(Optional.empty(), moved,
				this.level.getGameTime() + PRODUCT_LIFETIME, true, awaitingReceiver, PeristalticData.Heat.COLD));
	}

	private boolean reserveRecipient(BlockTransportEndpoint endpoint, TransportResource resource, Map<BlockTransportEndpoint, Integer> assigned)
	{
		int before = assigned.getOrDefault(endpoint, 0);
		if (resource.amount() > Integer.MAX_VALUE - before)
			return false;
		int requested = before + resource.amount();
		if (this.network.capacity(endpoint, resource, requested) < requested)
			return false;
		assigned.put(endpoint, requested);
		return true;
	}

	ProductDestination productDestination(UUID requester, TransportCargo cargo, VesselTopology.Edge edge, Map<BlockTransportEndpoint, Integer> assigned)
	{
		ReceptorPlanner.ReceiverSearch forward = receiver(requester, cargo, edge, true, assigned);
		ReceptorPlanner.ReceiverSearch backward = receiver(requester, cargo, edge, false, assigned);
		boolean chooseBack = forward.target().isEmpty() ||
				backward.target().isPresent() && compare(backward.target().get(), forward.target().get()) < 0;
		Optional<ReceptorPlanner.TargetChoice> choice = chooseBack ? backward.target() : forward.target();
		boolean pending = choice.isEmpty() && (forward.pending() || backward.pending());
		if (!pending)
			this.receptors.finishProducts(requester);
		return new ProductDestination(choice, !chooseBack, pending);
	}

	private ReceptorPlanner.ReceiverSearch receiver(UUID requester, TransportCargo cargo, VesselTopology.Edge edge, boolean forward,
													Map<BlockTransportEndpoint, Integer> assigned)
	{
		PeristalticMedium.Leg leg = new Leg(edge.vessel().id(), edge.vessel().topologyVersion(), forward);
		ReceptorPlanner.ReceiverSearch search = this.receptors.product(requester, cargo, edge, leg);
		if (search.target().filter(choice -> assigned.containsKey(choice.endpoint())).isPresent())
			return new ReceptorPlanner.ReceiverSearch(Optional.empty(), true);
		return search;
	}

	record ProductDestination(Optional<ReceptorPlanner.TargetChoice> target, boolean forward, boolean pending)
	{
	}

	private static int compare(ReceptorPlanner.TargetChoice first, ReceptorPlanner.TargetChoice second)
	{
		int priority = Integer.compare(second.receptor().configuration().settings().priority(), first.receptor().configuration().settings().priority());
		return priority != 0 ? priority : Double.compare(first.cost(), second.cost());
	}
}
