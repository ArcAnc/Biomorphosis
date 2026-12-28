/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.DatapackDefinitions;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

public final class TransportDefinitions
{
	private static final int MAX_DEFINITIONS = 1024;
	private static final Map<ResourceManager, TransportDefinitions> DEFINITIONS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final TransportDefinitions EMPTY = new TransportDefinitions(Map.of(), Map.of(), List.of());
	private final Map<ResourceLocation, ResourcePredicate> predicates;
	private final Map<ProfileKey, VolumeProfile> profiles;

	private final List<Mass> masses;

	private TransportDefinitions(Map<ResourceLocation, ResourcePredicate> predicates, Map<ProfileKey, VolumeProfile> profiles,
								 List<Mass> masses)
	{
		this.predicates = predicates;
		this.profiles = profiles;
		this.masses = masses;
	}

	public static TransportDefinitions get(ServerLevel level)
	{
		return DEFINITIONS.getOrDefault(level.getServer().getResourceManager(), EMPTY);
	}

	public Optional<ResourcePredicate> predicate(ResourceLocation id)
	{
		return Optional.ofNullable(this.predicates.get(id));
	}

	public double unitVolume(TransportResource resource)
	{
		ResourceLocation type = TransportRegistries.RESOURCES.getKey(resource.type());
		if (type == null)
			return resource.type().defaultUnitVolume();
		TransportDefinitions.VolumeProfile variant = this.profiles.get(new ProfileKey(type, Optional.of(resource.variant())));
		if (variant != null)
			return variant.unitVolume();
		TransportDefinitions.VolumeProfile defaults = this.profiles.get(new ProfileKey(type, Optional.empty()));
		return defaults == null ? resource.type().defaultUnitVolume() : defaults.unitVolume();
	}

	private record Mass(ResourceLocation type, Optional<ResourceLocation> variant, Optional<ResourceLocation> tag, double mass)
	{
		private static final Codec<Mass> CODEC = RecordCodecBuilder.<Mass>create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("type").forGetter(Mass :: type),
				ResourceLocation.CODEC.optionalFieldOf("variant").forGetter(Mass :: variant),
				ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Mass :: tag),
				Codec.doubleRange(0.000001, 1000000).fieldOf("mass").forGetter(Mass :: mass)).
				apply(instance, Mass :: new)).validate(entry ->
				Double.isFinite(entry.mass) && !(entry.tag.isPresent() && (entry.variant.isPresent() || entry.type.equals(Database.rl("shell")))) ?
						DataResult.success(entry) : DataResult.error(() -> "Invalid transport mass selector or value"));
	}

	/** Unit mass is per item or millibucket. Reloads affect the next impact, never the integration step. */
	public double mass(TransportResource resource, Optional<ResourceLocation> shell)
	{
		return masses(resource, shell).total(resource.amount());
	}

	public record MassValues(double unit, double casing)
	{
		public double total(int amount)
		{
			return this.unit * amount + this.casing;
		}
	}

	public MassValues masses(TransportResource resource, Optional<ResourceLocation> shell)
	{
		ResourceLocation type = TransportRegistries.RESOURCES.getKey(resource.type());
		double unit = resource instanceof StackResources.Fluid ? 0.001 : 1;
		double casing = 0.25;
		int priority = 0;
		int shellPriority = 0;
		for (TransportDefinitions.Mass entry : this.masses)
			if (entry.type().equals(Database.rl("shell")))
			{
				int match = entry.variant().isEmpty() ? 1 : entry.variant().equals(shell) ? 2 : 0;
				if (match > shellPriority)
				{
					casing = entry.mass();
					shellPriority = match;
				}
			}
			else if (entry.type().equals(type))
			{
				int match = entry.variant().isPresent() ? (entry.variant().get().equals(resource.variant()) ? 3 : 0) :
						entry.tag().isPresent() ? (resource.isInTag(entry.tag().get()) ? 2 : 0) : 1;
				if (match > priority)
				{
					unit = entry.mass();
					priority = match;
				}
			}
		return new MassValues(unit, shell.isPresent() ? casing : 0);
	}

	static boolean validUnitVolume(double volume)
	{
		return volume >= 0.000001 && volume <= 1000000;
	}

	public static void addReloadListener(AddReloadListenerEvent event)
	{
		DynamicOps<JsonElement> ops = event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE);
		event.addListener(new SimplePreparableReloadListener<TransportDefinitions>()
		{
			@Override
			protected TransportDefinitions prepare(ResourceManager resources, ProfilerFiller profiler)
			{
				Map<ResourceLocation, ResourcePredicate> predicates = DatapackDefinitions.load(resources, Database.Transport.PREDICATES, ResourcePredicate.CODEC, ops, MAX_DEFINITIONS);
				Map<ResourceLocation, TransportDefinitions.VolumeProfile> profiles = DatapackDefinitions.load(resources, Database.Transport.PROFILES, VolumeProfile.CODEC, ops, MAX_DEFINITIONS);
				Map<ProfileKey, VolumeProfile> byVariant = new HashMap<>();
				Map<ProfileKey, ResourceLocation> sources = new HashMap<>();
				profiles.forEach((id, profile) ->
				{
					ResourceLocation previous = sources.putIfAbsent(profile.key(), id);
					if (previous != null)
						throw new IllegalArgumentException("Conflicting transport resource profiles " + previous + " and " + id);
					byVariant.put(profile.key(), profile);
				});
				Map<ResourceLocation, TransportDefinitions.Mass> masses = DatapackDefinitions.load(resources, "transport_masses", Mass.CODEC, ops, MAX_DEFINITIONS);
				return new TransportDefinitions(predicates, Map.copyOf(byVariant), masses.entrySet().stream().
						sorted(Map.Entry.comparingByKey()).map(Map.Entry :: getValue).toList());
			}

			@Override
			protected void apply(TransportDefinitions definitions, ResourceManager resources, ProfilerFiller profiler)
			{
				DEFINITIONS.put(resources, definitions);
			}
		});
	}

	private record ProfileKey(ResourceLocation type, Optional<ResourceLocation> variant)
	{
	}

	private record VolumeProfile(TransportResourceType<?> type, Optional<ResourceLocation> variant, double unitVolume)
	{
		private static final Codec<VolumeProfile> CODEC = RecordCodecBuilder.<VolumeProfile>create(instance -> instance.group(
				TransportRegistries.RESOURCES.byNameCodec().fieldOf("resource_type").forGetter(VolumeProfile :: type),
				ResourceLocation.CODEC.optionalFieldOf("variant").forGetter(VolumeProfile :: variant),
				Codec.DOUBLE.validate(value -> validUnitVolume(value) ? DataResult.success(value) :
						DataResult.error(() -> "Invalid volume_per_unit " + value)).
						fieldOf("volume_per_unit").forGetter(VolumeProfile :: unitVolume)).
				apply(instance, VolumeProfile :: new)).validate(profile ->
				profile.variant.isEmpty() || profile.type.knownVariant().test(profile.variant.get()) ?
						DataResult.success(profile) : DataResult.error(() -> "Unknown resource variant " + profile.variant.get()));

		private ProfileKey key()
		{
			return new ProfileKey(Objects.requireNonNull(TransportRegistries.RESOURCES.getKey(this.type)), this.variant);
		}
	}
}
