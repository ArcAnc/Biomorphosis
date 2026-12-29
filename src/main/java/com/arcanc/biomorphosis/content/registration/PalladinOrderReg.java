/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.worldgen.srf.orders.PalladinOrder;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public class PalladinOrderReg
{
	public static final ResourceKey<Registry<PalladinOrder>> ORDER_KEY = ResourceKey.createRegistryKey(Database.mineRl("palladin_order"));

	private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(ORDER_KEY, PalladinOrder.CODEC, PalladinOrder.CODEC, regBuilder -> Registration.makeRegistry(regBuilder, ORDER_KEY));
	}

	public static void init(final IEventBus modEventBus)
	{
		modEventBus.addListener(PalladinOrderReg :: registerDataPackRegister);
	}

}
