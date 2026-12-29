/**
 * @author ArcAnc
 * Created at: 09.05.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.regSetBuilder;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public abstract class BioRegistryData
{
	private static final Set<BioRegistryData> DATA = new HashSet<>();
	private final List<Entries<?>> registries = new ArrayList<>();

	protected BioRegistryData()
	{
	}

	public static void register(BioRegistryData data)
	{
		data.addContent();
		DATA.add(data);
	}

	protected abstract void addContent();

	protected void registerContent(RegistrySetBuilder registrySetBuilder)
	{
		for (Entries<?> entries : this.registries)
			entries.register(registrySetBuilder);
	}

	protected final <T> Entries<T> entries(ResourceKey<Registry<T>> key)
	{
		Entries<T> entries = new Entries<>(key);
		this.registries.add(entries);
		return entries;
	}

	protected static final class Entries<T>
	{
		private final ResourceKey<Registry<T>> key;
		private final Map<ResourceLocation, T> values = new LinkedHashMap<>();

		private Entries(ResourceKey<Registry<T>> key)
		{
			this.key = key;
		}

		public void add(ResourceLocation id, T value)
		{
			if (this.values.putIfAbsent(id, value) != null)
				throw new IllegalArgumentException("Duplicate " + this.key.location() + " entry " + id);
		}

		private void register(RegistrySetBuilder builder)
		{
			builder.add(this.key, context -> this.values.forEach((id, value) ->
					context.register(ResourceKey.create(this.key, id), value)));
		}
	}

	protected <T> ResourceKey<T> getResourceKey(ResourceKey<Registry<T>> registryKey, ResourceLocation location)
	{
		return ResourceKey.create(registryKey, location);
	}

	public static RegistrySetBuilder getBuilder()
	{
		RegistrySetBuilder builder = new RegistrySetBuilder();
		DATA.forEach(bioRegistryData ->
				bioRegistryData.registerContent(builder));
		return builder;
	}

	public static void clear()
	{
		DATA.clear();
	}
}
