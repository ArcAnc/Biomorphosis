/**
 * @author ArcAnc
 * Created at: 29.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDomain;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticData.Shipment;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.State;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

/** Vessel membership survives suspension. Only the two active queues spend the movement budget. */
final class ShipmentQueues implements VesselTopology.Listener
{
	private static final int SHIPMENT_BUDGET = 256;
	private static final int FAIR_INTERVAL = 4;
	private final Map<UUID, Shipment> shipments;
	private final Map<UUID, Set<UUID>> byVessel = new HashMap<>();
	private final Set<UUID> suspended = new HashSet<>();
	private final Map<UUID, Long> components = new HashMap<>();
	private final Lane moving = new Lane();
	private final Lane returning = new Lane();

	ShipmentQueues(Map<UUID, Shipment> shipments)
	{
		this.shipments = shipments;
	}

	Set<UUID> inLumen(UUID vessel)
	{
		return this.byVessel.getOrDefault(vessel, Set.of());
	}

	boolean suspended(UUID vessel)
	{
		return this.suspended.contains(vessel);
	}

	@Override
	public void assigned(UUID vessel, long component)
	{
		if (this.components.getOrDefault(vessel, 0L) == component)
			return;
		if (component == 0)
			this.components.remove(vessel);
		else
			this.components.put(vessel, component);
		if (suspended(vessel))
			return;
		for (UUID id : inLumen(vessel))
		{
			unschedule(id);
			schedule(this.shipments.get(id).cargo(), vessel);
		}
	}

	@Override
	public void availability(UUID vessel, boolean ready)
	{
		boolean changed = ready ? this.suspended.remove(vessel) : this.suspended.add(vessel);
		if (!changed)
			return;
		for (UUID id : inLumen(vessel))
			if (ready)
				schedule(this.shipments.get(id).cargo(), vessel);
			else
				unschedule(id);
	}

	void add(TransportCargo cargo, State state)
	{
		UUID vessel = state.leg().vessel();
		this.byVessel.computeIfAbsent(vessel, unused -> new LinkedHashSet<>()).add(cargo.id());
		if (!suspended(vessel))
			schedule(cargo, vessel);
	}

	void replace(TransportCargo before, TransportCargo after)
	{
		TransportMedium.State previous = before.movement().orElse(null);
		TransportMedium.State next = after.movement().orElse(null);
		if (previous instanceof State old && next instanceof State current && old.leg().vessel().equals(current.leg().vessel()))
		{
			if (!suspended(current.leg().vessel()) && (before.returning() != after.returning() ||
					before.priority() != after.priority() || !before.origin().domain().equals(after.origin().domain())))
			{
				unschedule(before.id());
				schedule(after, current.leg().vessel());
			}
			return;
		}
		if (previous instanceof State state)
			remove(before.id(), state);
		if (next instanceof State state)
			add(after, state);
	}

	void remove(UUID id, State state)
	{
		unschedule(id);
		UUID vessel = state.leg().vessel();
		Set<UUID> ids = this.byVessel.get(vessel);
		ids.remove(id);
		if (ids.isEmpty())
			this.byVessel.remove(vessel);
	}

	private void unschedule(UUID id)
	{
		this.moving.remove(id);
		this.returning.remove(id);
	}

	private void schedule(TransportCargo cargo, UUID vessel)
	{
		(cargo.returning() ? this.returning : this.moving).add(this.components.getOrDefault(vessel, 0L), cargo);
	}

	void tick(Consumer<Shipment> move)
	{
		int reserved = Math.min(this.moving.size(), SHIPMENT_BUDGET / 4);
		int returns = Math.min(this.returning.size(), SHIPMENT_BUDGET - reserved);
		int ordinary = Math.min(this.moving.size(), SHIPMENT_BUDGET - returns);
		if (returns + ordinary == 0)
			return;
		List<Shipment> batch = new ArrayList<>(returns + ordinary);
		this.returning.select(returns, batch);
		this.moving.select(ordinary, batch);
		for (Shipment selected : batch)
		{
			UUID id = selected.cargo().id();
			Shipment current = this.shipments.get(id);
			if (current == null || !(current.cargo().movement().orElse(null) instanceof State state) || suspended(state.leg().vessel()))
				continue;
			move.accept(current);
		}
	}

	/** Rotate components first so another owner cannot multiply a physical network's share. */
	private final class Lane
	{
		private final LinkedHashMap<Long, Network> networks = new LinkedHashMap<>();
		private final Map<UUID, Ticket> membership = new HashMap<>();
		private long round;

		private int size()
		{
			return this.membership.size();
		}

		private void add(long component, TransportCargo cargo)
		{
			Network network = this.networks.computeIfAbsent(component, Network :: new);
			Bucket bucket = network.domains.computeIfAbsent(cargo.origin().domain(), domain -> new Bucket(network, domain));
			this.membership.put(cargo.id(), new Ticket(bucket, this.round));
			bucket.add(cargo);
		}

		private void remove(UUID id)
		{
			Ticket ticket = this.membership.remove(id);
			if (ticket == null)
				return;
			Bucket bucket = ticket.bucket;
			bucket.remove(shipments.get(id).cargo());
			if (bucket.oldest.isEmpty())
				deactivate(bucket);
		}

		private void deactivate(Bucket bucket)
		{
			Network network = bucket.network;
			network.domains.remove(bucket.domain);
			if (network.domains.isEmpty())
				this.networks.remove(network.id);
		}

		private void select(int count, List<Shipment> batch)
		{
			this.round++;
			int start = batch.size();
			for (int index = 0; index < count; index++)
			{
				Network network = this.networks.sequencedValues().getFirst();
				Bucket bucket = network.domains.sequencedValues().getFirst();
				Shipment shipment = bucket.take(shipments);
				network.consider(this.round, batch.size(), this.membership.get(shipment.cargo().id()).lastFirst);
				batch.add(shipment);
				if (bucket.exhausted())
					deactivate(bucket);
				else
					network.domains.putLast(bucket.domain, bucket);
				if (!network.domains.isEmpty())
					this.networks.putLast(network.id, network);
			}

			// Restore only after selection. Spare slots may go to any group, never to the same cargo twice.
			for (int index = start; index < batch.size(); index++)
			{
				TransportCargo cargo = batch.get(index).cargo();
				Ticket ticket = this.membership.get(cargo.id());
				Bucket bucket = ticket.bucket;
				Network network = bucket.network;
				if (bucket.exhausted())
				{
					network.domains.put(bucket.domain, bucket);
					this.networks.put(network.id, network);
				}
				bucket.restore(cargo);
				if (index == network.preferred)
				{
					// Both entries are already restored, so first access does not reorder the waiting lists.
					if (network.first != index)
						Collections.swap(batch, network.first, index);
					ticket.lastFirst = this.round;
				}
			}
		}
	}

	private static final class Ticket
	{
		private final Bucket bucket;
		private long lastFirst;

		private Ticket(Bucket bucket, long round)
		{
			this.bucket = bucket;
			this.lastFirst = round;
		}
	}

	private static final class Network
	{
		private final Long id;
		private final LinkedHashMap<TransportDomain, Bucket> domains = new LinkedHashMap<>();

		private long round;
		private long earliest;
		private int first;
		private int preferred;
		private int turn;

		private Network(Long id)
		{
			this.id = id;
		}

		// Power may run out after one move. Rotate first access without changing any domain's quota.
		private void consider(long round, int index, long lastFirst)
		{
			if (this.round != round)
			{
				this.round = round;
				this.turn = (this.turn + 1) % FAIR_INTERVAL;
				this.first = index;
				this.preferred = index;
				this.earliest = lastFirst;
			}
			else if (this.turn == 0 && lastFirst < this.earliest)
			{
				this.preferred = index;
				this.earliest = lastFirst;
			}
		}
	}

	private static final class Bucket
	{
		private final Network network;
		private final TransportDomain domain;
		private final LinkedHashSet<UUID> oldest = new LinkedHashSet<>();
		private final TreeMap<Integer, LinkedHashSet<UUID>> priorities = new TreeMap<>();
		private @Nullable LinkedHashSet<UUID> uniform;
		private int selected;
		private int turn;

		private Bucket(Network network, TransportDomain domain)
		{
			this.network = network;
			this.domain = domain;
		}

		private void add(TransportCargo cargo)
		{
			this.oldest.add(cargo.id());
			addPriority(cargo);
		}

		private void addPriority(TransportCargo cargo)
		{
			this.priorities.computeIfAbsent(cargo.priority(), unused -> new LinkedHashSet<>()).add(cargo.id());
		}

		private void remove(TransportCargo cargo)
		{
			this.oldest.remove(cargo.id());
			removePriority(cargo);
		}

		private void removePriority(TransportCargo cargo)
		{
			LinkedHashSet<UUID> ids = this.priorities.get(cargo.priority());
			ids.remove(cargo.id());
			if (ids.isEmpty())
				this.priorities.remove(cargo.priority());
		}

		private boolean exhausted()
		{
			return this.selected == this.oldest.size();
		}

		private Shipment take(Map<UUID, Shipment> shipments)
		{
			if (this.selected == 0 && this.priorities.size() == 1)
				this.uniform = this.priorities.firstEntry().getValue();
			this.selected++;
			this.turn = (this.turn + 1) % FAIR_INTERVAL;
			UUID id = this.turn == 0 || this.uniform != null ? this.oldest.getFirst() : this.priorities.lastEntry().getValue().getFirst();
			Shipment shipment = shipments.get(id);
			this.oldest.addLast(id);
			// Equal priorities need only a rotation. Mixed queues temporarily exclude selected IDs.
			if (this.uniform != null)
				this.uniform.addLast(id);
			else
				removePriority(shipment.cargo());
			return shipment;
		}

		private void restore(TransportCargo cargo)
		{
			if (this.uniform == null)
				addPriority(cargo);
			this.selected--;
			if (this.selected == 0)
				this.uniform = null;
		}
	}
}
