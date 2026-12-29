/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.container_menu;

import com.arcanc.biomorphosis.content.transport.vessel.SpleenInventory;
import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.registration.DataComponentsReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.registration.MenuTypeReg;
import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/** Slots display snapshots. Only the server can withdraw from the original cargo. */
public final class SpleenMenu extends AbstractContainerMenu
{
	private final @Nullable SpleenInventory organ;
	private final @Nullable TransportResource[] shown = new TransportResource[CargoRecovery.SLOTS];
	private final SimpleContainer display = new SimpleContainer(CargoRecovery.SLOTS);

	public SpleenMenu(int id, Inventory inventory, @Nullable SpleenInventory organ)
	{
		super(MenuTypeReg.SPLEEN.get(), id);
		this.organ = organ;
		for (int slot = 0; slot < CargoRecovery.SLOTS; slot++)
			addSlot(new Slot(this.display, slot, 8 + slot * 18, 22)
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
		for (int slot = 9; slot < Inventory.INVENTORY_SIZE; slot++)
			addSlot(new Slot(inventory, slot, 8 + slot % 9 * 18, 70 + (slot / 9 - 1) * 18));
		for (int slot = 0; slot < 9; slot++)
			addSlot(new Slot(inventory, slot, 8 + slot * 18, 128));
		refresh();
	}

	private void refresh()
	{
		if (this.organ == null)
			return;
		for (int slot = 0; slot < CargoRecovery.SLOTS; slot++)
		{
			TransportResource resource = this.organ.resource(slot);
			if (resource == this.shown[slot])
				continue;
			this.shown[slot] = resource;
			ItemStack stack = resource instanceof StackResources.Item item ? item.stack() : ItemStack.EMPTY;
			if (resource instanceof StackResources.Fluid liquid)
			{
				FluidStack fluid = liquid.stack();
				stack = ItemReg.FLUID_CAPSULE.get().getDefaultInstance();
				stack.set(DataComponentsReg.FLUID_CAPSULE.get(),
						new FluidCapsuleItem.CapsuleContainer(fluid, fluid.getAmount()));
				stack.set(DataComponents.CUSTOM_NAME, fluid.getHoverName());
			}
			this.display.setItem(slot, stack);
		}
	}

	@Override
	public void broadcastChanges()
	{
		refresh();
		super.broadcastChanges();
	}

	@Override
	public boolean stillValid(Player player)
	{
		return this.organ == null ? player.level().isClientSide() :
				!player.isSpectator() && this.organ.valid() && player.level() == this.organ.level() &&
						player.canInteractWithBlock(this.organ.node().attachment().block(), 4) && this.organ.accessible(player) &&
						player.level().mayInteract(player, this.organ.node().attachment().block());
	}

	@Override
	public void clicked(int slot, int button, ClickType click, Player player)
	{
		if (slot < 0 || slot >= CargoRecovery.SLOTS)
		{
			super.clicked(slot, button, click, player);
			return;
		}
		if (this.organ == null || !stillValid(player))
			return;
		if (this.shown[slot] != this.organ.resource(slot))
		{
			broadcastChanges();
			return;
		}
		if (click == ClickType.QUICK_MOVE)
			quickMoveStack(player, slot);
		else if (click == ClickType.PICKUP && (button == 0 || button == 1))
			if (getCarried().isEmpty())
			{
				int count = this.organ.getStackInSlot(slot).getCount();
				setCarried(this.organ.extractItem(slot, button == 0 ? count : (count + 1) / 2, false));
			}
			else if (getCarried().getCount() == 1)
				fillContainer(slot);
		broadcastChanges();
	}

	private void fillContainer(int slot)
	{
		if (this.organ == null)
			return;
		FluidStack fluid = this.organ.getFluidInTank(slot);
		if (fluid.isEmpty())
			return;
		FluidTank sample = new FluidTank(fluid.getAmount());
		sample.setFluid(fluid.copy());
		FluidActionResult result = FluidUtil.tryFillContainer(getCarried().copy(), sample, fluid.getAmount(), null, true);
		int filled = fluid.getAmount() - sample.getFluidAmount();
		if (result.isSuccess() && filled > 0 && this.organ.withdrawFluid(slot, fluid.copyWithAmount(filled)))
			setCarried(result.getResult());
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot)
	{
		if (this.organ == null || slot < 0 || slot >= CargoRecovery.SLOTS || !stillValid(player))
			return ItemStack.EMPTY;
		Inventory inventory = player.getInventory();
		ItemStack stack = this.organ.getStackInSlot(slot);
		if (stack.isEmpty())
			return ItemStack.EMPTY;
		int target = inventory.getSlotWithRemainingSpace(stack);
		if (target < 0 && inventory.getFreeSlot() < 0)
			return ItemStack.EMPTY;
		int room = target < 0 ? stack.getCount() : stack.getMaxStackSize() - inventory.getItem(target).getCount();
		ItemStack taken = this.organ.extractItem(slot, room, false);
		if (!taken.isEmpty())
			inventory.placeItemBackInInventory(taken);
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canDragTo(Slot slot)
	{
		return slot.container != this.display && super.canDragTo(slot);
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot)
	{
		return slot.container != this.display && super.canTakeItemForPickAll(stack, slot);
	}
}
