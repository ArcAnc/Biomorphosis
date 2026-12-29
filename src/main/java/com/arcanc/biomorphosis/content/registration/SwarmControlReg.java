/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.entity.squad.SwarmControlLimit;
import com.arcanc.biomorphosis.content.entity.squad.SwarmUnit;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public class SwarmControlReg
{
	public static final ResourceKey<Registry<SwarmUnit>> UNIT_KEY = ResourceKey.createRegistryKey(Database.mineRl("swarm_unit"));
	public static final ResourceKey<Registry<SwarmControlLimit>> LIMIT_KEY = ResourceKey.createRegistryKey(Database.mineRl("swarm_control_limit"));

	private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(UNIT_KEY, SwarmUnit.CODEC, SwarmUnit.CODEC);
		event.dataPackRegistry(LIMIT_KEY, SwarmControlLimit.CODEC);
	}

	static void init(final IEventBus modEventBus)
	{
		modEventBus.addListener(SwarmControlReg :: registerDataPackRegistry);
	}
}
