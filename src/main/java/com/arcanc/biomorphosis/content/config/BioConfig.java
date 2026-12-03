/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.config;

import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.JsonHelper;
import com.electronwill.nightconfig.core.file.FileWatcher;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record BioConfig(SwarmControl swarmControl)
{
	private static final String JSON_FILE = Database.MOD_ID + ".json";
	private static final LevelResource SERVER_CONFIG = new LevelResource("serverconfig");
	private static final BioConfig DEFAULTS = new BioConfig(SwarmControl.DEFAULTS);

	private static BioConfig current = DEFAULTS;
	private static @Nullable Path watchedFile;

	public static BioConfig get()
	{
		return current;
	}

	public static void register(IEventBus modEventBus)
	{
		NeoForge.EVENT_BUS.addListener(BioConfig :: load);
		NeoForge.EVENT_BUS.addListener(BioConfig :: unload);
	}

	private static void load(ServerAboutToStartEvent event)
	{
		var server = event.getServer();
		Path worldFile = server.getWorldPath(SERVER_CONFIG).resolve(JSON_FILE);
		Path file = Files.exists(worldFile) ? worldFile : FMLPaths.CONFIGDIR.get().resolve(JSON_FILE);
		current = DEFAULTS;
		try
		{
			if (Files.notExists(file))
				create(file);
			reload(file);
		}
		catch (IOException | JsonParseException exception)
		{
			Database.LOGGER.warn("Could not create mod config {}. Using built-in defaults.", file, exception);
		}

		if (Files.isDirectory(file.getParent()) && !FMLConfig.getBoolConfigValue(FMLConfig.ConfigValue.DISABLE_CONFIG_WATCHER))
		{
			watchedFile = file;
			FileWatcher.defaultInstance().addWatchFuture(file, () -> server.execute(() ->
			{
				if (server.isRunning() && watchedFile == file)
					reload(file);
			})).exceptionally(exception ->
			{
				Database.LOGGER.warn("Could not watch mod config {}.", file, exception);
				return null;
			});
		}
	}

	private static void unload(ServerStoppedEvent event)
	{
		@Nullable Path file = watchedFile;
		watchedFile = null;
		current = DEFAULTS;
		if (file != null)
			FileWatcher.defaultInstance().removeWatch(file);
	}

	private static void create(Path file) throws IOException
	{
		Path templates = FMLPaths.GAMEDIR.get().resolve(FMLConfig.defaultConfigPath());
		Path jsonTemplate = templates.resolve(JSON_FILE);
		BioConfig config = Files.exists(jsonTemplate) ? readJson(jsonTemplate) : DEFAULTS;

		JsonObject root = new JsonObject();
		config.swarmControl.writeTo(root);

		JsonHelper.writeNewObject(file, root);
	}

	private static void reload(Path file)
	{
		try
		{
			current = readJson(file);
			Database.LOGGER.debug("Loaded mod config {}.", file);
		}
		catch (IOException | JsonParseException exception)
		{
			Database.LOGGER.warn("Could not read mod config {}. Keeping the active settings.", file, exception);
		}
	}

	private static BioConfig readJson(Path file) throws IOException
	{
		return new BioConfig(SwarmControl.readFrom(JsonHelper.readObject(file)));
	}

	public record SwarmControl(int baseLimit, Map<String, Integer> unitCosts)
	{
		private static final String KEY = "swarm_control";
		private static final String BASE_LIMIT = "baseLimit";
		private static final String UNIT_COSTS = "unitCosts";
		private static final String OTHER = "other";
		private static final List<String> COST_KEYS = List.of(OTHER, "swarmling", "ziris", "infestor", "guard");
		private static final int MAX_VALUE = 10000;
		private static final SwarmControl DEFAULTS = new SwarmControl(30, Map.of(
				OTHER, 1, "swarmling", 1, "ziris", 2, "infestor", 2, "guard", 3));

		public SwarmControl
		{
			unitCosts = Map.copyOf(unitCosts);
		}

		public int cost(ResourceLocation entityType)
		{
			String key = Database.MOD_ID.equals(entityType.getNamespace()) ? entityType.getPath() : OTHER;
			return this.unitCosts.getOrDefault(key, this.unitCosts.get(OTHER));
		}

		private void writeTo(JsonObject root)
		{
			JsonObject section = new JsonObject();
			JsonObject costs = new JsonObject();
			section.addProperty(BASE_LIMIT, this.baseLimit);
			for (String key : COST_KEYS)
				costs.addProperty(key, this.unitCosts.get(key));
			section.add(UNIT_COSTS, costs);
			root.add(KEY, section);
		}

		private static SwarmControl readFrom(JsonObject root)
		{
			JsonObject section = GsonHelper.getAsJsonObject(root, KEY, new JsonObject());
			JsonObject costs = GsonHelper.getAsJsonObject(section, UNIT_COSTS, new JsonObject());
			Map<String, Integer> values = new HashMap<>();
			for (String key : COST_KEYS)
				values.put(key, JsonHelper.readInteger(costs, key, DEFAULTS.unitCosts.get(key), 1, MAX_VALUE));
			return new SwarmControl(JsonHelper.readInteger(section, BASE_LIMIT, DEFAULTS.baseLimit, 0, MAX_VALUE), values);
		}
	}
}
