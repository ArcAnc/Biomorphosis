/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public final class GuiParagraph extends GuiElement
{
	private final Font font;
	private int color;
	private Component text;
	private Style defaultStyle = Style.EMPTY;
	private Language language;
	private List<FormattedCharSequence> lines = List.of();

	public GuiParagraph(Font font, Component text, int width, int color)
	{
		super(Math.max(1, width), 0);
		this.font = font;
		this.text = text;
		this.color = color;
		this.language = Language.getInstance();
		reflow();
	}

	public void text(Component text)
	{
		this.text = text;
		reflow();
	}

	public void color(int color)
	{
		this.color = color;
		invalidate();
	}

	public void defaultStyle(Style style)
	{
		this.defaultStyle = style;
		reflow();
	}

	public void wrapWidth(int width)
	{
		int clamped = Math.max(1, width);
		if ((int) this.width.get() != clamped)
		{
			this.width.set(clamped);
			reflow();
		}
	}

	private void reflow()
	{
		this.language = Language.getInstance();
		Component styled = this.defaultStyle.isEmpty() ? this.text : this.text.copy().
				withStyle(style -> style.applyTo(this.defaultStyle));
		this.lines = this.font.split(styled, (int) this.width.get());
		this.height.set((double) this.lines.size() * this.font.lineHeight);
		invalidate();
	}

	@Override
	public void update(double delta)
	{
		super.update(delta);
		if (this.language != Language.getInstance())
			reflow();
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		int alpha = Math.round((this.color >>> 24) * opacity);
		if (alpha < 4)
			return;
		int argb = this.color & 0xffffff | alpha << 24;
		for (int i = 0; i < this.lines.size(); i++)
			graphics.drawString(this.font, this.lines.get(i), 0, i * this.font.lineHeight, argb, false);
	}
}
