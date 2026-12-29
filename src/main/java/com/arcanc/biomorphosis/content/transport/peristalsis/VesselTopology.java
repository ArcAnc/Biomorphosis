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
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

final class VesselTopology
{
	static final int MAX_ROUTE_EDGES = 256;
	private static final int CHANGE_BUDGET = 256;
	private static final int GRAPH_BUDGET = 512;
	private static final int MAX_SEARCHES = 512;
	private final ServerLevel level;
	private final WorldObjectManager objects;
	private final LinkedHashSet<UUID> changes = new LinkedHashSet<>();
	private final Map<UUID, VesselObject> vessels = new HashMap<>();
	private final Map<UUID, Set<Long>> vesselChunks = new HashMap<>();
	private final Map<Long, Set<UUID>> byChunk = new HashMap<>();
	private final Set<Long> unloaded = new HashSet<>();
	private final LinkedHashSet<Long> loading = new LinkedHashSet<>();
	private final Map<Face, Set<End>> byFace = new HashMap<>();
	private final Map<UUID, Edge> edges = new HashMap<>();
	private final Map<Vertex, Map<UUID, Edge>> adjacency = new HashMap<>();
	private final Map<Vertex, Component> components = new HashMap<>();
	private final LinkedHashSet<Vertex> componentRequests = new LinkedHashSet<>();
	private final LinkedHashSet<Component> building = new LinkedHashSet<>();
	private final LinkedHashSet<Component> routing = new LinkedHashSet<>();
	private long sequence;

	VesselTopology(ServerLevel level)
	{
		this.level = level;
		this.objects = WorldObjectManager.get(level);
		for (WorldObjectSnapshot snapshot : this.objects.ofType(VesselTypeReg.VESSEL.get()))
			queue(snapshot.id());
		this.objects.observe(this :: changed);
	}

	private void changed(WorldObjectManager.Change change)
	{
		Optional<WorldObject> after = change.after().map(WorldObjectSnapshot :: object);
		Optional<WorldObject> before = change.before().map(WorldObjectSnapshot :: object);
		if (after.orElse(null) instanceof VesselObject vessel)
		{
			if (before.orElse(null) instanceof VesselObject old && old.geometryVersion() == vessel.geometryVersion() &&
					old.contacts().equals(vessel.contacts()) && old.anchors().equals(vessel.anchors()) && old.topologyVersion() == vessel.topologyVersion() &&
					old.tissue().equals(vessel.tissue()))
			{
				// Refresh the edge snapshot without retiring the component or its routes.
				if (!old.wall().equals(vessel.wall()) && !this.changes.contains(vessel.id()))
				{
					this.vessels.put(vessel.id(), vessel);
					VesselTopology.Edge edge = this.edges.get(vessel.id());
					if (edge != null)
						putEdge(new Edge(vessel, edge.first, edge.last));
				}
				return;
			}
			queue(vessel.id());
		}
		else if (before.orElse(null) instanceof VesselObject old)
			queue(old.id());
		else
			after.or(() -> before).ifPresent(parent ->
			{
				for (WorldObjectSnapshot dependent : this.objects.dependents(parent.id()))
					if (dependent.object() instanceof VesselObject)
						queue(dependent.id());
			});
	}

	void chunkChanged(long chunk, boolean load)
	{
		Set<UUID> affected = this.byChunk.get(chunk);
		if (affected == null)
			return;
		if (load)
			this.loading.add(chunk);
		else
		{
			this.loading.remove(chunk);
			this.unloaded.add(chunk);
			affected.forEach(this :: queue);
		}
	}

	void organChanged(BlockPos pos)
	{
		for (Direction side : Direction.values())
			for (End end : this.byFace.getOrDefault(new Face(pos, side), Set.of()))
				queue(end.vessel());
	}

	private void queue(UUID id)
	{
		if (!this.changes.add(id))
			return;
		VesselTopology.Edge edge = this.edges.get(id);
		if (edge != null)
		{
			VesselTopology.Component component = this.components.get(edge.first);
			if (component != null)
				component.pending.add(id);
		}
	}

	void update()
	{
		int checks = Math.min(32, this.loading.size());
		for (int index = 0; index < checks; index++)
		{
			long chunk = this.loading.removeFirst();
			if (chunkReady(chunk))
			{
				this.unloaded.remove(chunk);
				this.byChunk.getOrDefault(chunk, Set.of()).forEach(this :: queue);
			}
			else
				this.loading.add(chunk);
		}
		for (int i = 0; i < CHANGE_BUDGET && !this.changes.isEmpty(); i++)
			update(this.changes.removeFirst());
		updateComponents();
		updateRoutes();
	}

	private void invalidate(Vertex vertex)
	{
		VesselTopology.Component component = this.components.remove(vertex);
		if (component != null)
			retire(component);
	}

	private void retire(Component component)
	{
		component.retired = true;
		component.routes.clear();
		component.searches.clear();
		this.building.remove(component);
		this.routing.remove(component);
	}

	private void update(UUID id)
	{
		VesselObject before = this.vessels.get(id);
		VesselObject now = this.objects.find(id).map(WorldObjectSnapshot :: object).
				filter(VesselObject.class :: isInstance).map(VesselObject.class :: cast).orElse(null);
		if (before != now)
		{
			if (before != null)
				index(before, false);
			if (now != null)
			{
				index(now, true);
				this.vessels.put(id, now);
			}
			else
				this.vessels.remove(id);
		}

		Edge old = this.edges.get(id);
		Edge replacement = null;
		if (now != null && loaded(now))
		{
			Vertex first = vertex(now, false);
			Vertex last = vertex(now, true);
			if (first != null && last != null)
				replacement = new Edge(now, first, last);
		}
		Component component = old == null ? null : this.components.get(old.first);
		if (component != null)
			component.pending.remove(id);
		if (Objects.equals(old, replacement))
			return;
		boolean retained = old != null && replacement != null && old.first.equals(replacement.first) &&
				old.last.equals(replacement.last) && old.vessel.topologyVersion() == replacement.vessel.topologyVersion();
		if (retained && component != null && !component.retired)
		{
			if (component.edges.contains(id))
				component.maintenance += maintenance(replacement) - maintenance(old);
			if (old.vessel.path().length() != replacement.vessel.path().length())
			{
				component.routes.clear();
				component.searches.clear();
				this.routing.remove(component);
			}
		}
		if (old != null && !retained)
		{
			invalidate(old.first);
			invalidate(old.last);
			removeEdge(old.first, id);
			removeEdge(old.last, id);
			this.edges.remove(id);
		}
		if (replacement != null)
		{
			if (!retained)
			{
				invalidate(replacement.first);
				invalidate(replacement.last);
			}
			putEdge(replacement);
		}
	}

	private void putEdge(Edge edge)
	{
		UUID id = edge.vessel.id();
		this.edges.put(id, edge);
		this.adjacency.computeIfAbsent(edge.first, unused -> new LinkedHashMap<>()).put(id, edge);
		this.adjacency.computeIfAbsent(edge.last, unused -> new LinkedHashMap<>()).put(id, edge);
	}

	private static double maintenance(Edge edge)
	{
		return edge.vessel.path().length() * edge.vessel.tissue().maintenance();
	}

	private void removeEdge(Vertex vertex, UUID id)
	{
		Map<UUID, VesselTopology.Edge> incident = this.adjacency.get(vertex);
		if (incident != null)
		{
			incident.remove(id);
			if (incident.isEmpty())
				this.adjacency.remove(vertex);
		}
	}

	private void index(VesselObject vessel, boolean add)
	{
		Set<Long> chunks = add ? this.vesselChunks.computeIfAbsent(vessel.id(), unused -> chunks(vessel)) :
				this.vesselChunks.remove(vessel.id());
		for (long chunk : chunks)
		{
			index(this.byChunk, chunk, vessel.id(), add);
			if (!this.byChunk.containsKey(chunk))
			{
				this.unloaded.remove(chunk);
				this.loading.remove(chunk);
			}
		}
		for (boolean last : new boolean[] {false, true})
			if (anchor(vessel, last) instanceof Attachments.Surface surface)
				index(this.byFace, new Face(surface.block(), surface.face()), new End(vessel.id(), last), add);
	}

	private static <K, V> void index(Map<K, Set<V>> map, K key, V value, boolean add)
	{
		if (add)
			map.computeIfAbsent(key, unused -> new LinkedHashSet<>()).add(value);
		else
		{
			Set<V> values = map.get(key);
			values.remove(value);
			if (values.isEmpty())
				map.remove(key);
		}
	}

	private static Set<Long> chunks(VesselObject vessel)
	{
		AABB bounds = vessel.bounds();
		int minX = Mth.floor(bounds.minX) >> 4;
		int minZ = Mth.floor(bounds.minZ) >> 4;
		int maxX = Mth.floor(bounds.maxX) >> 4;
		int maxZ = Mth.floor(bounds.maxZ) >> 4;
		Set<Long> chunks = new HashSet<>();
		for (int x = minX; x <= maxX; x++)
			for (int z = minZ; z <= maxZ; z++)
				chunks.add(ChunkPos.asLong(x, z));
		for (BlockPos support : vessel.supports())
			chunks.add(ChunkPos.asLong(support));
		for (SpatialAttachment attachment : vessel.anchors())
			if (attachment instanceof Attachments.Surface surface)
				chunks.add(ChunkPos.asLong(surface.block()));
		return Set.copyOf(chunks);
	}

	private boolean loaded(VesselObject vessel)
	{
		for (long chunk : this.vesselChunks.get(vessel.id()))
			if (this.unloaded.contains(chunk) || !chunkReady(chunk))
				return false;
		return true;
	}

	private boolean chunkReady(long chunk)
	{
		return this.level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
	}

	private static SpatialAttachment anchor(VesselObject vessel, boolean last)
	{
		return last ? vessel.anchors().getLast() : vessel.anchors().getFirst();
	}

	private @Nullable Vertex vertex(VesselObject vessel, boolean last)
	{
		SpatialAttachment anchor = anchor(vessel, last);
		if (anchor instanceof Attachments.Port port)
			return port.frame(this.level).isPresent() ? new Junction(port.object()) : null;
		if (anchor instanceof Attachments.Surface surface)
		{
			LevelChunk block = this.level.getChunkSource().getChunkNow(surface.block().getX() >> 4, surface.block().getZ() >> 4);
			if (block != null && block.getBlockEntity(surface.block()) instanceof BioFluidTransmitter)
				return new Organ(surface.block());
		}
		return new End(vessel.id(), last);
	}

	boolean connected(UUID node, BlockTransportEndpoint source)
	{
		VesselTopology.Component origin = terminal(source).map(this :: component).orElse(null);
		return origin != null && component(new Junction(node)) == origin;
	}

	Optional<End> terminal(BlockTransportEndpoint endpoint)
	{
		if (!endpoint.block().dimension().equals(this.level.dimension()))
			return Optional.empty();
		Set<VesselTopology.End> ends = this.byFace.getOrDefault(new Face(endpoint.block().pos(), endpoint.side()), Set.of());
		if (ends.size() != 1)
			return Optional.empty();
		End end = ends.iterator().next();
		Edge edge = edge(end.vessel());
		return edge != null && end.equals(edge.at(end.last())) ? Optional.of(end) : Optional.empty();
	}

	@Nullable
	Edge edge(UUID id)
	{
		return this.changes.contains(id) ? null : this.edges.get(id);
	}

	boolean exists(Leg leg)
	{
		return this.objects.find(leg.vessel()).map(WorldObjectSnapshot :: object).
				filter(VesselObject.class :: isInstance).map(VesselObject.class :: cast).
				filter(vessel -> vessel.topologyVersion() == leg.topologyVersion()).isPresent();
	}

	boolean isLoaded(UUID id)
	{
		VesselObject vessel = this.vessels.get(id);
		return !this.changes.contains(id) && vessel != null && loaded(vessel);
	}

	@Nullable
	Component indexedComponent(UUID id)
	{
		VesselTopology.Edge edge = this.edges.get(id);
		return edge == null ? null : this.components.get(edge.first);
	}

	@Nullable
	Component component(Edge edge)
	{
		return edge(edge.vessel.id()) == edge ? component(edge.first) : null;
	}

	@Nullable
	Component transmitterComponent(BlockPos position)
	{
		return component(new Organ(position));
	}

	private @Nullable Component component(Vertex vertex)
	{
		Component component = this.components.get(vertex);
		if ((component == null || component.retired) && this.adjacency.containsKey(vertex))
			this.componentRequests.add(vertex);
		return component != null && component.ready() ? component : null;
	}

	Optional<Face> face(End end)
	{
		Edge edge = this.edges.get(end.vessel);
		if (edge != null && anchor(edge.vessel, end.last) instanceof Attachments.Surface surface)
			return Optional.of(new Face(surface.block(), surface.face()));
		return Optional.empty();
	}

	List<Leg> outgoing(Vertex vertex, UUID incoming)
	{
		return this.adjacency.getOrDefault(vertex, Map.of()).values().stream().
				filter(edge -> !edge.vessel.id().equals(incoming)).
				map(edge -> new Leg(edge.vessel.id(), edge.vessel.topologyVersion(), edge.first.equals(vertex))).toList();
	}

	private void updateComponents()
	{
		for (int budget = GRAPH_BUDGET; budget > 0; budget--)
		{
			if (!this.componentRequests.isEmpty() && (this.building.isEmpty() || budget % 4 == 0))
			{
				Vertex next = this.componentRequests.removeFirst();
				VesselTopology.Component owner = this.components.get(next);
				if (owner != null && !owner.retired || !this.adjacency.containsKey(next))
					continue;
				VesselTopology.Component component = new Component(++this.sequence);
				this.components.put(next, component);
				component.open.add(next);
				this.building.add(component);
				continue;
			}
			if (this.building.isEmpty())
				break;
			VesselTopology.Component component = this.building.removeFirst();
			visit(component);
			if (!component.retired && !component.complete)
				this.building.add(component);
		}
	}

	private void visit(Component component)
	{
		Vertex current = component.open.removeFirst();
		if (current instanceof Organ organ)
			component.organs.add(organ.pos);
		else if (current instanceof End end && face(end).isPresent())
			component.terminals.add(end);
		for (Edge edge : this.adjacency.getOrDefault(current, Map.of()).values())
		{
			UUID id = edge.vessel.id();
			if (this.changes.contains(id))
				component.pending.add(id);
			component.account(id, maintenance(edge));
			Vertex other = edge.other(current);
			VesselTopology.Component owner = this.components.get(other);
			if (owner == component)
				continue;
			// Concurrent floods met. Only the older one continues across the shared graph.
			if (owner != null && !owner.retired)
			{
				if (owner.sequence < component.sequence)
				{
					retire(component);
					return;
				}
				retire(owner);
			}
			this.components.put(other, component);
			component.open.add(other);
		}
		component.complete = component.open.isEmpty();
	}

	Optional<List<Leg>> route(End from, End to)
	{
		return route(from, to, Set.of());
	}

	Optional<List<Leg>> route(Vertex from, End to, Set<Directed> blocked)
	{
		if (!this.adjacency.containsKey(from) || !this.adjacency.containsKey(to))
			return Optional.empty();
		if (from.equals(to))
			return Optional.of(List.of());
		Component start = component(from);
		Component end = component(to);
		if (start == null || start != end)
			return Optional.empty();
		VesselTopology.RouteKey key = new RouteKey(from, to, blocked);
		Optional<List<PeristalticMedium.Leg>> cached = start.routes.get(key);
		if (cached != null)
			return cached;
		if (start.searches.size() < MAX_SEARCHES)
		{
			start.searches.computeIfAbsent(key, RouteSearch :: new);
			this.routing.add(start);
		}
		return Optional.empty();
	}

	enum RouteStatus
	{
		FOUND, SEARCHING, BUDGET, UNREACHABLE
	}

	RouteStatus routeStatus(Vertex from, End to, Set<Directed> blocked)
	{
		VesselTopology.Component start = component(from);
		VesselTopology.Component end = component(to);
		if (start == null || end == null)
			return RouteStatus.SEARCHING;
		if (start != end)
			return RouteStatus.UNREACHABLE;
		if (from.equals(to))
			return RouteStatus.FOUND;
		VesselTopology.RouteKey key = new RouteKey(from, to, blocked);
		Optional<List<PeristalticMedium.Leg>> cached = start.routes.get(key);
		if (cached != null)
			return cached.isPresent() ? RouteStatus.FOUND : RouteStatus.UNREACHABLE;
		return !start.searches.containsKey(key) && start.searches.size() >= MAX_SEARCHES ?
				RouteStatus.BUDGET : RouteStatus.SEARCHING;
	}

	boolean routePending(Vertex from, End to, Set<Directed> blocked)
	{
		VesselTopology.RouteStatus status = routeStatus(from, to, blocked);
		return status == RouteStatus.SEARCHING || status == RouteStatus.BUDGET;
	}

	private void updateRoutes()
	{
		for (int budget = GRAPH_BUDGET; budget > 0 && !this.routing.isEmpty(); budget--)
		{
			VesselTopology.Component component = this.routing.removeFirst();
			VesselTopology.RouteSearch search = component.searches.pollFirstEntry().getValue();
			if (search.step())
			{
				component.routes.put(search.key, search.result());
				if (component.routes.size() > MAX_SEARCHES)
					component.routes.pollFirstEntry();
			}
			else
				component.searches.put(search.key, search);
			if (!component.searches.isEmpty())
				this.routing.add(component);
		}
	}

	record End(UUID vessel, boolean last) implements Vertex
	{
	}

	record Face(BlockPos pos, Direction side)
	{
	}

	record Directed(UUID vessel, boolean forward)
	{
		Directed(Leg leg)
		{
			this(leg.vessel(), leg.forward());
		}
	}

	interface Vertex
	{
	}

	private record Organ(BlockPos pos) implements Vertex
	{
	}

	private record Junction(UUID id) implements Vertex
	{
	}

	record Edge(VesselObject vessel, Vertex first, Vertex last)
	{
		Vertex at(boolean end)
		{
			return end ? this.last : this.first;
		}

		Vertex other(Vertex from)
		{
			return from.equals(this.first) ? this.last : this.first;
		}

		Vec3 point(Leg leg, double distance)
		{
			return this.vessel.path().position(leg.forward() ? distance : this.vessel.path().length() - distance);
		}
	}

	static final class Component
	{
		private final ArrayDeque<Vertex> open = new ArrayDeque<>();
		final Set<UUID> edges = new HashSet<>();
		final List<End> terminals = new ArrayList<>();
		@Nullable UUID representative;
		final Set<BlockPos> organs = new HashSet<>();
		double maintenance;
		private final long sequence;
		private final Set<UUID> pending = new HashSet<>();
		private final LinkedHashMap<RouteKey, Optional<List<Leg>>> routes = new LinkedHashMap<>(16, 0.75f, true);
		private final LinkedHashMap<RouteKey, RouteSearch> searches = new LinkedHashMap<>();
		private boolean retired;
		private boolean complete;

		Component(long sequence)
		{
			this.sequence = sequence;
		}

		void account(UUID id, double cost)
		{
			if (!this.edges.add(id))
				return;
			this.maintenance += cost;
			if (this.representative == null || id.compareTo(this.representative) < 0)
				this.representative = id;
		}

		double generation(double power, Set<BlockPos> credited, java.util.function.Predicate<BlockPos> active)
		{
			return generation(power, pos -> active.test(pos) && credited.add(pos));
		}

		double generation(double power, java.util.function.Predicate<BlockPos> active)
		{
			double generated = 0;
			for (BlockPos pos : this.organs)
				if (active.test(pos))
					generated += power;
			return generated;
		}

		boolean ready()
		{
			return this.complete && !this.retired && this.pending.isEmpty();
		}
	}

	private record RouteKey(Vertex from, End to, Set<Directed> blocked)
	{
	}

	private record Visit(Vertex vertex, double distance, long order)
	{
	}

	private record Parent(Vertex from, Leg leg)
	{
	}

	private final class RouteSearch
	{
		private final RouteKey key;
		private final Map<Vertex, Double> distances = new HashMap<>();
		private final Map<Vertex, Parent> parents = new HashMap<>();
		private final PriorityQueue<Visit> open = new PriorityQueue<>(Comparator.comparingDouble(Visit :: distance).thenComparingLong(Visit :: order));
		private boolean found;
		private long order;

		private RouteSearch(RouteKey key)
		{
			this.key = key;
			this.distances.put(key.from, 0d);
			this.open.add(new Visit(key.from, 0, this.order++));
		}

		private boolean step()
		{
			Visit visit = this.open.poll();
			if (visit == null)
				return true;
			if (visit.distance != this.distances.get(visit.vertex))
				return false;
			if (visit.vertex.equals(this.key.to))
			{
				this.found = true;
				return true;
			}
			for (Edge edge : adjacency.getOrDefault(visit.vertex, Map.of()).values())
			{
				boolean forward = edge.first.equals(visit.vertex);
				if (this.key.blocked.contains(new Directed(edge.vessel.id(), forward)))
					continue;
				Vertex next = edge.other(visit.vertex);
				double cost = visit.distance + edge.vessel.path().length();
				if (cost < this.distances.getOrDefault(next, Double.POSITIVE_INFINITY))
				{
					this.distances.put(next, cost);
					this.parents.put(next, new Parent(visit.vertex, new Leg(edge.vessel.id(), edge.vessel.topologyVersion(), forward)));
					this.open.add(new Visit(next, cost, this.order++));
				}
			}
			return false;
		}

		private Optional<List<Leg>> result()
		{
			if (!this.found)
				return Optional.empty();
			List<Leg> legs = new ArrayList<>();
			Vertex vertex = this.key.to;
			while (!vertex.equals(this.key.from) && legs.size() < MAX_ROUTE_EDGES)
			{
				Parent parent = this.parents.get(vertex);
				legs.add(parent.leg);
				vertex = parent.from;
			}
			if (!vertex.equals(this.key.from))
				return Optional.empty();
			Collections.reverse(legs);
			return Optional.of(List.copyOf(legs));
		}
	}
}
