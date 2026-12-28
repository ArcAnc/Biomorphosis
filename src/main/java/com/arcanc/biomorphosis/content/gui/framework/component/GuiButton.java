/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class GuiButton extends GuiElement
{
	private final Font font;
	private final Component label;
	private final int background, highlight, foreground;
	private final Runnable action;
	private boolean hovered, selected;
	private @Nullable BooleanSupplier selection;

	public GuiButton(Font font, Component label, int width, int height, int background, int highlight, int foreground, Runnable action)
	{
		super(width, height);
		this.font = font;
		this.label = label;
		this.background = background;
		this.highlight = highlight;
		this.foreground = foreground;
		this.action = action;
	}

	public void selected(boolean selected)
	{
		if (this.selected == selected)
			return;
		this.selected = selected;
		invalidate();
	}

	public void selectedWhen(BooleanSupplier selection)
	{
		this.selection = selection;
	}

	@Override
	public void update(double delta)
	{
		super.update(delta);
		if (this.selection != null)
			selected(this.selection.getAsBoolean());
	}

	@Override
	protected boolean interactive()
	{
		return true;
	}

	@Override
	public void hover(boolean hovered)
	{
		this.hovered = hovered;
		invalidate();
	}

	@Override
	public boolean mousePressed(double x, double y, int button)
	{
		if (button != 0)
			return false;
		this.action.run();
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return button == 0;
	}

	@Override
	protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		int width = (int) this.width.get(), height = (int) this.height.get();
		int color = this.hovered || this.selected ? this.highlight : this.background;
		graphics.fill(0, 0, width, height, fade(color, opacity));
		FormattedCharSequence text = Language.getInstance().getVisualOrder(this.font.substrByWidth(this.label, Math.max(0, width - 8)));
		graphics.drawString(this.font, text, 4,
				(height - this.font.lineHeight) / 2, fade(this.foreground, opacity), false);
		if (this.hovered && this.document != null && this.font.width(this.label) > width - 8)
			context.tooltip(this.font, List.of(this.label), Optional.empty(), ItemStack.EMPTY,
					(int) this.document.pointerX(), (int) this.document.pointerY());
	}

	private static int fade(int argb, float opacity)
	{
		return argb & 0xffffff | Math.round((argb >>> 24) * opacity) << 24;
	}
}
