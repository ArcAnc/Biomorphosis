/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiTransform;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2d;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class GuiRenderContext implements AutoCloseable
{
	private static @Nullable GuiRenderContext active;
	private @Nullable GuiGraphics activeGraphics;
	private final GuiMeshRenderer renderer = new GuiMeshRenderer();
	private final GuiTransform pointerTransform = new GuiTransform();
	private boolean closed;
	private @Nullable Consumer<GuiGraphics> tooltip;
	private int logicalWidth, logicalHeight;
	private double pointerX, pointerY;
	private boolean pixelViewport;
	private int viewportWidth, viewportHeight, clipDepth;
	private int[] clips = new int[32];

	public void pixelViewport(int width, int height)
	{
		if (width <= 0 || height <= 0 || this.clipDepth != 0)
			throw new IllegalArgumentException("Invalid offscreen viewport");
		this.pixelViewport = true;
		this.viewportWidth = width;
		this.viewportHeight = height;
	}

	public boolean offscreen()
	{
		return this.pixelViewport;
	}

	public GuiMeshRenderer renderer()
	{
		return this.renderer;
	}

	public static @Nullable GuiRenderContext active(GuiGraphics graphics)
	{
		return active != null && active.activeGraphics == graphics ? active : null;
	}

	public @Nullable Vector2d pointerInCurrentPose(GuiGraphics graphics)
	{
		if (active(graphics) != this || !Double.isFinite(this.pointerX) || !Double.isFinite(this.pointerY))
			return null;
		Matrix4f pose = graphics.pose().last().pose();
		this.pointerTransform.set(pose.m00(), pose.m01(), pose.m10(), pose.m11(), pose.m30(), pose.m31());
		if (!this.pointerTransform.invertible())
			return null;
		return new Vector2d(this.pointerTransform.localX(this.pointerX, this.pointerY), this.pointerTransform.localY(this.pointerX, this.pointerY));
	}

	public boolean pointerInScissor(GuiGraphics graphics)
	{
		return active(graphics) == this && Double.isFinite(this.pointerX) && Double.isFinite(this.pointerY) &&
				graphics.containsPointInScissor((int) Math.floor(this.pointerX), (int) Math.floor(this.pointerY));
	}

	public void render(GuiDocument document, GuiGraphics graphics)
	{
		if (this.closed)
			throw new IllegalStateException("GUI render context is closed");
		if (! document.enabled())
			return;
		document.updateTransforms();
		this.logicalWidth = (int) document.root().width.get();
		this.logicalHeight = (int) document.root().height.get();
		capturePointer(document, graphics);
		this.tooltip = null;
		this.renderer.begin(graphics);
		GuiRenderContext previous = active;
		active = this;
		this.activeGraphics = graphics;
		try
		{
			document.root().
					render(this, graphics, 1);
			if (this.tooltip != null)
				this.tooltip.accept(graphics);
		}
		finally
		{
			this.tooltip = null;
			this.activeGraphics = null;
			active = previous;
			this.renderer.end(graphics);
		}
	}

	private void capturePointer(GuiDocument document, GuiGraphics graphics)
	{
		double x = document.pointerX(), y = document.pointerY();
		if (!(x >= 0 && x < this.logicalWidth && y >= 0 && y < this.logicalHeight))
		{
			this.pointerX = Double.NaN;
			this.pointerY = Double.NaN;
			return;
		}
		Matrix4f pose = graphics.pose().last().pose();
		this.pointerX = pose.m00() * x + pose.m10() * y + pose.m30();
		this.pointerY = pose.m01() * x + pose.m11() * y + pose.m31();
	}

	public void tooltip(Font font, List<Component> lines, Optional<TooltipComponent> image, ItemStack item, int x, int y)
	{
		this.tooltip = graphics -> GuiTooltips.draw(graphics, font, lines, image, item, this.logicalWidth, this.logicalHeight, x, y);
	}

	public void pushClip(GuiGraphics graphics, float width, float height)
	{
		Matrix4f pose = graphics.pose().
				last().
				pose();
		float x0 = pose.m30(), x1 = pose.m00() * width + x0;
		float x2 = pose.m10() * height + x0, x3 = pose.m00() * width + x2;
		float y0 = pose.m31(), y1 = pose.m01() * width + y0;
		float y2 = pose.m11() * height + y0, y3 = pose.m01() * width + y2;
		graphics.flush();
		int left = (int) Math.floor(Math.min(Math.min(x0, x1), Math.min(x2, x3)));
		int top = (int) Math.floor(Math.min(Math.min(y0, y1), Math.min(y2, y3)));
		int right = (int) Math.ceil(Math.max(Math.max(x0, x1), Math.max(x2, x3)));
		int bottom = (int) Math.ceil(Math.max(Math.max(y0, y1), Math.max(y2, y3)));
		if (! this.pixelViewport)
		{
			graphics.enableScissor(left, top, right, bottom);
			return;
		}
		if ((this.clipDepth + 1) * 4 > this.clips.length)
			this.clips = Arrays.copyOf(this.clips, this.clips.length * 2);
		int previous = (this.clipDepth - 1) * 4;
		int offset = this.clipDepth++ * 4;
		this.clips[offset] = Math.max(left, previous < 0 ? 0 : this.clips[previous]);
		this.clips[offset + 1] = Math.max(top, previous < 0 ? 0 : this.clips[previous + 1]);
		this.clips[offset + 2] = Math.min(right, previous < 0 ? this.viewportWidth : this.clips[previous + 2]);
		this.clips[offset + 3] = Math.min(bottom, previous < 0 ? this.viewportHeight : this.clips[previous + 3]);
		applyPixelClip();
	}

	public void popClip(GuiGraphics graphics)
	{
		graphics.flush();
		if (! this.pixelViewport)
			graphics.disableScissor();
		else
		{
			if (this.clipDepth == 0)
				throw new IllegalStateException("Unbalanced GUI clip");
			this.clipDepth--;
			applyPixelClip();
		}
	}

	private void applyPixelClip()
	{
		if (this.clipDepth == 0)
			RenderSystem.disableScissor();
		else
		{
			int offset = (this.clipDepth - 1) * 4;
			RenderSystem.enableScissor(this.clips[offset], this.viewportHeight - this.clips[offset + 3], Math.max(0, this.clips[offset + 2] - this.clips[offset]), Math.max(0, this.clips[offset + 3] - this.clips[offset + 1]));
		}
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		this.renderer.close();
	}
}
