/**
 * @author ArcAnc
 * Created at: 29.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.ballistic.ShellProfile;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public final class TransportProfileReg
{
	public static final ResourceKey<Registry<VesselProfiles.Vessel>> VESSEL = key(Database.Vessels.VESSEL_PROFILES);
	public static final ResourceKey<Registry<VesselProfiles.Node>> NODE = key(Database.Vessels.TROPHIC_NODE_PROFILES);
	public static final ResourceKey<Registry<VesselProfiles.Peristalsis>> PERISTALSIS = key(Database.Vessels.PERISTALTIC_PROFILES);
	public static final ResourceKey<Registry<ShellProfile>> SHELL = key(Database.Transport.SHELL_PROFILES);
	public static final ResourceKey<Registry<TransportDefinitions.VolumeProfile>> VOLUME = key(Database.Transport.PROFILES);
	public static final ResourceKey<Registry<TransportDefinitions.Mass>> MASS = key(Database.Transport.MASSES);
	public static final ResourceKey<Registry<InteractionReaction>> REACTION = key(Database.Interactions.REACTIONS);
	public static final ResourceKey<Registry<InteractionCatalog.WallGroup>> WALL_GROUP = key(Database.Interactions.WALL_GROUPS);

	private TransportProfileReg()
	{
	}

	private static <T> ResourceKey<Registry<T>> key(String folder)
	{
		return ResourceKey.createRegistryKey(Database.mineRl(folder));
	}

	private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
	{
		register(event, VESSEL, VesselProfiles.Vessel.CODEC, 1024, true);
		register(event, NODE, VesselProfiles.Node.CODEC, 1024, true);
		register(event, PERISTALSIS, VesselProfiles.Peristalsis.CODEC, 1024, true);
		register(event, SHELL, ShellProfile.CODEC, 256, false);
		register(event, VOLUME, TransportDefinitions.VolumeProfile.CODEC, 1024, false);
		register(event, MASS, TransportDefinitions.Mass.CODEC, 1024, false);
		register(event, REACTION, InteractionReaction.CODEC, InteractionCatalog.MAX_DEFINITIONS, false);
		register(event, WALL_GROUP, InteractionCatalog.WallGroup.CODEC, VesselWall.MAX_GROUPS, false);
	}

	private static <T> void register(DataPackRegistryEvent.NewRegistry event, ResourceKey<Registry<T>> key,
									 Codec<T> codec, int limit, boolean requireStandard)
	{
		event.dataPackRegistry(key, codec, null, builder -> builder.onBake(registry ->
		{
			if (registry.size() > limit)
				throw new IllegalArgumentException("Too many definitions in " + key.location());
			if (requireStandard && !registry.containsKey(VesselProfiles.DEFAULT))
				throw new IllegalArgumentException("Missing " + VesselProfiles.DEFAULT + " in " + key.location());
		}));
	}

	static void init(final IEventBus modEventBus)
	{
		VesselProfiles.register(modEventBus);
		modEventBus.addListener(TransportProfileReg :: registerDataPackRegistry);
	}
}
