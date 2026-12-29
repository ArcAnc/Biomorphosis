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
import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class InteractionCatalog
{
	public static final int MAX_DEFINITIONS = 2048;
	private static final Map<MinecraftServer, InteractionCatalog> CATALOGS = Collections.synchronizedMap(new WeakHashMap<>());
	static final Comparator<Entry> ORDER = Comparator.comparingInt((Entry entry) -> entry.reaction().priority()).reversed().
			thenComparing(Entry :: id);
	private final List<ResourceLocation> wallGroups;
	private final Map<InteractionParticipant.Type, Set<ResourceLocation>> groupsByType = new HashMap<>();
	private final Registry<InteractionReaction> definitions;
	private final Map<InteractionParticipant.Type, List<Entry>> byType;
	private final Map<ResourceLocation, List<Entry>> byVariant = new HashMap<>();

	public record WallGroup(List<ResourceLocation> reactions)
	{
		public static final Codec<WallGroup> CODEC = ResourceLocation.CODEC.sizeLimitedListOf(MAX_DEFINITIONS).
				xmap(WallGroup :: new, WallGroup :: reactions);

		public WallGroup
		{
			reactions = List.copyOf(reactions);
		}
	}

	private InteractionCatalog(RegistryAccess registries)
	{
		this.definitions = registries.registryOrThrow(TransportProfileReg.REACTION);
		Map<ResourceLocation, ResourceLocation> membership = new HashMap<>();
		registries.registryOrThrow(TransportProfileReg.WALL_GROUP).entrySet().forEach(group ->
		{
			for (ResourceLocation id : group.getValue().reactions())
				if (this.definitions.containsKey(id) && membership.putIfAbsent(id, group.getKey().location()) != null)
					throw new IllegalArgumentException("Duplicate wall group assignment for " + id);
		});
		this.wallGroups = membership.values().stream().distinct().sorted().toList();
		Map<InteractionParticipant.Type, List<Entry>> indexed = new HashMap<>();
		this.definitions.entrySet().forEach(rule ->
		{
			ResourceLocation id = rule.getKey().location();
			InteractionReaction definition = rule.getValue();
			InteractionCatalog.Entry entry = new Entry(id, definition, membership.get(id), definition.participants().stream().
					anyMatch(role -> role.type() != InteractionTypeReg.CARGO.get() && role.type() != InteractionTypeReg.WORLD_OBJECT.get()));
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

	public static void initialize(MinecraftServer server)
	{
		CATALOGS.put(server, new InteractionCatalog(server.registryAccess()));
	}

	public static void clear(MinecraftServer server)
	{
		CATALOGS.remove(server);
	}

	public static InteractionCatalog get(ServerLevel level)
	{
		return Objects.requireNonNull(CATALOGS.get(level.getServer()), "Transport reactions have not been indexed");
	}

	public Optional<InteractionReaction> get(ResourceLocation id)
	{
		return this.definitions.getOptional(id);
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

	/** Merge disjoint, priority-sorted indexes without restarting a truncated scan. */
	Candidates candidates(InteractionContact contact)
	{
		Candidates result = new Candidates();
		Set<ResourceLocation> variants = new HashSet<>();
		for (InteractionParticipant actor : contact.participants())
		{
			result.counts.merge(actor.key().type(), 1, Integer :: sum);
			if (actor instanceof InteractionParticipant.Cargo cargo)
				variants.add(cargo.cargo().resource().variant());
		}
		for (InteractionParticipant.Type type : result.counts.keySet())
			result.add(this.byType.getOrDefault(type, List.of()));
		for (ResourceLocation variant : variants)
			result.add(this.byVariant.getOrDefault(variant, List.of()));
		return result;
	}

	static final class Candidates
	{
		private final Map<InteractionParticipant.Type, Integer> counts = new HashMap<>();
		private final PriorityQueue<Source> sources = new PriorityQueue<>(Comparator.comparing(Source :: entry, ORDER));

		private void add(List<Entry> entries)
		{
			Iterator<Entry> iterator = entries.iterator();
			if (iterator.hasNext())
				this.sources.add(new Source(iterator.next(), iterator));
		}

		boolean hasNext()
		{
			return !this.sources.isEmpty();
		}

		@Nullable Entry next(InteractionContact contact, VesselWall wall)
		{
			Source source = this.sources.remove();
			Iterator<Entry> rest = source.rest();
			if (rest.hasNext())
				this.sources.add(new Source(rest.next(), rest));
			Entry entry = source.entry();
			return entry.permitted(wall) && contact.exchange().permits(entry.id()) && entry.fits(this.counts, contact) ? entry : null;
		}

		private record Source(Entry entry, Iterator<Entry> rest)
		{
		}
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
