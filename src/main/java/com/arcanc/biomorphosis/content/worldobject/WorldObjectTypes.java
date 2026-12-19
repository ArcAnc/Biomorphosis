/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WorldObjectTypes
{
	public static final ResourceKey<Registry<WorldObjectType<?>>> KEY = ResourceKey.createRegistryKey(Database.WorldObjects.REGISTRY);
	private static final DeferredRegister<WorldObjectType<?>> TYPES = DeferredRegister.create(KEY, Database.MOD_ID);
	public static final Registry<WorldObjectType<?>> REGISTRY = TYPES.makeRegistry(builder -> builder.sync(true));

	static final Codec<WorldObject> STORAGE = Codec.lazyInitialized(() ->
			REGISTRY.byNameCodec().dispatch(WorldObject :: type, WorldObjectType :: storageCodec));
	static final Codec<WorldObject> VIEW = Codec.lazyInitialized(() ->
			REGISTRY.byNameCodec().dispatch(WorldObject :: type, WorldObjectType :: viewCodec));

	private WorldObjectTypes()
	{
	}

	public static void register(IEventBus modBus)
	{
		TYPES.register(modBus);
	}
}
