/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

public class GuiWidgetElement extends GuiElement
{
	private final AbstractWidget widget;
	private final boolean interactive;
	private final BooleanSupplier animated;
	private boolean hovered;
	private double lastPointerX = Double.NaN, lastPointerY = Double.NaN;

	public GuiWidgetElement(AbstractWidget widget, boolean interactive, BooleanSupplier animated)
	{
		super(widget.getWidth(), widget.getHeight());
		this.widget = widget;
		this.widget.setPosition(0, 0);
		this.interactive = interactive;
		this.animated = animated;
	}

	@Override
	protected boolean interactive()
	{
		return this.interactive;
	}

	@Override
	public @Nullable GuiElement hoverHit(double x, double y)
	{
		return containsPoint(x, y) ? this : null;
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
		return this.widget.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return this.widget.mouseReleased(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy)
	{
		return this.widget.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public void update(double delta)
	{
		super.update(delta);
		GuiDocument document = this.document;
		if (this.hovered && document != null && (document.pointerX() != this.lastPointerX || document.pointerY() != this.lastPointerY))
		{
			this.lastPointerX = document.pointerX();
			this.lastPointerY = document.pointerY();
			invalidate();
		}
		else if (this.animated.getAsBoolean())
			invalidate();
	}

	@Override
	protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		GuiDocument document = this.document;
		double pointerX = document == null ? Double.NaN : document.pointerX();
		double pointerY = document == null ? Double.NaN : document.pointerY();
		boolean hovered = this.hovered && context.pointerInScissor(graphics);
		int mouseX = hovered ? (int) Math.floor(localX(pointerX, pointerY)) : -1;
		int mouseY = hovered ? (int) Math.floor(localY(pointerX, pointerY)) : -1;
		this.widget.setAlpha(opacity);
		if (hovered)
			GuiTooltips.withDocument(context, graphics, (int) pointerX, (int) pointerY, mouseX, mouseY,
					() -> this.widget.render(graphics, mouseX, mouseY, 0));
		else
			this.widget.render(graphics, mouseX, mouseY, 0);
	}
}
