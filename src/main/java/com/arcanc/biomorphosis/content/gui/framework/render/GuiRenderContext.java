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
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.Arrays;

public final class GuiRenderContext implements AutoCloseable
{
	private final GuiMeshRenderer renderer = new GuiMeshRenderer();
	private boolean closed;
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

	public GuiMeshRenderer renderer()
	{
		return this.renderer;
	}

	public void render(GuiDocument document, GuiGraphics graphics)
	{
		if (this.closed)
			throw new IllegalStateException("GUI render context is closed");
		if (! document.enabled())
			return;
		document.updateTransforms();
		this.renderer.begin(graphics);
		try
		{
			document.root().
					render(this, graphics, 1);
		}
		finally
		{
			this.renderer.end(graphics);
		}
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
