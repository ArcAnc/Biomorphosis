/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class AnimatedPanel extends TexturedElement
{
	@FunctionalInterface
	public interface Click
	{
		void accept(double x, double y);
	}

	@FunctionalInterface
	public interface Scroll
	{
		boolean accept(double x, double y, double horizontal, double vertical);
	}

	private @Nullable Click click;
	private @Nullable Scroll scroll;
	private @Nullable Consumer<Boolean> hover;
	private int clickButtons = 1, pressedButton = - 1;
	private boolean hovered;

	public AnimatedPanel(ResourceLocation texture, double width, double height)
	{
		super(texture, width, height);
	}

	public AnimatedPanel onClick(Click click)
	{
		this.click = click;
		return this;
	}

	public AnimatedPanel clickButtons(int... buttons)
	{
		int mask = 0;
		for (int button : buttons)
		{
			if (button < 0 || button > 7)
				throw new IllegalArgumentException("Mouse button must be in 0..7");
			mask |= 1 << button;
		}
		this.clickButtons = mask;
		return this;
	}

	public AnimatedPanel onHover(Consumer<Boolean> hover)
	{
		this.hover = hover;
		return this;
	}

	public AnimatedPanel onScroll(Scroll scroll)
	{
		this.scroll = scroll;
		return this;
	}

	public boolean pressed()
	{
		return this.pressedButton >= 0;
	}

	public boolean hovered()
	{
		return this.hovered;
	}

	@Override
	protected boolean interactive()
	{
		return this.click != null || this.scroll != null;
	}

	@Override
	protected boolean hoverable()
	{
		return super.hoverable() || this.hover != null;
	}

	@Override
	public boolean mousePressed(double x, double y, int button)
	{
		if (button < 0 || button > 7 || (this.clickButtons & 1 << button) == 0 || this.click == null)
			return false;
		if (this.pressedButton >= 0)
			return this.pressedButton == button;
		this.pressedButton = button;
		this.click.accept(x, y);
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		if (this.pressedButton < 0 || button != this.pressedButton)
			return false;
		this.pressedButton = - 1;
		return true;
	}

	@Override
	public void hover(boolean hovered)
	{
		if (this.hovered == hovered)
			return;
		this.hovered = hovered;
		if (this.hover != null)
			this.hover.accept(hovered);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		return this.scroll != null && this.scroll.accept(x, y, horizontal, vertical);
	}

	@Override
	public void pointerCancelled(int button)
	{
		if (button == this.pressedButton)
			this.pressedButton = - 1;
	}

	@Override
	protected void onClose()
	{
		try
		{
			super.onClose();
		}
		finally
		{
			this.pressedButton = - 1;
			this.hovered = false;
			this.click = null;
			this.scroll = null;
			this.hover = null;
		}
	}
}
