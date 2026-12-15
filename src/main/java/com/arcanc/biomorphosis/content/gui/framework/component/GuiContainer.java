/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class GuiContainer extends GuiElement
{
	private final List<GuiElement> children = new ArrayList<>();
	private GuiElement @Nullable [] snapshot;
	private boolean clip;
	private int left, top, right, bottom;

	public GuiContainer(double width, double height)
	{
		super(width, height);
	}

	public GuiContainer clip(boolean clip)
	{
		this.clip = clip;
		invalidate();
		return this;
	}

	public <T extends GuiElement> T add(T child)
	{
		if (closed() || child.closed())
			throw new IllegalStateException("Cannot add to or reuse a closed GUI element");
		if (this.document != null && this.document.closed())
			throw new IllegalStateException("GUI document is closed");
		if (child.parent != null || child.document != null)
			throw new IllegalArgumentException("Element is already attached");
		for (GuiElement ancestor = this; ancestor != null; ancestor = ancestor.parent)
			if (ancestor == child)
				throw new IllegalArgumentException("Cyclic component tree");
		child.parent = this;
		this.children.add(child);
		this.snapshot = null;
		child.attach(this.document);
		sort();
		invalidate();
		return child;
	}

	public void remove(GuiElement child)
	{
		if (this.children.remove(child))
		{
			this.snapshot = null;
			child.parent = null;
			try
			{
				child.close();
			}
			finally
			{
				invalidate();
			}
		}
	}

	public void clear()
	{
		for (GuiElement child : childrenSnapshot())
			remove(child);
	}

	void sort()
	{
		this.children.sort(Comparator.comparingInt(GuiElement :: priority));
		this.snapshot = null;
	}

	private GuiElement[] childrenSnapshot()
	{
		if (this.snapshot == null)
			this.snapshot = this.children.toArray(new GuiElement[0]);
		return this.snapshot;
	}

	@Override
	public void attach(@Nullable GuiDocument document)
	{
		super.attach(document);
		for (GuiElement child : childrenSnapshot())
			if (child.parent == this)
				child.attach(document);
	}

	@Override
	public void update(double delta)
	{
		if (closed())
			return;
		GuiElement[] current = childrenSnapshot();
		super.update(delta);
		if (closed() || ! visible() || this.alpha.get() <= 0)
			return;
		for (GuiElement child : current)
			if (child.parent == this && visits(child))
				child.update(delta);
	}

	@Override
	public void updateTransform(GuiTransform parentTransform)
	{
		if (closed())
			return;
		GuiElement[] current = childrenSnapshot();
		super.updateTransform(parentTransform);
		double w = this.width.get(), h = this.height.get();
		double x0 = this.world.globalX(0, 0), x1 = this.world.globalX(w, 0), x2 = this.world.globalX(0, h), x3 = this.world.globalX(w, h);
		double y0 = this.world.globalY(0, 0), y1 = this.world.globalY(w, 0), y2 = this.world.globalY(0, h), y3 = this.world.globalY(w, h);
		this.left = Mth.floor(Math.min(Math.min(x0, x1), Math.min(x2, x3)));
		this.top = Mth.floor(Math.min(Math.min(y0, y1), Math.min(y2, y3)));
		this.right = Mth.ceil(Math.max(Math.max(x0, x1), Math.max(x2, x3)));
		this.bottom = Mth.ceil(Math.max(Math.max(y0, y1), Math.max(y2, y3)));
		for (GuiElement child : current)
			if (child.parent == this)
				child.updateTransform(this.world);
	}

	@Override
	protected void renderChildren(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		if (closed())
			return;
		GuiElement[] current = childrenSnapshot();
		boolean clipped = this.clip;
		if (clipped)
			context.pushClip(graphics, this.width.floatValue(), this.height.floatValue());
		try
		{
			for (GuiElement child : current)
			{
				if (child.parent != this || !visits(child))
					continue;
				child.render(context, graphics, opacity);
				graphics.flush();
			}
		}
		finally
		{
			if (clipped)
				context.popClip(graphics);
		}
	}

	protected boolean visits(GuiElement child)
	{
		return true;
	}

	@Override
	@Nullable
	public GuiElement hit(double x, double y)
	{
		return findHit(x, y, false);
	}

	@Override
	@Nullable
	public GuiElement hoverHit(double x, double y)
	{
		return findHit(x, y, true);
	}

	protected boolean hoverable()
	{
		return interactive();
	}

	@Nullable
	private GuiElement findHit(double x, double y, boolean hover)
	{
		if (closed() || ! visible() || this.width.get() <= 0 || this.height.get() <= 0 || this.alpha.get() <= 0 || ! this.world.invertible())
			return null;
		GuiElement[] current = childrenSnapshot();
		if (! this.clip || x >= this.left && y >= this.top && x < this.right && y < this.bottom)
			for (int i = current.length - 1; i >= 0; i--)
			{
				GuiElement child = current[i];
				if (child.parent != this)
					continue;
				GuiElement hit = hover ? child.hoverHit(x, y) : child.hit(x, y);
				if (hit != null && child.parent == this)
					return hit;
			}
		if (hover)
			return containsPoint(x, y) && hoverable() ? this : null;
		return super.hit(x, y);
	}

	@Override
	protected void onClose()
	{
		@Nullable Throwable failure = null;
		for (GuiElement child : childrenSnapshot())
			try
			{
				if (child.parent == this)
					remove(child);
			}
			catch (RuntimeException | Error exception)
			{
				if (failure == null)
					failure = exception;
				else if (failure != exception)
					failure.addSuppressed(exception);
			}

		if (failure instanceof RuntimeException exception)
			throw exception;
		if (failure instanceof Error error)
			throw error;
	}
}
