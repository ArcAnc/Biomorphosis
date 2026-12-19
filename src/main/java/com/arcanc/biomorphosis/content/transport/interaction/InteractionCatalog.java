/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.DatapackDefinitions;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class InteractionCatalog
{
	private static final int MAX_DEFINITIONS = 2048;
	private static final Map<ResourceManager, InteractionCatalog> CATALOGS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final InteractionCatalog EMPTY = new InteractionCatalog(Map.of());
	static final Comparator<Entry> ORDER = Comparator.comparingInt((Entry entry) -> entry.reaction().priority()).reversed().
			thenComparing(Entry :: id);
	private final Map<ResourceLocation, InteractionReaction> definitions;
	private final Map<InteractionParticipant.Type, List<Entry>> byType;

	public InteractionCatalog(Map<ResourceLocation, InteractionReaction> definitions)
	{
		this.definitions = Map.copyOf(definitions);
		Map<InteractionParticipant.Type, List<Entry>> indexed = new HashMap<>();
		definitions.forEach((id, definition) ->
		{
			var entry = new Entry(id, definition);
			definition.participants().stream().map(InteractionReaction.Role :: type).distinct().
					forEach(type -> indexed.computeIfAbsent(type, ignored -> new ArrayList<>()).add(entry));
		});
		indexed.replaceAll((type, entries) -> entries.stream().sorted(ORDER).toList());
		this.byType = Map.copyOf(indexed);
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

	List<Entry> candidates(InteractionContact contact, int limit)
	{
		Map<InteractionParticipant.Type, Integer> counts = new HashMap<>();
		for (var participant : contact.participants())
			counts.merge(participant.key().type(), 1, Integer :: sum);
		LinkedHashSet<Entry> candidates = new LinkedHashSet<>();
		for (var type : counts.keySet())
		{
			var indexed = this.byType.getOrDefault(type, List.of());
			indexed.stream().limit(8L * limit).filter(entry -> entry.fits(counts)).limit(limit).forEach(candidates :: add);
		}
		return candidates.stream().sorted(ORDER).limit(limit).toList();
	}

	public static void addReloadListener(AddReloadListenerEvent event)
	{
		var ops = event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE);
		event.addListener(new SimplePreparableReloadListener<InteractionCatalog>()
		{
			@Override
			protected InteractionCatalog prepare(ResourceManager resources, ProfilerFiller profiler)
			{
				return new InteractionCatalog(DatapackDefinitions.load(resources, Database.Interactions.REACTIONS,
						InteractionReaction.CODEC, ops, MAX_DEFINITIONS));
			}

			@Override
			protected void apply(InteractionCatalog catalog, ResourceManager resources, ProfilerFiller profiler)
			{
				CATALOGS.put(resources, catalog);
			}
		});
	}

	record Entry(ResourceLocation id, InteractionReaction reaction)
	{
		boolean fits(Map<InteractionParticipant.Type, Integer> available)
		{
			var counts = new HashMap<>(available);
			for (var role : this.reaction.participants())
				if (counts.merge(role.type(), -1, Integer :: sum) < 0)
					return false;
			return true;
		}
	}
}
