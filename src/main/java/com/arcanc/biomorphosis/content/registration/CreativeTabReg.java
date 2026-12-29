/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.item.ItemInterfaces;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CreativeTabReg
{
	public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Database.MOD_ID);

	public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register("main", () ->
			CreativeModeTab.builder().
			icon(() -> new ItemStack(ItemReg.CREATIVE_TAB_ICON.get())).
			title(Component.literal(Database.MOD_NAME)).
			displayItems(CreativeTabReg:: fill).
			build());

	private static void fill(CreativeModeTab.ItemDisplayParameters itemDisplayParameters, CreativeModeTab.Output output)
	{
		for (DeferredHolder<Item, ? extends Item> holder : ItemReg.ITEMS.getEntries())
		{
			Item item = holder.value();

			if (item instanceof ItemInterfaces.IMustAddToCreativeTab i && i.addSelfToCreativeTab())
				output.accept(item);
		}
	}

	static void init (final IEventBus bus)
	{
		CREATIVE_MODE_TABS.register(bus);
	}
}
