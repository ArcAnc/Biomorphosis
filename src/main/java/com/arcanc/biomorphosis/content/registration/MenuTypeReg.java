/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.block.block_entity.BioChest;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamber;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChrysalis;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurret;
import com.arcanc.biomorphosis.content.gui.container_menu.BioContainerMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.ChamberMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.ChestMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.ChrysalisMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.OrganicArmorInventoryMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.gui.container_menu.TurretMenu;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterMenu;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.apache.commons.lang3.mutable.Mutable;
import org.apache.commons.lang3.mutable.MutableObject;

public class MenuTypeReg
{
	public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(BuiltInRegistries.MENU, Database.MOD_ID);

	public static final DeferredHolder<MenuType<?>, MenuType<SpleenMenu>> SPLEEN = MENU_TYPES.register(
			"spleen", () -> IMenuTypeExtension.create((id, inventory, data) -> new SpleenMenu(id, inventory, null)));

	public static final DeferredHolder<MenuType<?>, MenuType<ReceptorFilterMenu>> RECEPTOR_FILTER = MENU_TYPES.register(
			"receptor_filter", () -> IMenuTypeExtension.create(ReceptorFilterMenu :: fromNetwork));

	public static final ArgContainer<MultiblockChamber, ChamberMenu> CHAMBER = registerArg(
			"chamber",
			ChamberMenu :: makeServer,
			ChamberMenu :: makeClient);

	public static final ArgContainer<MultiblockTurret, TurretMenu> TURRET = registerArg(
			"turret",
			TurretMenu :: makeServer,
			TurretMenu :: makeClient);

	public static final ArgContainer<MultiblockChrysalis, ChrysalisMenu> CHRYSALIS = registerArg(
			"chrysalis",
			ChrysalisMenu :: makeServer,
			ChrysalisMenu :: makeClient);

	public static final ArgContainer<BioChest, ChestMenu> CHEST = registerArg(
			"chest",
			ChestMenu :: makeServer,
			ChestMenu :: makeClient);

	public static final ArgContainer<Player, OrganicArmorInventoryMenu> ORGANIC_ARMOR_INVENTORY = registerArg(
			"organic_armor_inventory",
			OrganicArmorInventoryMenu :: makeServer,
			OrganicArmorInventoryMenu :: makeClient);

	public static <T, C extends BioContainerMenu>
	ArgContainer<T, C> registerArg(
			String name, ArgContainerConstructor<T, C> container, ClientContainerConstructor<C> client
	)
	{
		DeferredHolder<MenuType<?>, MenuType<C>> typeRef = registerType(name, client);
		return new ArgContainer<>(typeRef, container);
	}

	private static <C extends BioContainerMenu>
	DeferredHolder<MenuType<?>, MenuType<C>> registerType(String name, ClientContainerConstructor<C> client)
	{
		return MENU_TYPES.register(
				name, () ->
				{
					Mutable<MenuType<C>> typeBox = new MutableObject<>();
					MenuType<C> type = IMenuTypeExtension.create((id, inv, data) -> client.construct(typeBox.getValue(), id, inv, data.readBlockPos()));
					typeBox.setValue(type);
					return type;
				}
		);
	}

	public static class ArgContainer<T, C extends BioContainerMenu>
	{
		private final DeferredHolder<MenuType<?>, MenuType<C>> type;
		private final ArgContainerConstructor<T, C> factory;

		private ArgContainer(DeferredHolder<MenuType<?>, MenuType<C>> type, ArgContainerConstructor<T, C> factory)
		{
			this.type = type;
			this.factory = factory;
		}

		public C create(int windowId, Inventory playerInv, T tile)
		{
			return factory.construct(getType(), windowId, playerInv, tile);
		}

		public MenuProvider provide(T arg)
		{
			return new MenuProvider()
			{
				@Override
				public Component getDisplayName()
				{
					return Component.empty();
				}

				@Override
				public AbstractContainerMenu createMenu(
						int containerId, Inventory inventory, Player player
				)
				{
					return create(containerId, inventory, arg);
				}
			};
		}

		public MenuType<C> getType()
		{
			return type.get();
		}
	}

	public interface ArgContainerConstructor<T, C extends BioContainerMenu>
	{
		C construct(MenuType<C> type, int windowId, Inventory inventoryPlayer, T te);
	}

	public interface ClientContainerConstructor<C extends BioContainerMenu>
	{
		C construct(MenuType<C> type, int windowId, Inventory inventoryPlayer, BlockPos pos);
	}

	static void init (final IEventBus bus)
	{
		MENU_TYPES.register(bus);
	}
}
