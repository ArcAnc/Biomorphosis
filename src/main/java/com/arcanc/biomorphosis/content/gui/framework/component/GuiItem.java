/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla item rendering and count/durability decoration as a read-only framework component.
 */
public final class GuiItem extends GuiElement
{
	private ItemStack stack = ItemStack.EMPTY;

	public GuiItem(ItemStack stack)
	{
		super(16, 16);
		stack(stack);
	}

	public void stack(ItemStack stack)
	{
		if (! ItemStack.matches(this.stack, stack))
		{
			this.stack = stack.copy();
			invalidate();
		}
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		if (this.stack.isEmpty())
			return;
		graphics.flush();
		float[] color = RenderSystem.getShaderColor();
		float red = color[0], green = color[1], blue = color[2], alpha = color[3];
		try
		{
			RenderSystem.setShaderColor(red, green, blue, alpha * opacity);
			graphics.renderItem(this.stack, 0, 0);
			graphics.renderItemDecorations(RenderHelper.mc().font, this.stack, 0, 0);
			graphics.flush();
		}
		finally
		{
			RenderSystem.setShaderColor(red, green, blue, alpha);
		}
	}
}
