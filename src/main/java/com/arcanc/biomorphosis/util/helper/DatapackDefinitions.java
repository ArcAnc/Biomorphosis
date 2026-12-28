/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.helper;

import com.arcanc.biomorphosis.util.Database;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class DatapackDefinitions
{
	private static final Gson GSON = new Gson();

	private DatapackDefinitions()
	{
	}

	public static <T> Map<ResourceLocation, T> load(ResourceManager resources, String folder, Codec<T> codec,
													DynamicOps<JsonElement> ops, int limit)
	{
		FileToIdConverter files = FileToIdConverter.json(folder);
		Map<ResourceLocation, Resource> sources = files.listMatchingResources(resources);
		if (sources.size() > limit)
			throw new IllegalArgumentException("Too many definitions in " + folder);
		Map<ResourceLocation, T> decoded = new HashMap<>();
		sources.forEach((file, resource) ->
		{
			ResourceLocation id = files.fileToId(file);
			try (BufferedReader reader = resource.openAsReader())
			{
				JsonElement json = GsonHelper.fromJson(GSON, reader, JsonElement.class);
				codec.parse(ops, json).
						ifError(error -> Database.LOGGER.error("Invalid {} definition {}: {}", folder, id, error.message())).
						result().ifPresent(value -> decoded.put(id, value));
			}
			catch (IOException | IllegalArgumentException | JsonParseException error)
			{
				Database.LOGGER.error("Invalid {} definition {}: {}", folder, id, error.getMessage());
			}
		});
		return Map.copyOf(decoded);
	}
}
