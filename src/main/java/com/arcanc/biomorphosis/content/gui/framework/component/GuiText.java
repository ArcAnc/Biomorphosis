/**
 * @author ArcAnc
 * Created at: 04.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class GuiText extends GuiElement
{
	private final String text;
	private final int color;

	public GuiText(String text, int color)
	{
		super(RenderHelper.mc().font.width(text), 9);
		this.text = text;
		this.color = color;
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		int alpha = Math.round((this.color >>> 24) * opacity);
		if (alpha >= 4)
			graphics.drawString(RenderHelper.mc().font, this.text, 0, 0, this.color & 0xffffff | alpha << 24, false);
	}
}
