/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.item.ReceptorFilterItem;
import com.arcanc.biomorphosis.content.registration.DataComponentsReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.registration.MenuTypeReg;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public final class ReceptorFilterMenu extends AbstractContainerMenu
{
	public static final int SLOT_LEFT = 8;
	public static final int SLOT_STEP = 18;
	public static final int SAMPLES_Y = 48;
	public static final int INVENTORY_Y = 85;
	public static final int HOTBAR_Y = 143;
	private final int filterSlot;
	private final ItemStack filter;
	private final SimpleContainer samples = new SimpleContainer(ReceptorSettings.MAX_SAMPLES);
	private ReceptorFilterRules rules;

	public static ReceptorFilterMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf data)
	{
		ReceptorFilterMenu menu = new ReceptorFilterMenu(id, inventory, data.readVarInt());
		menu.rules = ReceptorFilterRules.STREAM_CODEC.decode(data);
		return menu;
	}

	public ReceptorFilterMenu(int id, Inventory inventory, int filterSlot)
	{
		super(MenuTypeReg.RECEPTOR_FILTER.get(), id);
		this.filterSlot = filterSlot;
		this.filter = inventory.getItem(filterSlot);
		this.rules = ReceptorFilterItem.rules(this.filter);
		NonNullList<ItemStack> contents = NonNullList.withSize(ReceptorSettings.MAX_SAMPLES, ItemStack.EMPTY);
		ReceptorFilterItem.samples(this.filter).copyInto(contents);
		for (int slot = 0; slot < ReceptorSettings.MAX_SAMPLES; slot++)
		{
			this.samples.setItem(slot, contents.get(slot));
			addSlot(new Slot(this.samples, slot, SLOT_LEFT + slot * SLOT_STEP, SAMPLES_Y)
			{
				@Override
				public boolean mayPlace(ItemStack stack)
				{
					return false;
				}

				@Override
				public boolean mayPickup(Player player)
				{
					return false;
				}
			});
		}
		int columns = Inventory.getSelectionSize();
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++)
		{
			int index = slot;
			int y = slot < columns ? HOTBAR_Y : INVENTORY_Y + (slot / columns - 1) * SLOT_STEP;
			addSlot(new Slot(inventory, slot, SLOT_LEFT + slot % columns * SLOT_STEP, y)
			{
				@Override
				public boolean mayPlace(ItemStack stack)
				{
					return index != ReceptorFilterMenu.this.filterSlot;
				}

				@Override
				public boolean mayPickup(Player player)
				{
					return index != ReceptorFilterMenu.this.filterSlot;
				}
			});
		}
	}

	public ReceptorFilterRules rules()
	{
		return this.rules;
	}

	public void updateRules(Player player, ReceptorFilterRules rules)
	{
		if (player.level().isClientSide() || !stillValid(player))
			return;
		this.rules = rules;
		if (rules.equals(ReceptorFilterRules.EMPTY))
			this.filter.remove(DataComponentsReg.RECEPTOR_FILTER_RULES);
		else
			this.filter.set(DataComponentsReg.RECEPTOR_FILTER_RULES, rules);
		player.getInventory().setChanged();
	}

	@Override
	public void clicked(int slot, int button, ClickType click, Player player)
	{
		if (!stillValid(player) || click == ClickType.SWAP && button == this.filterSlot)
			return;
		if (slot < 0 || slot >= ReceptorSettings.MAX_SAMPLES)
		{
			super.clicked(slot, button, click, player);
			return;
		}
		if (click != ClickType.PICKUP)
			return;
		ItemStack carried = getCarried();
		if (button == 1)
			this.samples.setItem(slot, ItemStack.EMPTY);
		else if (button == 0 && !carried.isEmpty() && !carried.is(ItemReg.RECEPTOR_FILTER))
			this.samples.setItem(slot, carried.copyWithCount(1));
		else
			return;
		if (!player.level().isClientSide())
		{
			ItemContainerContents contents = ItemContainerContents.fromItems(this.samples.getItems());
			if (contents.equals(ItemContainerContents.EMPTY))
				this.filter.remove(DataComponentsReg.RECEPTOR_FILTER_SAMPLES);
			else
				this.filter.set(DataComponentsReg.RECEPTOR_FILTER_SAMPLES, contents);
			player.getInventory().setChanged();
		}
	}

	@Override
	public boolean canDragTo(Slot slot)
	{
		return slot.index >= ReceptorSettings.MAX_SAMPLES && super.canDragTo(slot);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot)
	{
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player)
	{
		return player.level().isClientSide() || player.isAlive() && !player.isSpectator() &&
				player.getInventory().getItem(this.filterSlot) == this.filter && this.filter.is(ItemReg.RECEPTOR_FILTER);
	}
}
