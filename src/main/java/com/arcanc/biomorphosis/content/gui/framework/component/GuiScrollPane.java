/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleConsumer;

public final class GuiScrollPane extends GuiContainer
{
	private static final int BAR_WIDTH = 8;
	private static final double WHEEL_STEP = 24;

	private boolean horizontal;
	private final GuiContainer viewport;
	private final ScrollBar bar;
	private @Nullable GuiElement content;
	private DoubleConsumer listener = offset -> {};
	private double offset;

	public GuiScrollPane(double width, double height, int trackColor, int thumbColor)
	{
		this(width, height, (graphics, trackWidth, trackHeight, thumbTop, thumbHeight, opacity) ->
		{
			int top = (int) Math.floor(thumbTop);
			graphics.fill(2, 0, trackWidth, trackHeight, fade(trackColor, opacity));
			graphics.fill(2, top, trackWidth, (int) Math.ceil(thumbTop + thumbHeight), fade(thumbColor, opacity));
		});
	}

	public GuiScrollPane(double width, double height, ScrollbarStyle style)
	{
		super(width, height);
		this.viewport = add(new GuiContainer(contentWidth(), height).clip(true));
		this.bar = add(new ScrollBar(height, style));
		resize(width, height);
	}

	@FunctionalInterface
	public interface ScrollbarStyle
	{
		void draw(GuiGraphics graphics, int width, int height, double thumbTop, double thumbHeight, float opacity);
	}

	public void horizontal(boolean horizontal)
	{
		if (this.horizontal == horizontal)
			return;
		this.horizontal = horizontal;
		resize(this.width.get(), this.height.get());
	}

	public int contentWidth()
	{
		return Math.max(0, (int) this.width.get() - (this.horizontal ? 0 : BAR_WIDTH));
	}

	public int contentHeight()
	{
		return Math.max(0, (int) this.height.get() - (this.horizontal ? BAR_WIDTH : 0));
	}

	public void resize(double width, double height)
	{
		this.width.set(width);
		this.height.set(height);
		this.viewport.width.set(contentWidth());
		this.viewport.height.set(contentHeight());
		this.bar.position(this.horizontal ? 0 : contentWidth(), this.horizontal ? contentHeight() : 0);
		this.bar.width.set(this.horizontal ? width : BAR_WIDTH);
		this.bar.height.set(this.horizontal ? BAR_WIDTH : height);
		updateOffset(this.offset, false);
	}

	/** A flow container whose direct children may be skipped outside the viewport. */
	public GuiContainer flowContent(int width)
	{
		return new GuiContainer(width, 0)
		{
			@Override
			protected boolean visits(GuiElement child)
			{
				// Only cull top-left anchored, unrotated flow elements.
				if (!child.topLeftAligned())
					return true;
				double start = horizontal ? child.x.get() : child.y.get();
				double extent = horizontal ? child.width.get() * child.scaleX.get() : child.height.get() * child.scaleY.get();
				int visibleLength = horizontal ? contentWidth() : contentHeight();
				return extent < 0 || start + extent > offset && start < offset + visibleLength;
			}
		};
	}

	public void setContent(GuiElement content)
	{
		if (this.content != null)
			this.viewport.remove(this.content);
		this.content = this.viewport.add(content);
		updateOffset(this.offset, false);
	}

	public void onScroll(DoubleConsumer listener)
	{
		this.listener = listener;
	}

	public double scrollOffset()
	{
		return this.offset;
	}

	public double maxOffset()
	{
		return this.content == null ? 0 : Math.max(0, this.horizontal ? this.content.width.get() - this.width.get() : this.content.height.get() - this.height.get());
	}

	/** Applies an offset from the model without notifying the scroll listener. */
	public void scrollTo(double offset)
	{
		updateOffset(offset, false);
	}

	@Override
	protected boolean interactive()
	{
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		double delta = this.horizontal && horizontal != 0 ? horizontal : vertical;
		return delta != 0 && updateOffset(this.offset - delta * WHEEL_STEP, true);
	}

	private boolean updateOffset(double offset, boolean notify)
	{
		if (!Double.isFinite(offset))
			return false;
		double max = maxOffset();
		double clamped = Math.clamp(offset, 0, max);
		boolean changed = clamped != this.offset;
		this.offset = clamped;
		if (this.content != null)
			this.content.position(this.horizontal ? -clamped : 0, this.horizontal ? 0 : -clamped);
		boolean showBar = max > 0 && this.height.get() > 0;
		if (this.bar.visible() != showBar)
			this.bar.visible(showBar);
		if (changed)
		{
			invalidate();
			if (notify)
				this.listener.accept(clamped);
		}
		return changed;
	}

	private final class ScrollBar extends GuiElement
	{
		private final ScrollbarStyle style;
		private double grabOffset;
		private boolean dragging;

		private ScrollBar(double height, ScrollbarStyle style)
		{
			super(BAR_WIDTH, height);
			this.style = style;
		}

		private double thumbHeight()
		{
			double track = length();
			return Math.min(track, Math.max(10, track * track / (track + maxOffset())));
		}

		private double thumbTop()
		{
			double max = maxOffset();
			return max == 0 ? 0 : (length() - thumbHeight()) * offset / max;
		}

		@Override
		protected void draw(GuiGraphics graphics, float opacity)
		{
			if (horizontal)
			{
				graphics.pose().pushPose();
				try
				{
					graphics.pose().translate(0, BAR_WIDTH, 0);
					graphics.pose().mulPose(Axis.ZN.rotationDegrees(90));
					this.style.draw(graphics, BAR_WIDTH, (int) length(), thumbTop(), thumbHeight(), opacity);
				}
				finally
				{
					graphics.pose().popPose();
				}
			}
			else
				this.style.draw(graphics, BAR_WIDTH, (int) length(), thumbTop(), thumbHeight(), opacity);
		}

		@Override
		protected boolean interactive()
		{
			return true;
		}

		@Override
		public boolean mousePressed(double x, double y, int button)
		{
			if (button != 0 || maxOffset() <= 0)
				return false;
			double top = thumbTop();
			double thumb = thumbHeight();
			double point = horizontal ? x : y;
			this.grabOffset = point >= top && point < top + thumb ? point - top : thumb / 2;
			this.dragging = true;
			dragTo(point);
			return true;
		}

		@Override
		public boolean mouseDragged(double x, double y, int button, double dx, double dy)
		{
			if (!this.dragging || button != 0)
				return false;
			dragTo(horizontal ? x : y);
			return true;
		}

		@Override
		public boolean mouseReleased(double x, double y, int button)
		{
			boolean consumed = this.dragging && button == 0;
			pointerCancelled(button);
			return consumed;
		}

		@Override
		public void pointerCancelled(int button)
		{
			if (button == 0)
				this.dragging = false;
		}

		private double length()
		{
			return horizontal ? this.width.get() : this.height.get();
		}

		private void dragTo(double y)
		{
			double travel = length() - thumbHeight();
			if (travel > 0)
				updateOffset((y - this.grabOffset) * maxOffset() / travel, true);
		}
	}

	private static int fade(int argb, float opacity)
	{
		return argb & 0xffffff | Math.round((argb >>> 24) * opacity) << 24;
	}
}
