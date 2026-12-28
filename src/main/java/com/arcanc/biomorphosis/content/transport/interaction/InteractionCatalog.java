/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.DatapackDefinitions;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class InteractionCatalog
{
	private static final int MAX_DEFINITIONS = 2048;
	private static final Map<ResourceManager, InteractionCatalog> CATALOGS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final InteractionCatalog EMPTY = new InteractionCatalog(Map.of(), Map.of());
	static final Comparator<Entry> ORDER = Comparator.comparingInt((Entry entry) -> entry.reaction().priority()).reversed().
			thenComparing(Entry :: id);
	private final List<ResourceLocation> wallGroups;
	private final Map<InteractionParticipant.Type, Set<ResourceLocation>> groupsByType = new HashMap<>();
	private final Map<ResourceLocation, InteractionReaction> definitions;
	private final Map<InteractionParticipant.Type, List<Entry>> byType;
	private final Map<ResourceLocation, List<Entry>> byVariant = new HashMap<>();

	private InteractionCatalog(Map<ResourceLocation, InteractionReaction> definitions, Map<ResourceLocation, List<ResourceLocation>> groups)
	{
		Map<ResourceLocation, ResourceLocation> membership = new HashMap<>();
		groups.forEach((group, ids) ->
		{
			for (ResourceLocation id : ids)
				if (definitions.containsKey(id) && membership.putIfAbsent(id, group) != null)
					throw new IllegalArgumentException("Duplicate wall group assignment for " + id);
		});
		this.wallGroups = membership.values().stream().distinct().sorted().toList();
		this.definitions = Map.copyOf(definitions);
		Map<InteractionParticipant.Type, List<Entry>> indexed = new HashMap<>();
		definitions.forEach((id, definition) ->
		{
			InteractionCatalog.Entry entry = new Entry(id, definition, membership.get(id), definition.participants().stream().
					anyMatch(role -> role.type() != InteractionTypes.CARGO.get() && role.type() != InteractionTypes.WORLD_OBJECT.get()));
			Optional<ResourceLocation> variant = exactVariant(definition);
			if (variant.isPresent())
				this.byVariant.computeIfAbsent(variant.get(), ignored -> new ArrayList<>()).add(entry);
			// Keep discovery of all participant types, but scan each fallback definition just once.
			for (InteractionReaction.Role role : definition.participants())
			{
				indexed.computeIfAbsent(role.type(), ignored -> new ArrayList<>());
				if (entry.group() != null)
					this.groupsByType.computeIfAbsent(role.type(), ignored -> new HashSet<>()).add(entry.group());
			}
			if (variant.isEmpty())
				indexed.get(definition.participants().getFirst().type()).add(entry);
		});
		indexed.replaceAll((type, entries) -> entries.stream().sorted(ORDER).toList());
		this.byVariant.values().forEach(entries -> entries.sort(ORDER));
		this.byType = Map.copyOf(indexed);
	}

	// One exact role is a necessary condition. Binding still checks all roles and components.
	private static Optional<ResourceLocation> exactVariant(InteractionReaction reaction)
	{
		for (InteractionReaction.Role role : reaction.participants())
			if (role.predicate().orElse(null) instanceof InteractionPredicate.Resource resource)
			{
				if (resource.predicate() instanceof ResourcePredicates.ItemMatch item)
					return Optional.of(BuiltInRegistries.ITEM.getKey(item.item().value()));
				if (resource.predicate() instanceof ResourcePredicates.FluidMatch fluid)
					return Optional.of(BuiltInRegistries.FLUID.getKey(fluid.fluid().value()));
			}
		return Optional.empty();
	}

	public static InteractionCatalog get(ServerLevel level)
	{
		return CATALOGS.getOrDefault(level.getServer().getResourceManager(), EMPTY);
	}

	public Optional<InteractionReaction> get(ResourceLocation id)
	{
		return Optional.ofNullable(this.definitions.get(id));
	}

	public boolean containsParticipantType(InteractionParticipant.Type type)
	{
		return this.byType.containsKey(type);
	}

	public boolean samplesExternal(InteractionParticipant.Type type, VesselWall wall)
	{
		if (wall.mode() == VesselWall.Mode.OPEN)
			return containsParticipantType(type);
		return wall.external() && !Collections.disjoint(this.groupsByType.getOrDefault(type, Set.of()), wall.groups());
	}

	public List<ResourceLocation> wallGroups()
	{
		return this.wallGroups;
	}

	List<Entry> candidates(InteractionContact contact, int limit, VesselWall wall)
	{
		Map<InteractionParticipant.Type, Integer> counts = new HashMap<>();
		for (InteractionParticipant participant : contact.participants())
			counts.merge(participant.key().type(), 1, Integer :: sum);
		LinkedHashSet<Entry> candidates = new LinkedHashSet<>();
		for (InteractionParticipant.Type type : counts.keySet())
			collect(this.byType.getOrDefault(type, List.of()), contact, counts, candidates, limit, wall);
		for (InteractionParticipant actor : contact.participants())
			if (actor instanceof InteractionParticipant.Cargo cargo)
				collect(this.byVariant.getOrDefault(cargo.cargo().resource().variant(), List.of()), contact, counts, candidates, limit, wall);
		return candidates.stream().sorted(ORDER).limit(limit).toList();
	}

	private static void collect(List<Entry> entries, InteractionContact contact, Map<InteractionParticipant.Type, Integer> counts,
								LinkedHashSet<Entry> candidates, int limit, VesselWall wall)
	{
		int added = 0;
		for (int i = 0; i < Math.min(entries.size(), limit * 8) && added < limit; i++)
		{
			InteractionCatalog.Entry entry = entries.get(i);
			if (entry.permitted(wall) && !candidates.contains(entry) && contact.exchange().permits(entry.id()) && entry.fits(counts, contact))
			{
				candidates.add(entry);
				added++;
			}
		}
	}

	public static void addReloadListener(AddReloadListenerEvent event)
	{
		RegistryOps<JsonElement> ops = event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE);
		event.addListener(new SimplePreparableReloadListener<InteractionCatalog>()
		{
			@Override
			protected InteractionCatalog prepare(ResourceManager resources, ProfilerFiller profiler)
			{
				return new InteractionCatalog(DatapackDefinitions.load(resources, Database.Interactions.REACTIONS,
						InteractionReaction.CODEC, ops, MAX_DEFINITIONS),
						DatapackDefinitions.load(resources, Database.Interactions.WALL_GROUPS,
								ResourceLocation.CODEC.sizeLimitedListOf(MAX_DEFINITIONS), ops, VesselWall.MAX_GROUPS));
			}

			@Override
			protected void apply(InteractionCatalog catalog, ResourceManager resources, ProfilerFiller profiler)
			{
				CATALOGS.put(resources, catalog);
			}
		});
	}

	record Entry(ResourceLocation id, InteractionReaction reaction, @Nullable ResourceLocation group, boolean external)
	{
		boolean permitted(VesselWall wall)
		{
			if (wall.mode() == VesselWall.Mode.OPEN)
				return true;
			return this.group == null ? !this.external : wall.permits(this.group);
		}

		boolean permitsBinding(VesselWall wall, UUID space, Map<String, InteractionParticipant> roles)
		{
			if (wall.mode() == VesselWall.Mode.OPEN || this.group != null)
				return true;
			// An ungrouped tissue reaction may only act on the enclosing vessel.
			for (InteractionParticipant actor : roles.values())
				if (actor instanceof InteractionParticipant.ObjectView view && !view.id().equals(space))
					return false;
			return true;
		}

		boolean fits(Map<InteractionParticipant.Type, Integer> available, InteractionContact contact)
		{
			List<InteractionReaction.Role> roles = this.reaction.participants();
			for (int i = 0; i < roles.size(); i++)
			{
				InteractionReaction.Role role = roles.get(i);
				int count = available.getOrDefault(role.type(), 0);
				for (int previous = 0; previous < i; previous++)
					if (roles.get(previous).type() == role.type())
						count--;
				if (count <= 0)
					return false;
				if (role.predicate().orElse(null) instanceof InteractionPredicate.Resource)
				{
					boolean found = false;
					for (InteractionParticipant actor : contact.participants())
						if (role.matches(actor))
						{
							found = true;
							break;
						}
					if (!found)
						return false;
				}
			}
			return true;
		}
	}
}
