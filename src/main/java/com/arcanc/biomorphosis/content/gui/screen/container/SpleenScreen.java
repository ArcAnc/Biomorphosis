/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.screen.container;

import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class SpleenScreen extends AbstractContainerScreen<SpleenMenu>
{
	public SpleenScreen(SpleenMenu menu, Inventory inventory, Component title)
	{
		super(menu, inventory, title);
		this.imageHeight = 152;
		this.inventoryLabelY = 58;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
	{
		int x = this.leftPos;
		int y = this.topPos;
		graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xff81576e);
		graphics.fill(x + 1, y + 1, x + this.imageWidth - 1, y + this.imageHeight - 1, 0xff261b24);
		for (Slot slot : this.menu.slots)
		{
			int left = x + slot.x;
			int top = y + slot.y;
			boolean stored = slot.index < CargoRecovery.SLOTS;
			graphics.fill(left - 1, top - 1, left + 17, top + 17, stored && slot.hasItem() ? 0xffffcf77 : 0xff81576e);
			graphics.fill(left, top, left + 16, top + 16, stored ? 0xff462437 : 0xff332833);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
	{
		int occupied = 0;
		for (int slot = 0; slot < CargoRecovery.SLOTS; slot++)
			if (this.menu.getSlot(slot).hasItem())
				occupied++;
		String count = occupied + "/" + CargoRecovery.SLOTS;
		graphics.drawString(this.font, this.title, 8, 8, 0xfff7eaf0, false);
		graphics.drawString(this.font, count, this.imageWidth - 8 - this.font.width(count), 8, 0xffffcf77, false);
		graphics.drawString(this.font, Component.translatable(Database.GUI.Construction.SPLEEN_HINT), 8, 44, 0xffcdb6c4, false);
		graphics.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xfff7eaf0, false);
	}
}
