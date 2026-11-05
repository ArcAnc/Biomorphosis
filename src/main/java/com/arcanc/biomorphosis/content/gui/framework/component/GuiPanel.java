/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import net.minecraft.client.gui.GuiGraphics;

public class GuiPanel extends GuiContainer
{
	private int color;

	public GuiPanel(double width, double height, int color)
	{
		super(width, height);
		this.color = color;
	}

	public GuiPanel color(int argb)
	{
		this.color = argb;
		invalidate();
		return this;
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		int argb = (this.color & 0x00ffffff) | (Math.round((this.color >>> 24) * opacity) << 24);
		graphics.fill(0, 0, (int) this.width.get(), (int) this.height.get(), argb);
	}
}
