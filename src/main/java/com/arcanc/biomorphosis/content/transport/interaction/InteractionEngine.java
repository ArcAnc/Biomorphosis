/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant.Key;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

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
			thenComparing(actor -> InteractionTypes.PARTICIPANTS.getKey(actor.key().type()));
	private final Map<Encounter, Track> tracks = new LinkedHashMap<>();
	private @Nullable InteractionCatalog lastCatalog;

	/** The host must validate live ownership and placement and commit the draft atomically for its own resources. */
	public interface Host
	{
		default VesselWall wall(UUID space)
		{
			return VesselWall.OPEN;
		}

		boolean valid(InteractionParticipant participant);

		boolean commit(InteractionExecutionPlan plan);
	}

	public interface ExposureHost extends Host
	{
		Optional<TransportCargo> current(UUID id);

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
			this.lastCatalog = catalog;
		}
		var previous = new LinkedHashMap<>(this.tracks);
		this.tracks.clear();
		List<Pending> pending = new ArrayList<>();
		Set<Pair> matched = new HashSet<>();
		for (int index = 0; index < Math.min(MAX_SAMPLES, samples.size()); index++)
		{
			var contact = samples.get(index);
			var candidates = contact.participants().stream().sorted(ACTOR_ORDER).toList();
			var wall = contact.exchange().external() ? host.wall(contact.space()) : VesselWall.CLOSED;
			for (var entry : catalog.candidates(contact, MAX_RECIPES_PER_CONTACT, wall))
			{
				if (this.tracks.size() >= MAX_TRACKED)
					break;
				for (var binding : bind(entry.reaction(), candidates))
				{
					if (this.tracks.size() >= MAX_TRACKED)
						break;
					if (!entry.permitsBinding(wall, contact.space(), binding))
						continue;
					var encounter = new Encounter(entry.id(), contact.space(), binding.values().stream().sorted(ACTOR_ORDER).
							map(InteractionParticipant :: key).toList());
					if (this.tracks.containsKey(encounter))
						continue;
					var prior = previous.remove(encounter);
					var track = new Track(entry, contact, binding, prior == null ? time : prior.start(), prior == null ? -1 : prior.lastApplied());
					this.tracks.put(encounter, track);
					long elapsed = time - track.start();
					if (!entry.reaction().conditions().stream().allMatch(condition -> condition.test(contact, binding, elapsed)))
						continue;
					long duration = entry.reaction().trigger() instanceof InteractionBehaviors.Accumulated trigger ?
							accumulate(host, track, trigger, time) : elapsed;
					if (entry.reaction().reserveContact())
						matchedPairs(binding, matched);
					if (entry.reaction().trigger().fires(new InteractionTrigger.Timing(duration, track.lastApplied(), prior == null || track.lastApplied() < 0, false)))
						pending.add(new Pending(encounter, track, false));
				}
			}
		}
		previous.forEach((key, track) ->
		{
			long duration = time - track.start();
			var reaction = track.entry().reaction();
			if (!reaction.trigger().fires(new InteractionTrigger.Timing(duration, track.lastApplied(), false, true)))
				return;
			var wall = track.contact().exchange().external() ? host.wall(key.space()) : VesselWall.CLOSED;
			if (track.entry().permitted(wall) && track.entry().permitsBinding(wall, key.space(), track.roles()) &&
					reaction.conditions().stream().allMatch(condition -> condition.test(track.contact(), track.roles(), duration)))
				pending.add(new Pending(key, track, true));
		});
		pending.sort(Comparator.comparing((Pending candidate) -> candidate.track().entry(), InteractionCatalog.ORDER).
				thenComparing(candidate -> candidate.key().space()).
				thenComparing((first, second) -> compareRoles(first.key().roles(), second.key().roles())));
		Set<Key> changed = new HashSet<>();
		int attempts = 0;
		for (var candidate : pending)
		{
			var track = candidate.track();
			if (attempts >= MAX_COMMITS)
				break;
			if (track.roles().values().stream().anyMatch(actor -> changed.contains(actor.key()) || !host.valid(actor)))
				continue;
			attempts++;
			var reaction = track.entry().reaction();
			var plan = new InteractionExecutionPlan(level, track.contact(), track.roles(), reaction.result(), reaction.routing());
			try
			{
				if (!reaction.effects().stream().allMatch(effect -> effect.plan(plan)))
					continue;
				// Count each block of a multi-block cut against the reaction budget.
				int extra = plan.commitCost() - 1;
				if (attempts + extra > MAX_COMMITS)
					continue;
				attempts += extra;
				if (!host.commit(plan))
					continue;
				if (reaction.trigger() instanceof InteractionBehaviors.Accumulated trigger && host instanceof ExposureHost storage)
				{
					var id = track.roles().get(trigger.participant()).key().id();
					if (storage.current(id).flatMap(cargo -> cargo.exposure(track.entry().id())).isPresent())
						storage.recordExposure(id, new TransportCargo.Exposure(track.entry().id(), 0, time));
				}
				if (!reaction.reserveContact())
					matchedPairs(track.roles(), matched);
				changed.addAll(plan.changes().keySet());
				plan.impacts().forEach(impact -> changed.add(impact.participant().key()));
				if (!candidate.ending())
					this.tracks.put(candidate.key(), track.applied(time - track.start()));
			}
			catch (RuntimeException error)
			{
				Database.LOGGER.error("Could not apply transport reaction {} at {}", track.entry().id(), track.contact().location(), error);
			}
		}
		return Set.copyOf(matched);
	}

	private static long accumulate(Host host, Track track, InteractionBehaviors.Accumulated trigger, long time)
	{
		if (!(host instanceof ExposureHost storage) || !track.roles().values().stream().allMatch(host :: valid))
			return 0;
		var id = track.roles().get(trigger.participant()).key().id();
		var sample = storage.current(id).filter(cargo -> !cargo.returning()).
				flatMap(cargo -> cargo.sampleExposure(track.entry().id(), time, trigger.ticks(), trigger.decay()));
		if (sample.isEmpty())
			return 0;
		storage.recordExposure(id, sample.get());
		return (long)sample.get().stored();
	}

	private static void matchedPairs(Map<String, InteractionParticipant> binding, Set<Pair> matched)
	{
		var ids = binding.values().stream().filter(InteractionParticipant.Cargo.class :: isInstance).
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

	private static List<Map<String, InteractionParticipant>> bind(InteractionReaction reaction, List<InteractionParticipant> candidates)
	{
		List<Map<String, InteractionParticipant>> matches = new ArrayList<>();
		bind(reaction.participants(), candidates, 0, new boolean[candidates.size()], new LinkedHashMap<>(), new Budget(), matches);
		return matches;
	}

	private static void bind(List<InteractionReaction.Role> roles, List<InteractionParticipant> actors, int index, boolean[] taken,
							 Map<String, InteractionParticipant> binding, Budget budget, List<Map<String, InteractionParticipant>> matches)
	{
		if (index == roles.size())
		{
			matches.add(Map.copyOf(binding));
			return;
		}
		var role = roles.get(index);
		for (int candidate = 0; candidate < actors.size() && budget.remaining > 0 && matches.size() < MAX_BINDINGS; candidate++)
		{
			budget.remaining--;
			if (taken[candidate] || !role.matches(actors.get(candidate)))
				continue;
			taken[candidate] = true;
			binding.put(role.name(), actors.get(candidate));
			bind(roles, actors, index + 1, taken, binding, budget, matches);
			taken[candidate] = false;
			binding.remove(role.name());
		}
	}

	public static InteractionExecutionPlan mergePlan(ServerLevel level, InteractionContact contact, InteractionParticipant.Cargo first, InteractionParticipant.Cargo second)
	{
		var plan = new InteractionExecutionPlan(level, contact, Map.of(), InteractionRouting.Target.DEFAULT, InteractionBehaviors.DominantFlow.INSTANCE);
		plan.merge(first, second);
		return plan;
	}

	private record Encounter(ResourceLocation reaction, UUID space, List<Key> roles)
	{
	}

	private record Track(InteractionCatalog.Entry entry, InteractionContact contact, Map<String, InteractionParticipant> roles,
						 long start, long lastApplied)
	{
		Track applied(long duration)
		{
			return new Track(this.entry, this.contact, this.roles, this.start, duration);
		}
	}

	private record Pending(Encounter key, Track track, boolean ending)
	{
	}

	private static final class Budget
	{
		private int remaining = MAX_BINDING_STEPS;
	}
}
