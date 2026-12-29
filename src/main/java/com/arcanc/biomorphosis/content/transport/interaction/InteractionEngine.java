/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant.Key;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Server-side matching and contact clocks. Instantiate once per loaded dimension or medium. */
public final class InteractionEngine
{
	private static final int MAX_SAMPLES = 256;
	private static final int MAX_TRACKED = 2048;
	private static final int MAX_RECIPES_PER_CONTACT = 32;
	private static final int MAX_BINDING_STEPS = 128;
	private static final int MAX_BINDINGS = 4;
	private static final int MAX_COMMITS = 64;
	private static final Comparator<InteractionParticipant> ACTOR_ORDER = Comparator.
			comparing((InteractionParticipant actor) -> actor.key().id()).
			thenComparing(actor -> InteractionTypeReg.PARTICIPANTS.getKey(actor.key().type()));
	private final Map<Encounter, Track> tracks = new LinkedHashMap<>();
	private @Nullable InteractionCatalog lastCatalog;
	private final ArrayDeque<Search> searches = new ArrayDeque<>();
	private final Map<Encounter, Pending> retries = new LinkedHashMap<>();
	private final Set<Encounter> partial = new HashSet<>();
	private final Set<UUID> held = new HashSet<>();

	public boolean deferred(UUID id)
	{
		return this.held.contains(id);
	}

	public int capacity()
	{
		return MAX_TRACKED - this.searches.size();
	}

	private void hold(InteractionContact contact)
	{
		for (InteractionParticipant actor : contact.participants())
			if (actor instanceof InteractionParticipant.Cargo || actor instanceof InteractionParticipant.ShellView)
				this.held.add(actor.key().id());
	}

	/** The host must validate live ownership and placement and commit the draft atomically for its own resources. */
	public interface Host
	{
		default VesselWall wall(UUID space)
		{
			return VesselWall.OPEN;
		}

		/** A partial sweep cannot confirm separation. */
		default boolean complete(UUID id)
		{
			return true;
		}

		boolean valid(InteractionParticipant participant);

		boolean commit(InteractionExecutionPlan plan);
	}

	public interface ExposureHost extends Host
	{
		Optional<TransportCargo> current(UUID id);

		default boolean removed(UUID id)
		{
			return current(id).isEmpty();
		}

		void recordExposure(UUID id, TransportCargo.Exposure exposure);
	}

	public record Pair(UUID first, UUID second)
	{
		public Pair
		{
			if (first.compareTo(second) > 0)
			{
				UUID previous = first;
				first = second;
				second = previous;
			}
		}
	}

	/** Prepare one explicitly enabled physical contact without recording an ongoing encounter. */
	public static Optional<InteractionExecutionPlan> impact(ServerLevel level, InteractionContact contact, double speed)
	{
		InteractionCatalog catalog = InteractionCatalog.get(level);
		InteractionCatalog.Candidates candidates = catalog.candidates(contact);
		int recipes = 0;
		for (int scan = 0; scan < MAX_RECIPES_PER_CONTACT * 8 && candidates.hasNext() && recipes < MAX_RECIPES_PER_CONTACT; scan++)
		{
			InteractionCatalog.Entry entry = candidates.next(contact, VesselWall.OPEN);
			if (entry == null)
				continue;
			recipes++;
			InteractionReaction reaction = entry.reaction();
			InteractionReaction.ImpactRule rule = reaction.impact().orElse(null);
			if (rule == null || speed < rule.minimumSpeed())
				continue;
			for (Map<String, InteractionParticipant> roles : new Bindings().page(reaction, contact.participants()))
			{
				if (!reaction.conditions().stream().allMatch(condition -> condition.test(contact, roles, 0)))
					continue;
				InteractionExecutionPlan plan = new InteractionExecutionPlan(level, contact, roles, reaction.result(), reaction.routing());
				if (reaction.effects().getFirst().plan(plan))
					return Optional.of(plan);
			}
		}
		return Optional.empty();
	}

	public Set<Pair> process(ServerLevel level, List<InteractionContact> samples, Host host)
	{
		return process(InteractionCatalog.get(level), level, samples, host);
	}

	public Set<Pair> process(InteractionCatalog catalog, ServerLevel level, List<InteractionContact> samples, Host host)
	{
		long time = level.getGameTime();
		if (catalog != this.lastCatalog)
		{
			this.tracks.clear();
			this.partial.clear();
			this.searches.clear();
			this.retries.clear();
			this.lastCatalog = catalog;
		}
		this.held.clear();
		Set<Key> observed = new HashSet<>();
		Set<Encounter> seen = new HashSet<>();
		List<Pending> pending = new ArrayList<>();
		Set<Pair> matched = new HashSet<>();
		for (InteractionContact contact : samples)
		{
			if (capacity() == 0)
				break;
			this.searches.addLast(new Search(contact));
		}
		// A deferred separation no longer has a live track, but still occupies its slot.
		int available = MAX_TRACKED - this.tracks.size();
		for (Pending candidate : this.retries.values())
			if (candidate.ending())
				available--;
		int count = Math.min(MAX_SAMPLES, this.searches.size());
		for (int index = 0; index < count; index++)
		{
			Search search = this.searches.removeFirst();
			InteractionContact contact = search.contact;
			if (!contact.location().isAvailable(level))
				continue;
			VesselWall wall = contact.exchange().external() ? host.wall(contact.space()) : VesselWall.CLOSED;
			if (search.candidates == null)
				search.candidates = catalog.candidates(contact);
			int recipes = 0;
			int scanned = 0;
			while (recipes < MAX_RECIPES_PER_CONTACT && scanned++ < MAX_RECIPES_PER_CONTACT * 8)
			{
				if (search.entry == null)
				{
					if (!search.candidates.hasNext())
						break;
					search.entry = search.candidates.next(contact, wall);
					if (search.entry == null)
						continue;
				}
				recipes++;
				InteractionCatalog.Entry entry = search.entry;
				InteractionReaction reaction = entry.reaction();
				InteractionReaction.ImpactRule rule = reaction.impact().orElse(null);
				if (!entry.permitted(wall) || rule != null && (rule.only() || rule.vesselContact() &&
						contact.medium() != TransportReg.PERISTALTIC.get()))
				{
					search.advance();
					continue;
				}
				if (search.page.isEmpty())
					search.page.addAll(search.cursor.page(reaction, search.actors));
				while (!search.page.isEmpty())
				{
					Map<String, InteractionParticipant> binding = search.page.getFirst();
					Encounter encounter = new Encounter(entry.id(), contact.space(), binding.values().stream().sorted(ACTOR_ORDER).
							map(InteractionParticipant :: key).toList());
					Track prior = this.tracks.get(encounter);
					if (prior == null && available <= 0)
						break;
					search.page.removeFirst();
					if (!entry.permitsBinding(wall, contact.space(), binding) || seen.contains(encounter) ||
							!binding.values().stream().allMatch(host :: valid))
						continue;
					if (prior == null)
						available--;
					seen.add(encounter);
					long elapsed = prior == null ? 0 : prior.duration() + (prior.observed() < time ? 1 : 0);
					Track track = new Track(entry, contact, binding, time, elapsed, prior == null ? -1 : prior.lastApplied());
					this.tracks.put(encounter, track);
					if (!reaction.conditions().stream().allMatch(condition -> condition.test(contact, binding, elapsed)))
						continue;
					long duration = reaction.trigger() instanceof InteractionBehaviors.Accumulated trigger ?
							accumulate(host, track, trigger, time) : elapsed;
					if (reaction.reserveContact())
						matchedPairs(binding, matched);
					if (!this.retries.containsKey(encounter) &&
							reaction.trigger().fires(new InteractionTrigger.Timing(duration, track.lastApplied(), track.lastApplied() < 0, false)))
						pending.add(new Pending(encounter, track, false));
				}
				if (!search.page.isEmpty() || !search.cursor.done())
					break;
				search.advance();
			}
			if (search.entry != null || search.candidates.hasNext())
				this.searches.addLast(search);
			else
				contact.participants().forEach(actor -> observed.add(actor.key()));
		}
		for (Search search : this.searches)
			hold(search.contact);
		this.tracks.entrySet().removeIf(item ->
		{
			Encounter key = item.getKey();
			Track track = item.getValue();
			boolean sampled = false;
			boolean complete = true;
			for (InteractionParticipant actor : track.roles().values())
				if (actor instanceof InteractionParticipant.Cargo || actor instanceof InteractionParticipant.ShellView)
				{
					UUID id = actor.key().id();
					if (host instanceof ExposureHost storage && storage.removed(id))
					{
						this.partial.remove(key);
						return true;
					}
					complete &= !deferred(id) && host.complete(id);
					sampled |= observed.contains(actor.key());
				}
			if (!complete)
			{
				if (seen.contains(key))
					this.partial.add(key);
				return false;
			}
			if (!sampled || this.partial.remove(key) || seen.contains(key) || this.retries.containsKey(key))
				return false;
			long duration = track.duration();
			InteractionReaction reaction = track.entry().reaction();
			VesselWall wall = track.contact().exchange().external() ? host.wall(key.space()) : VesselWall.CLOSED;
			if (reaction.trigger().fires(new InteractionTrigger.Timing(duration, track.lastApplied(), false, true)) &&
					track.entry().permitted(wall) && track.entry().permitsBinding(wall, key.space(), track.roles()) &&
					reaction.conditions().stream().allMatch(condition -> condition.test(track.contact(), track.roles(), duration)))
				pending.add(new Pending(key, track.ending(host), true));
			return true;
		});
		pending.sort(Comparator.comparing((Pending candidate) -> candidate.track().entry(), InteractionCatalog.ORDER).
				thenComparing(candidate -> candidate.key().space()).
				thenComparing((first, second) -> compareRoles(first.key().roles(), second.key().roles())));
		pending.addAll(0, this.retries.values());
		this.retries.clear();
		Set<Key> changed = new HashSet<>();
		int attempts = 0;
		for (InteractionEngine.Pending candidate : pending)
		{
			InteractionEngine.Track track = candidate.track();
			VesselWall wall = track.contact().exchange().external() ? host.wall(candidate.key().space()) : VesselWall.CLOSED;
			if (!track.contact().location().isAvailable(level) || !track.entry().permitted(wall) ||
					!track.entry().permitsBinding(wall, candidate.key().space(), track.roles()))
				continue;
			if (track.roles().values().stream().anyMatch(actor -> changed.contains(actor.key()) || !host.valid(actor)))
				continue;
			if (attempts >= MAX_COMMITS)
			{
				retry(candidate);
				continue;
			}
			attempts++;
			InteractionReaction reaction = track.entry().reaction();
			InteractionExecutionPlan plan = new InteractionExecutionPlan(level, track.contact(), track.roles(), reaction.result(), reaction.routing());
			try
			{
				if (!reaction.effects().stream().allMatch(effect -> effect.plan(plan)))
					continue;
				// Count each block of a multi-block cut against the reaction budget.
				int extra = plan.commitCost() - 1;
				if (attempts + extra > MAX_COMMITS)
				{
					retry(candidate);
					continue;
				}
				attempts += extra;
				if (!host.commit(plan))
					continue;
				if (reaction.trigger() instanceof InteractionBehaviors.Accumulated trigger && host instanceof ExposureHost storage)
				{
					UUID id = track.roles().get(trigger.participant()).key().id();
					if (storage.current(id).flatMap(cargo -> cargo.exposure(track.entry().id())).isPresent())
						storage.recordExposure(id, new TransportCargo.Exposure(track.entry().id(), 0, time));
				}
				if (!reaction.reserveContact())
					matchedPairs(track.roles(), matched);
				changed.addAll(plan.changes().keySet());
				plan.impacts().forEach(impact -> changed.add(impact.participant().key()));
				if (!candidate.ending())
					this.tracks.computeIfPresent(candidate.key(), (key, current) -> current.applied());
			}
			catch (RuntimeException error)
			{
				Database.LOGGER.error("Could not apply transport reaction {} at {}", track.entry().id(), track.contact().location(), error);
			}
		}
		return Set.copyOf(matched);
	}

	private void retry(Pending candidate)
	{
		this.retries.put(candidate.key(), candidate);
		hold(candidate.track().contact());
	}

	private static long accumulate(Host host, Track track, InteractionBehaviors.Accumulated trigger, long time)
	{
		if (!(host instanceof ExposureHost storage) || !track.roles().values().stream().allMatch(host :: valid))
			return 0;
		UUID id = track.roles().get(trigger.participant()).key().id();
		Optional<TransportCargo.Exposure> sample = storage.current(id).filter(cargo -> !cargo.returning()).
				flatMap(cargo -> cargo.sampleExposure(track.entry().id(), time, trigger.ticks(), trigger.decay()));
		if (sample.isEmpty())
			return 0;
		storage.recordExposure(id, sample.get());
		return (long)sample.get().stored();
	}

	private static void matchedPairs(Map<String, InteractionParticipant> binding, Set<Pair> matched)
	{
		List<UUID> ids = binding.values().stream().filter(InteractionParticipant.Cargo.class :: isInstance).
				map(actor -> actor.key().id()).toList();
		for (int first = 0; first < ids.size(); first++)
			for (int second = first + 1; second < ids.size(); second++)
				matched.add(new Pair(ids.get(first), ids.get(second)));
	}

	private static int compareRoles(List<Key> first, List<Key> second)
	{
		for (int index = 0; index < Math.min(first.size(), second.size()); index++)
		{
			int difference = first.get(index).id().compareTo(second.get(index).id());
			if (difference != 0)
				return difference;
		}
		return Integer.compare(first.size(), second.size());
	}

	private static final class Search
	{
		private final InteractionContact contact;
		private final List<InteractionParticipant> actors;
		private final ArrayDeque<Map<String, InteractionParticipant>> page = new ArrayDeque<>();
		private @Nullable InteractionCatalog.Candidates candidates;
		private @Nullable InteractionCatalog.Entry entry;
		private Bindings cursor = new Bindings();

		private Search(InteractionContact contact)
		{
			this.contact = contact;
			this.actors = contact.participants().stream().sorted(ACTOR_ORDER).toList();
		}

		private void advance()
		{
			this.entry = null;
			this.cursor = new Bindings();
		}
	}

	/** Iterative depth-first search. Each depth retains its next untested actor. */
	private static final class Bindings
	{
		private final int[] next = new int[InteractionContact.MAX_PARTICIPANTS];
		private int depth;

		private boolean done()
		{
			return this.depth < 0;
		}

		private List<Map<String, InteractionParticipant>> page(InteractionReaction reaction, List<InteractionParticipant> actors)
		{
			List<Map<String, InteractionParticipant>> matches = new ArrayList<>();
			List<InteractionReaction.Role> roles = reaction.participants();
			int steps = 0;
			while (!done())
			{
				if (this.next[this.depth] == actors.size())
				{
					this.next[this.depth--] = 0;
					continue;
				}
				if (steps++ >= MAX_BINDING_STEPS)
					break;
				int index = this.next[this.depth]++;
				boolean taken = false;
				for (int i = 0; i < this.depth; i++)
					taken |= this.next[i] == index + 1;
				if (taken || !roles.get(this.depth).matches(actors.get(index)))
					continue;
				if (this.depth + 1 < roles.size())
				{
					this.depth++;
					continue;
				}
				// Exhaust trailing misses without suspending a complete page of exactly four matches.
				if (matches.size() == MAX_BINDINGS)
				{
					this.next[this.depth]--;
					break;
				}
				Map<String, InteractionParticipant> binding = new LinkedHashMap<>();
				for (int i = 0; i < roles.size(); i++)
					binding.put(roles.get(i).name(), actors.get(this.next[i] - 1));
				matches.add(Map.copyOf(binding));
			}
			return matches;
		}
	}

	public static InteractionExecutionPlan mergePlan(ServerLevel level, InteractionContact contact, InteractionParticipant.Cargo first, InteractionParticipant.Cargo second)
	{
		InteractionExecutionPlan plan = new InteractionExecutionPlan(level, contact, Map.of(), InteractionRouting.Target.DEFAULT, InteractionBehaviors.DominantFlow.INSTANCE);
		plan.merge(first, second);
		return plan;
	}

	private record Encounter(ResourceLocation reaction, UUID space, List<Key> roles)
	{
	}

	private record Track(InteractionCatalog.Entry entry, InteractionContact contact, Map<String, InteractionParticipant> roles,
						 long observed, long duration, long lastApplied)
	{
		/** Separation uses the last contact point and the current cargo, never an old route. */
		Track ending(Host host)
		{
			if (!(host instanceof ExposureHost storage))
				return this;
			Map<String, InteractionParticipant> refreshed = new LinkedHashMap<>(this.roles);
			refreshed.replaceAll((role, actor) ->
			{
				if (actor instanceof InteractionParticipant.Cargo view)
				{
					TransportCargo cargo = storage.current(view.key().id()).orElse(null);
					if (cargo != null && cargo.resource() == view.cargo().resource() && cargo.recipient().equals(view.cargo().recipient()))
						return new InteractionParticipant.Cargo(cargo, view.velocity(), view.volume());
				}
				return actor;
			});
			return new Track(this.entry, this.contact, Map.copyOf(refreshed), this.observed, this.duration, this.lastApplied);
		}

		Track applied()
		{
			return new Track(this.entry, this.contact, this.roles, this.observed, this.duration, this.duration);
		}
	}

	private record Pending(Encounter key, Track track, boolean ending)
	{
	}
}
