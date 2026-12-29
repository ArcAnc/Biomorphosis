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
import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.arcanc.biomorphosis.content.transport.TransportEndpoint.Action.SIMULATE;

/** Collects receptor behavior and allocates bounded work against the shared physical graph. */
final class ReceptorPlanner implements ReceptorMode.Planner
{
	private static final int WORK_BUDGET = 24;
	private static final int CANDIDATE_BUDGET = 12;
	private static final int SEARCH_LIMIT = 1024;
	private static final int SEARCH_TIMEOUT = 1200;
	private static final int PASSAGE_LIMIT = 64;
	static final int SERVO_SHIPMENT_LIMIT = 10;
	private final ServerLevel level;
	private final VesselTopology topology;
	private final PeristalticNetwork network;
	private final PeristalticData data;
	private final Map<UUID, ReceptorObject> offers = new HashMap<>();
	private final Map<UUID, ReceptorObject> requests = new HashMap<>();
	private final Map<UUID, Map<UUID, ReceptorObject>> requestsByVessel = new HashMap<>();
	private final Map<UUID, NavigableMap<Double, Map<UUID, Restriction>>> byVessel = new HashMap<>();
	private final LinkedHashMap<SearchKey, SearchProgress> searches = new LinkedHashMap<>();
	private final Map<VesselTopology.Component, Candidates> componentRequests = new WeakHashMap<>();
	private final Map<VesselTopology.Component, List<Restriction>> componentRestrictions = new WeakHashMap<>();
	private final LinkedHashSet<UUID> work = new LinkedHashSet<>();
	private final Map<UUID, PassageCursor> passages = new HashMap<>();
	private final Map<UUID, Long> next = new HashMap<>();
	private final Map<UUID, Long> served = new HashMap<>();
	private final Map<UUID, Rotation> rotations = new HashMap<>();
	private final Map<UUID, Integer> retryDelay = new HashMap<>();
	private final Map<UUID, Integer> pages = new HashMap<>();
	private final Map<UUID, Rotation> probes = new HashMap<>();
	private final Map<UUID, Integer> sourceCursor = new HashMap<>();
	private final Map<UUID, ReceptorStatus> outcomes = new HashMap<>();
	private long serviceSequence;

	private enum SearchKind
	{
		OFFER, CLAIM, FORWARD_PRODUCT, REVERSE_PRODUCT;

		boolean product()
		{
			return this == FORWARD_PRODUCT || this == REVERSE_PRODUCT;
		}
	}

	private record SearchKey(UUID requester, SearchKind kind)
	{
	}

	/** New searches follow service order. An unfinished pass keeps its own stable ordering. */
	private static final class Candidates
	{
		private final List<ReceptorObject> ordered;
		private @Nullable List<ReceptorObject> snapshot;

		private Candidates(List<ReceptorObject> ordered)
		{
			this.ordered = ordered;
		}

		private List<ReceptorObject> snapshot()
		{
			if (this.snapshot == null)
				this.snapshot = List.copyOf(this.ordered);
			return this.snapshot;
		}

		private void served(ReceptorObject object)
		{
			if (!this.ordered.remove(object))
				return;
			int index = this.ordered.size();
			while (index > 0 && this.ordered.get(index - 1).configuration().settings().priority() < object.configuration().settings().priority())
				index--;
			this.ordered.add(index, object);
			this.snapshot = null;
		}
	}

	private record SearchProgress(VesselTopology.Vertex from, Candidates group, List<ReceptorObject> order, TransportResource resource,
								  @Nullable BlockTransportEndpoint source, Set<VesselTopology.Directed> visited,
								  int offset, int unresolved, long updated)
	{
		boolean matches(Candidates current, TransportResource offered, @Nullable BlockTransportEndpoint endpoint,
						Set<VesselTopology.Directed> excluded)
		{
			return this.group == current && this.resource.amount() == offered.amount() && this.resource.sameVariant(offered) &&
					Objects.equals(this.source, endpoint) && this.visited.equals(excluded);
		}
	}

	ReceptorPlanner(ServerLevel level, VesselTopology topology, PeristalticNetwork network, PeristalticData data)
	{
		this.level = level;
		this.topology = topology;
		this.network = network;
		this.data = data;
		WorldObjectManager objects = WorldObjectManager.get(level);
		for (WorldObjectSnapshot snapshot : objects.ofType(ReceptorTypes.RECEPTOR.get()))
			add((ReceptorObject)snapshot.object());
		objects.observe(change ->
		{
			Optional<ReceptorObject> before = change.before().map(WorldObjectSnapshot :: object).
					filter(ReceptorObject.class :: isInstance).map(ReceptorObject.class :: cast);
			Optional<ReceptorObject> after = change.after().map(WorldObjectSnapshot :: object).
					filter(ReceptorObject.class :: isInstance).map(ReceptorObject.class :: cast);
			before.ifPresent(receptor -> remove(receptor, after.filter(next ->
					!next.anchor().equals(receptor.anchor()) && next.configuration().equals(receptor.configuration())).isEmpty()));
			after.ifPresent(this :: add);
		});
	}

	private void add(ReceptorObject object)
	{
		object.configuration().mode().contribute(object, this);
		invalidate(object.anchor().object());
	}

	private void remove(ReceptorObject object, boolean clearPause)
	{
		UUID id = object.id();
		UUID parent = object.anchor().object();
		forget(id);
		this.offers.remove(id);
		if (this.requests.remove(id) != null)
			this.requestsByVessel.computeIfPresent(parent, (key, mounted) ->
			{
				mounted.remove(id);
				return mounted.isEmpty() ? null : mounted;
			});
		this.work.remove(id);
		this.served.remove(id);
		this.next.remove(id);
		this.outcomes.remove(id);
		this.sourceCursor.remove(id);
		this.rotations.remove(id);
		this.probes.remove(id);
		this.pages.remove(id);
		this.retryDelay.remove(id);
		if (clearPause && this.data.writable() && this.data.pausedReceptors.remove(id))
			this.data.setDirty();
		NavigableMap<Double, Map<UUID, ReceptorPlanner.Restriction>> vessel = this.byVessel.get(parent);
		if (vessel != null)
		{
			vessel.computeIfPresent(object.anchor().distance(), (key, mounted) ->
			{
				mounted.remove(id);
				return mounted.isEmpty() ? null : mounted;
			});
			if (vessel.isEmpty())
				this.byVessel.remove(parent);
		}
		invalidate(object.anchor().object());
	}

	void forget(UUID requester)
	{
		this.passages.remove(requester);
		if (this.searches.isEmpty())
			return;
		this.searches.remove(new SearchKey(requester, SearchKind.OFFER));
		this.searches.remove(new SearchKey(requester, SearchKind.CLAIM));
		finishProducts(requester);
	}

	private void invalidate(UUID vessel)
	{
		if (!this.passages.isEmpty())
			this.passages.values().removeIf(cursor -> cursor.leg().vessel().equals(vessel));
		VesselTopology.Component component = this.topology.indexedComponent(vessel);
		if (component != null)
		{
			this.componentRequests.remove(component);
			this.componentRestrictions.remove(component);
		}
	}

	@Override
	public void offer(ReceptorObject receptor)
	{
		this.offers.put(receptor.id(), receptor);
		this.work.add(receptor.id());
	}

	@Override
	public void request(ReceptorObject receptor)
	{
		this.requests.put(receptor.id(), receptor);
		this.requestsByVessel.computeIfAbsent(receptor.anchor().object(), key -> new HashMap<>()).put(receptor.id(), receptor);
		this.work.add(receptor.id());
	}

	@Override
	public void restrict(ReceptorObject receptor, ReceptorMode.Passage passage)
	{
		Restriction result = new Restriction(receptor, passage);
		this.byVessel.computeIfAbsent(receptor.anchor().object(), id -> new TreeMap<>()).
				computeIfAbsent(receptor.anchor().distance(), position -> new LinkedHashMap<>()).put(receptor.id(), result);
	}

	void pause(UUID id)
	{
		if ((this.offers.containsKey(id) || this.requests.containsKey(id)) && this.data.pausedReceptors.add(id))
			this.data.setDirty();
	}

	void retry(UUID id, ReceptorStatus reason)
	{
		if (!this.offers.containsKey(id) && !this.requests.containsKey(id))
			return;
		this.outcomes.put(id, reason);
		int delay = this.retryDelay.merge(id, 20, (previous, initial) -> Math.min(400, previous * 2));
		this.next.merge(id, this.level.getGameTime() + delay, Math :: max);
	}

	/** A long return may have consumed the entire delay before the source accepted it. */
	void returned(UUID id)
	{
		Integer delay = this.retryDelay.get(id);
		if (delay != null)
			this.next.merge(id, this.level.getGameTime() + delay, Math :: max);
	}

	void delivered(UUID id)
	{
		this.retryDelay.remove(id);
	}

	private boolean expiredSearch(long time)
	{
		return !this.searches.isEmpty() && time - this.searches.firstEntry().getValue().updated() > SEARCH_TIMEOUT;
	}

	void expireSearches(long time)
	{
		// Allow one work rotation beyond the longest servo interval before idle cleanup.
		long cutoff = time - Math.ceilDiv(this.work.size(), WORK_BUDGET);
		for (int index = 0; index < WORK_BUDGET && expiredSearch(cutoff); index++)
			this.searches.pollFirstEntry();
	}

	void tick(long time)
	{
		expireSearches(time);
		List<UUID> due = new ArrayList<>();
		int count = Math.min(WORK_BUDGET, this.work.size());
		for (int index = 0; index < count; index++)
		{
			UUID id = this.work.removeFirst();
			this.work.add(id);
			if (time >= this.next.getOrDefault(id, 0L) && !this.data.pausedReceptors.contains(id))
				due.add(id);
		}
		due.sort(Comparator.comparingInt((UUID id) -> receptor(id).orElseThrow().configuration().settings().priority()).reversed().
				thenComparingLong(id -> this.served.getOrDefault(id, 0L)));
		for (UUID id : due)
		{
			ReceptorObject object = receptor(id).orElseThrow();
			ReceptorSettings settings = object.configuration().settings();
			this.next.put(id, time + (this.offers.containsKey(id) ? settings.interval() : 10));
			VesselTopology.Component component = component(object);
			ReceptorStatus status;
			if (component == null)
				status = this.topology.isLoaded(object.anchor().object()) ? ReceptorStatus.SEARCHING : ReceptorStatus.UNLOADED;
			else if (!settings.defined(this.level))
				status = ReceptorStatus.INVALID_FILTER;
			else
			{
				status = this.offers.containsKey(id) ? dispatchOffer(object, component) : ReceptorStatus.WAITING;
				if (this.requests.containsKey(id))
				{
					ReceptorStatus request = dispatchRequest(object, component);
					if (status != ReceptorStatus.SENT)
						status = request;
				}
			}
			if (status == ReceptorStatus.FULL || status == ReceptorStatus.DESTINATION)
				retry(id, status);
			else
				this.outcomes.put(id, status);
		}
	}

	ReceptorStatus status(ReceptorObject object)
	{
		if (this.data.pausedReceptors.contains(object.id()))
			return ReceptorStatus.PAUSED;
		if (!object.configuration().settings().defined(this.level))
			return ReceptorStatus.INVALID_FILTER;
		ReceptorStatus outcome = this.outcomes.getOrDefault(object.id(), this.work.contains(object.id()) ? ReceptorStatus.WAITING : ReceptorStatus.FILTER);
		if (outcome == ReceptorStatus.NO_MATCH && this.offers.containsKey(object.id()))
			return object.configuration().settings().source().map(this :: emptySource).orElse(outcome);
		return outcome;
	}

	private ReceptorStatus emptySource(BlockTransportEndpoint source)
	{
		if (!source.available(this.level))
			return unavailable(source, ReceptorStatus.SOURCE);
		return source.stock(this.level, ResourcePredicates.Any.INSTANCE, 1, false) == 0 ?
				ReceptorStatus.EMPTY : ReceptorStatus.NO_MATCH;
	}

	private ReceptorStatus unavailable(BlockTransportEndpoint endpoint, ReceptorStatus fallback)
	{
		BlockPos pos = endpoint.block().pos();
		return this.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null ?
				ReceptorStatus.UNLOADED : fallback;
	}

	ReceptorStatus routeFailure(BlockTransportEndpoint source, @Nullable BlockTransportEndpoint destination, TransportResource resource)
	{
		VesselTopology.End from = this.topology.terminal(source).orElse(null);
		VesselTopology.End to = destination == null ? null : this.topology.terminal(destination).orElse(null);
		if (from == null || to == null)
			return ReceptorStatus.NO_ROUTE;
		VesselTopology.Edge edge = this.topology.edge(from.vessel());
		VesselTopology.Component component = edge == null ? null : this.topology.component(edge);
		if (component == null)
			return ReceptorStatus.SEARCHING;
		Set<VesselTopology.Directed> denied = blocked(component, resource);
		if (this.topology.routePending(from, to, denied))
			return ReceptorStatus.SEARCHING;
		return denied.isEmpty() ? ReceptorStatus.NO_ROUTE : ReceptorStatus.BLOCKED;
	}

	Optional<ReceptorObject> receptor(UUID id)
	{
		return Optional.ofNullable(this.offers.getOrDefault(id, this.requests.get(id)));
	}

	private @Nullable VesselTopology.Component component(ReceptorObject object)
	{
		VesselTopology.Edge edge = this.topology.edge(object.anchor().object());
		if (edge == null || edge.vessel().geometryVersion() != object.anchor().geometryVersion())
			return null;
		return this.topology.component(edge);
	}

	ResourcePredicate predicate(ReceptorObject object)
	{
		ReceptorSettings settings = object.configuration().settings();
		ResourcePredicate filter = settings.filterPredicate();
		return settings.predicate().flatMap(TransportDefinitions.get(this.level) :: predicate).
				<ResourcePredicate>map(legacy -> new ResourcePredicates.AllOf(List.of(legacy, filter))).orElse(filter);
	}

	private ReceptorStatus dispatchOffer(ReceptorObject object, VesselTopology.Component component)
	{
		ReceptorSettings settings = object.configuration().settings();
		BlockTransportEndpoint source = settings.source().orElse(null);
		if (source == null)
			return ReceptorStatus.UNCONFIGURED;
		if (!belongs(source, component) || !source.available(this.level))
			return unavailable(source, ReceptorStatus.SOURCE);
		ResourcePredicate predicate = predicate(object);
		int limit = settings.stock() == 0 ? settings.amount() :
				Math.min(settings.amount(), source.stock(this.level, predicate, settings.amount() + settings.stock(), false) - settings.stock());
		if (limit <= 0)
			return ReceptorStatus.RESERVE;
		Optional<BlockTransportEndpoint> target = settings.recipient();
		if (target.isPresent() && !belongs(target.get(), component))
			return unavailable(target.get(), ReceptorStatus.DESTINATION);
		int shipmentLimit = object.configuration().mode() == ReceptorTypes.SERVO.get() ?
				SERVO_SHIPMENT_LIMIT : PeristalticNetwork.DEFAULT_SHIPMENT_LIMIT;
		ReceptorSettings.Extraction mode = settings.extraction();
		if (object.configuration().mode() != ReceptorTypes.SERVO.get() || mode == ReceptorSettings.Extraction.FIRST)
			return offerVariant(object, component, source, target, predicate, limit, shipmentLimit);

		BlockTransportEndpoint.VariantPage page = source.variantPage(this.level, predicate, limit, this.pages.getOrDefault(object.id(), 0));
		List<TransportResource> variants = page.variants();
		UUID id = object.id();
		SearchKey key = new SearchKey(id, SearchKind.OFFER);
		if (variants.isEmpty())
		{
			this.searches.remove(key);
			this.pages.put(id, page.next());
			return ReceptorStatus.NO_MATCH;
		}
		SearchProgress pending = this.searches.get(key);
		int resume = -1;
		if (pending != null)
			for (int i = 0; i < variants.size(); i++)
				if (pending.resource().sameVariant(variants.get(i)))
				{
					resume = i;
					break;
				}
		ReceptorPlanner.Rotation rotation = this.probes.getOrDefault(id, this.rotations.get(id));
		int first = resume >= 0 ? resume : rotation == null ? 0 : rotation.next(variants);
		boolean random = mode == ReceptorSettings.Extraction.RANDOM;
		List<TransportResource> candidates = random ? new ArrayList<>(variants) : variants;
		ReceptorStatus result = ReceptorStatus.NO_MATCH;
		int attempts = Math.min(8, variants.size());
		for (int attempt = 0; attempt < attempts; attempt++)
		{
			int index = (first + attempt) % variants.size();
			if (random && (attempt != 0 || resume < 0))
				index = this.level.random.nextInt(candidates.size());
			TransportResource selected = random ? candidates.remove(index) : candidates.get(index);
			ResourcePredicates.AllOf exact = new ResourcePredicates.AllOf(List.of(predicate, new ResourcePredicates.Sample(selected)));
			result = offerVariant(object, component, source, target, exact, limit, shipmentLimit);
			if (result == ReceptorStatus.SENT && !random)
			{
				this.rotations.put(id, new Rotation(selected, index));
				this.probes.remove(id);
			}
			if (result != ReceptorStatus.FULL && result != ReceptorStatus.NO_MATCH && result != ReceptorStatus.NO_ROUTE)
				break;
			if (!random)
				this.probes.put(id, new Rotation(selected, index));
		}
		if (!this.searches.containsKey(key))
			this.pages.put(id, page.next());
		return result;
	}

	private record Rotation(TransportResource previous, int index)
	{
		int next(List<TransportResource> variants)
		{
			for (int i = 0; i < variants.size(); i++)
				if (this.previous.sameVariant(variants.get(i)))
					return (i + 1) % variants.size();
			// When the last stack was exhausted, its successor moved into the same position.
			return this.index % variants.size();
		}
	}

	private ReceptorStatus offerVariant(ReceptorObject object, VesselTopology.Component component, BlockTransportEndpoint source,
										Optional<BlockTransportEndpoint> target, ResourcePredicate predicate, int limit, int shipmentLimit)
	{
		ReceptorSettings settings = object.configuration().settings();
		if (target.isEmpty())
		{
			Optional<TransportResource> preview = source.extract(this.level, predicate, limit, SIMULATE);
			if (preview.isEmpty())
			{
				this.searches.remove(new SearchKey(object.id(), SearchKind.OFFER));
				return ReceptorStatus.NO_MATCH;
			}
			ReceptorPlanner.ReceiverSearch search = choose(new SearchKey(object.id(), SearchKind.OFFER), component, source, this.topology.terminal(source).orElseThrow(), preview.get(), Set.of(), false);
			if (search.pending())
				return ReceptorStatus.SEARCHING;
			Optional<ReceptorPlanner.TargetChoice> choice = search.target();
			if (choice.isPresent())
			{
				ReceptorStatus result = this.network.send(object.id(), source, Optional.of(choice.get().endpoint), predicate,
						Math.min(limit, choice.get().room), settings.priority(), shipmentLimit);
				if (result == ReceptorStatus.SENT)
				{
					served(choice.get().receptor.id());
					served(object.id());
				}
				return result;
			}
		}
		ReceptorStatus result = this.network.send(object.id(), source, target, predicate, limit, settings.priority(), shipmentLimit);
		if (result == ReceptorStatus.SENT)
			served(object.id());
		return result;
	}

	private ReceptorStatus dispatchRequest(ReceptorObject object, VesselTopology.Component component)
	{
		ReceptorSettings settings = object.configuration().settings();
		BlockTransportEndpoint destination = settings.recipient().orElse(null);
		if (destination == null)
			return ReceptorStatus.UNCONFIGURED;
		if (!belongs(destination, component) || !destination.available(this.level))
			return unavailable(destination, ReceptorStatus.DESTINATION);
		ResourcePredicate predicate = predicate(object);
		int room = demand(object, destination, predicate);
		if (room <= 0)
			return ReceptorStatus.STOCK;
		List<BlockTransportEndpoint> sources = settings.sources();
		int size = sources.isEmpty() ? component.terminals.size() : sources.size();
		int offset = this.sourceCursor.getOrDefault(object.id(), 0);
		SourceChoice best = null;
		ReceptorStatus failure = ReceptorStatus.NO_SOURCE;
		for (int index = 0; index < Math.min(size, CANDIDATE_BUDGET); index++)
		{
			int candidate = Math.floorMod(offset + index, size);
			BlockTransportEndpoint source = sources.isEmpty() ?
					endpoint(component.terminals.get(candidate), destination.adapter()).orElse(null) : sources.get(candidate);
			if (source == null || source.sameFace(destination) || !source.resourceTypes().equals(destination.resourceTypes()))
				continue;
			if (!belongs(source, component) || !source.available(this.level))
			{
				if (!sources.isEmpty() && failure == ReceptorStatus.NO_SOURCE)
					failure = unavailable(source, ReceptorStatus.SOURCE);
				continue;
			}
			Optional<TransportResource> preview = source.extract(this.level, predicate, room, SIMULATE);
			if (preview.isEmpty())
			{
				if (failure == ReceptorStatus.NO_SOURCE || failure == ReceptorStatus.SOURCE || failure == ReceptorStatus.UNLOADED)
					failure = ReceptorStatus.NO_MATCH;
				continue;
			}
			TransportResource resource = preview.get();
			int accepted = Math.min(room, capacity(destination, resource));
			if (accepted <= 0)
			{
				failure = ReceptorStatus.FULL;
				continue;
			}
			TransportResource portion = resource.withAmount(accepted);
			Optional<List<PeristalticMedium.Leg>> legs = this.network.route(source, destination, portion);
			if (legs.isEmpty())
			{
				failure = routeFailure(source, destination, portion);
				continue;
			}
			double cost = length(legs.get());
			if (best == null || cost < best.cost)
				best = new SourceChoice(source, accepted, cost);
		}
		this.sourceCursor.put(object.id(), size == 0 ? 0 : Math.floorMod(offset + Math.min(size, CANDIDATE_BUDGET), size));
		if (best == null)
			return failure;
		ReceptorStatus result = this.network.send(object.id(), best.source, Optional.of(destination), predicate, best.amount,
				settings.priority(), PeristalticNetwork.DEFAULT_SHIPMENT_LIMIT);
		if (result == ReceptorStatus.SENT)
			served(object.id());
		return result;
	}

	void served(UUID id)
	{
		this.served.put(id, ++this.serviceSequence);
		ReceptorObject object = this.requests.get(id);
		if (object != null)
		{
			Candidates candidates = this.componentRequests.get(component(object));
			if (candidates != null)
				candidates.served(object);
		}
		this.outcomes.put(id, ReceptorStatus.SENT);
	}

	boolean belongs(BlockTransportEndpoint endpoint, VesselTopology.Component component)
	{
		VesselTopology.End terminal = this.topology.terminal(endpoint).orElse(null);
		VesselTopology.Edge edge = terminal == null ? null : this.topology.edge(terminal.vessel());
		return edge != null && this.topology.component(edge) == component;
	}

	Optional<BlockTransportEndpoint> endpoint(VesselTopology.End end, BlockTransportEndpoint.BlockAdapter<?> adapter)
	{
		return this.topology.face(end).map(face ->
				new BlockTransportEndpoint(GlobalPos.of(this.level.dimension(), face.pos()), face.side(), adapter)).
				filter(endpoint -> this.topology.terminal(endpoint).filter(end :: equals).isPresent());
	}

	private int demand(ReceptorObject object, BlockTransportEndpoint endpoint, ResourcePredicate predicate)
	{
		ReceptorSettings settings = object.configuration().settings();
		int target = settings.stock();
		if (target == 0)
			return settings.amount();
		int stored = endpoint.stock(this.level, predicate, target, true);
		return Math.min(settings.amount(), target - stored - this.network.inbound(endpoint, predicate, target - stored));
	}

	private int capacity(BlockTransportEndpoint endpoint, TransportResource resource)
	{
		return this.network.capacity(endpoint, resource);
	}

	ReceiverSearch claim(TransportCargo cargo, VesselTopology.Edge edge, Leg leg, Set<VesselTopology.Directed> visited)
	{
		VesselTopology.Component component = this.topology.component(edge);
		if (component == null)
			return new ReceiverSearch(Optional.empty(), true);
		return choose(new SearchKey(cargo.id(), SearchKind.CLAIM), component, source(cargo), edge.at(leg.forward()), cargo.resource(), visited, true);
	}

	ReceiverSearch product(UUID requester, TransportCargo cargo, VesselTopology.Edge edge, Leg leg)
	{
		VesselTopology.Component component = this.topology.component(edge);
		if (component == null)
			return new ReceiverSearch(Optional.empty(), true);
		if (blocked(component, cargo.resource()).contains(new VesselTopology.Directed(leg)))
			return ReceiverSearch.NONE;
		SearchKind kind = leg.forward() ? SearchKind.FORWARD_PRODUCT : SearchKind.REVERSE_PRODUCT;
		return choose(new SearchKey(requester, kind), component, source(cargo), edge.at(leg.forward()), cargo.resource(),
				Set.of(new VesselTopology.Directed(leg.vessel(), true), new VesselTopology.Directed(leg.vessel(), false)), true);
	}

	void finishProducts(UUID requester)
	{
		this.searches.remove(new SearchKey(requester, SearchKind.FORWARD_PRODUCT));
		this.searches.remove(new SearchKey(requester, SearchKind.REVERSE_PRODUCT));
	}

	@Nullable
	private static BlockTransportEndpoint source(TransportCargo cargo)
	{
		return cargo.origin().endpoint().filter(BlockTransportEndpoint.class :: isInstance).
				map(BlockTransportEndpoint.class :: cast).orElse(null);
	}

	private ReceiverSearch choose(SearchKey key, VesselTopology.Component component, @Nullable BlockTransportEndpoint source,
										  VesselTopology.Vertex from, TransportResource resource, Set<VesselTopology.Directed> visited,
										  boolean whole)
	{
		Candidates group = this.componentRequests.computeIfAbsent(component, this :: requestsIn);
		SearchProgress progress = this.searches.remove(key);
		if (progress != null && (!progress.from().equals(from) || !progress.matches(group, resource, source, visited)))
			progress = null;
		List<ReceptorObject> candidates = progress == null ? group.ordered : progress.order();
		int offset = progress == null ? 0 : progress.offset();
		int unresolved = progress == null ? -1 : progress.unresolved();
		int end = Math.min(candidates.size(), offset + CANDIDATE_BUDGET);
		TargetChoice best = null;
		for (int index = offset; index < end; index++)
		{
			ReceptorObject receptor = candidates.get(index);
			if (this.data.pausedReceptors.contains(receptor.id()))
				continue;
			ReceptorSettings settings = receptor.configuration().settings();
			BlockTransportEndpoint endpoint = settings.recipient().orElse(null);
			if (endpoint == null || source != null && source.sameFace(endpoint) ||
					!settings.sources().isEmpty() && (source == null || !settings.sources().contains(source)) || !belongs(endpoint, component) ||
					!endpoint.resourceTypes().contains(resource.type()) || !settings.matches(this.level, resource))
				continue;
			int room = Math.min(capacity(endpoint, resource), demand(receptor, endpoint, predicate(receptor)));
			if (room <= 0 || whole && room < resource.amount())
				continue;
			Set<VesselTopology.Directed> blocked = new HashSet<>(visited);
			blocked.addAll(blocked(component, resource.withAmount(room)));
			VesselTopology.End terminal = this.topology.terminal(endpoint).orElseThrow();
			Set<VesselTopology.Directed> exclusions = Set.copyOf(blocked);
			Optional<List<PeristalticMedium.Leg>> route = this.topology.route(from, terminal, exclusions);
			if (route.isEmpty())
			{
				if (unresolved < 0 && this.topology.routePending(from, terminal, exclusions))
					unresolved = index;
				continue;
			}
			if (key.kind().product() && route.get().size() >= VesselTopology.MAX_ROUTE_EDGES)
				continue;
			ReceptorPlanner.TargetChoice candidate = new TargetChoice(receptor, endpoint, route.get(), room, length(route.get()));
			if (best == null || compare(candidate, best) < 0)
				best = candidate;
		}
		if (best != null)
			return new ReceiverSearch(Optional.of(best), false);
		boolean complete = end == candidates.size() && unresolved < 0;
		// Keep an exhausted multi-page direction until the opposite direction finishes too.
		if (complete && (!key.kind().product() || progress == null))
			return ReceiverSearch.NONE;

		// Finish scanning later candidates even when an earlier path is still being built.
		boolean restart = !complete && end == candidates.size();
		long now = this.level.getGameTime();
		if (this.searches.size() >= SEARCH_LIMIT)
		{
			// Keep active passes even if more requesters arrive than there are slots.
			if (!expiredSearch(now))
				return new ReceiverSearch(Optional.empty(), true);
			this.searches.pollFirstEntry();
		}
		this.searches.put(key, new SearchProgress(from, group, progress == null ? group.snapshot() : candidates, resource,
				source, Set.copyOf(visited), restart ? unresolved : end, restart ? -1 : unresolved, now));
		return complete ? ReceiverSearch.NONE : new ReceiverSearch(Optional.empty(), true);
	}

	private int compare(TargetChoice first, TargetChoice second)
	{
		int priority = Integer.compare(second.receptor.configuration().settings().priority(), first.receptor.configuration().settings().priority());
		if (priority != 0)
			return priority;
		int room = Integer.compare(second.room, first.room);
		if (room != 0)
			return room;
		int fairness = Long.compare(this.served.getOrDefault(first.receptor.id(), 0L), this.served.getOrDefault(second.receptor.id(), 0L));
		return fairness == 0 ? Double.compare(first.cost, second.cost) : fairness;
	}

	private Candidates requestsIn(VesselTopology.Component component)
	{
		List<ReceptorObject> mounted = new ArrayList<>();
		for (UUID vessel : component.edges)
			mounted.addAll(this.requestsByVessel.getOrDefault(vessel, Map.of()).values());
		mounted.sort(Comparator.comparingInt((ReceptorObject object) -> object.configuration().settings().priority()).
				reversed().thenComparing(ReceptorObject :: id));
		return new Candidates(mounted);
	}

	private double length(List<Leg> route)
	{
		double length = 0;
		for (Leg leg : route)
		{
			VesselTopology.Edge edge = this.topology.edge(leg.vessel());
			if (edge != null)
				length += edge.vessel().path().length();
		}
		return length;
	}

	Set<VesselTopology.Directed> blocked(VesselTopology.Component component, TransportResource resource)
	{
		HashSet<VesselTopology.Directed> blocked = new HashSet<VesselTopology.Directed>();
		List<ReceptorPlanner.Restriction> active = this.componentRestrictions.computeIfAbsent(component, this :: restrictionsIn);
		for (ReceptorPlanner.Restriction restriction : active)
		{
			Attachments.Along anchor = restriction.object.anchor();
			VesselTopology.Edge edge = this.topology.edge(anchor.object());
			if (edge == null || edge.vessel().geometryVersion() != anchor.geometryVersion())
				continue;
			if (!restriction.passage.allows(this.level, resource, true))
				blocked.add(new VesselTopology.Directed(anchor.object(), true));
			if (!restriction.passage.allows(this.level, resource, false))
				blocked.add(new VesselTopology.Directed(anchor.object(), false));
		}
		return Set.copyOf(blocked);
	}

	private List<Restriction> restrictionsIn(VesselTopology.Component component)
	{
		List<Restriction> result = new ArrayList<>();
		for (UUID vessel : component.edges)
		{
			NavigableMap<Double, Map<UUID, ReceptorPlanner.Restriction>> mounted = this.byVessel.get(vessel);
			if (mounted != null)
				for (Map<UUID, ReceptorPlanner.Restriction> at : mounted.values())
					result.addAll(at.values());
		}
		return result;
	}

	record PassageCheck(boolean pending, OptionalDouble rejected)
	{
		private static final PassageCheck CLEAR = new PassageCheck(false, OptionalDouble.empty());
		private static final PassageCheck PENDING = new PassageCheck(true, OptionalDouble.empty());
	}

	private record PassageCursor(Leg leg, VesselObject vessel, double from, double to, TransportResource resource,
								 Iterator<Restriction> remaining)
	{
	}

	PassageCheck passage(TransportCargo cargo, Leg leg, VesselObject vessel, double from, double to)
	{
		PassageCursor cursor = this.passages.remove(cargo.id());
		NavigableMap<Double, Map<UUID, Restriction>> indexed = this.byVessel.get(leg.vessel());
		if (indexed == null || from >= to)
			return PassageCheck.CLEAR;
		double length = vessel.path().length();
		if (cursor == null || !cursor.leg().equals(leg) || cursor.vessel() != vessel || cursor.from() != from ||
				cursor.to() != to || cursor.resource() != cargo.resource())
		{
			NavigableMap<Double, Map<UUID, Restriction>> section = leg.forward() ?
					indexed.subMap(from, from == 0, to, true) :
					indexed.subMap(length - to, true, length - from, from == 0).descendingMap();
			if (section.isEmpty())
				return PassageCheck.CLEAR;
			Iterator<Restriction> remaining = section.values().stream().flatMap(slice -> slice.values().stream()).iterator();
			cursor = new PassageCursor(leg, vessel, from, to, cargo.resource(), remaining);
		}
		for (int checked = 0; cursor.remaining().hasNext(); checked++)
		{
			if (checked == PASSAGE_LIMIT)
			{
				this.passages.put(cargo.id(), cursor);
				return PassageCheck.PENDING;
			}
			Restriction restriction = cursor.remaining().next();
			Attachments.Along anchor = restriction.object.anchor();
			if (anchor.geometryVersion() == vessel.geometryVersion() && !restriction.passage.allows(this.level, cargo.resource(), leg.forward()))
				return new PassageCheck(false, OptionalDouble.of(leg.forward() ? anchor.distance() : length - anchor.distance()));
		}
		return PassageCheck.CLEAR;
	}

	record ReceiverSearch(Optional<TargetChoice> target, boolean pending)
	{
		static final ReceiverSearch NONE = new ReceiverSearch(Optional.empty(), false);
	}

	record TargetChoice(ReceptorObject receptor, BlockTransportEndpoint endpoint, List<Leg> legs, int room, double cost)
	{
	}

	private record SourceChoice(BlockTransportEndpoint source, int amount, double cost)
	{
	}

	private record Restriction(ReceptorObject object, ReceptorMode.Passage passage)
	{
	}
}
