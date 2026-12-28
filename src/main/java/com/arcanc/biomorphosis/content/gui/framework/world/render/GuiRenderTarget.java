/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world.render;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderState;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.Objects;


public final class GuiRenderTarget implements AutoCloseable
{
	private static int liveTargets;
	private @Nullable GuiRenderContext context;
	private final GuiRenderState state = new GuiRenderState();
	private final Matrix4f projection = new Matrix4f(), previousProjection = new Matrix4f();
	private final int[] viewport = new int[4], colorMask = new int[4];
	private final float[] clearColor = new float[4];
	private @Nullable TextureTarget target;
	private @Nullable ByteBufferBuilder storage;
	private @Nullable GuiGraphics graphics;
	private int width, height, drawFramebuffer, readFramebuffer, allocations;
	private @Nullable VertexSorting previousSorting;
	private double clearDepth;
	private float fogStart;
	private boolean closed, rendering;
	private @Nullable GuiDocument renderedDocument;
	private long renderedRevision;
	private int renders;

	public int renders()
	{
		return this.renders;
	}

	public GuiRenderTarget(int width, int height)
	{
		resolution(width, height);
	}

	public void resolution(int width, int height)
	{
		if (this.closed || this.rendering)
			throw new IllegalStateException("Target is unavailable");
		if (width <= 0 || height <= 0 || width > 4096 || height > 4096)
			throw new IllegalArgumentException("GUI texture dimensions must be in [1, 4096]");
		this.width = width;
		this.height = height;
	}

	public int width()
	{
		return this.width;
	}

	public int height()
	{
		return this.height;
	}

	public int allocations()
	{
		return this.allocations;
	}

	public static int liveTargets()
	{
		return liveTargets;
	}

	public boolean ready()
	{
		return this.target != null && this.renderedDocument != null && ! this.closed;
	}

	public TextureTarget target()
	{
		if (! ready())
			throw new IllegalStateException("GUI target has not been rendered");
		return this.target;
	}

	public void render(GuiDocument document)
	{
		RenderSystem.assertOnRenderThread();
		if (this.closed || this.rendering)
			throw new IllegalStateException("Target is unavailable");
		if (! document.enabled())
			return;
		float logicalWidth = document.root().width.floatValue(), logicalHeight = document.root().height.floatValue();
		if (logicalWidth <= 0 || logicalHeight <= 0)
		{
			this.renderedDocument = null;
			return;
		}
		if (this.target != null && this.target.width == this.width && this.target.height == this.height && this.renderedDocument == document && this.renderedRevision == document.revision())
			return;
		long revision = document.revision();
		capture();
		this.rendering = true;
		boolean modelViewPushed = false, posePushed = false;
		try
		{
			RenderSystem.disableScissor();
			RenderSystem.colorMask(true, true, true, true);
			RenderSystem.depthMask(true);
			if (this.target == null)
			{
				this.target = new TextureTarget(this.width, this.height, true, Minecraft.ON_OSX);
				liveTargets++;
				this.allocations++;
				this.target.setFilterMode(GL11.GL_LINEAR);
				this.storage = new ByteBufferBuilder(16384);
				this.graphics = new GuiGraphics(Minecraft.getInstance(), MultiBufferSource.immediate(this.storage));
				this.context = new GuiRenderContext();
			}
			else if (this.target.width != this.width || this.target.height != this.height)
			{
				forgetOwnedBindings(this.target);
				this.target.resize(this.width, this.height, Minecraft.ON_OSX);
				this.allocations++;
			}
			this.target.setFilterMode(GL11.GL_LINEAR);
			this.target.setClearColor(0, 0, 0, 0);
			this.target.clear(Minecraft.ON_OSX);
			this.target.bindWrite(true);
			float far = ClientHooks.getGuiFarPlane();
			this.projection.setOrtho(0, this.width, this.height, 0, 1000, far);
			RenderSystem.setProjectionMatrix(this.projection, VertexSorting.ORTHOGRAPHIC_Z);
			RenderSystem.getModelViewStack().
					pushMatrix().
					translation(0, 0, 10000 - far);
			modelViewPushed = true;
			RenderSystem.applyModelViewMatrix();
			RenderSystem.setShaderColor(1, 1, 1, 1);
			// Vanilla item and font shaders must not inherit the surrounding world fog.
			FogRenderer.setupNoFog();
			GuiGraphics graphics = Objects.requireNonNull(this.graphics);
			graphics.pose().
					pushPose();
			posePushed = true;
			graphics.pose().
					scale(this.width / logicalWidth, this.height / logicalHeight, 1);
			GuiRenderContext context = Objects.requireNonNull(this.context);
			context.pixelViewport(this.width, this.height);
			context.render(document, graphics);
			this.renderedDocument = document;
			this.renderedRevision = revision;
			this.renders++;
		}
		finally
		{
			try
			{
				if (this.graphics != null)
					this.graphics.flush();
			}
			finally
			{
				if (posePushed)
					Objects.requireNonNull(this.graphics).
							pose().
							popPose();
				if (modelViewPushed)
				{
					RenderSystem.getModelViewStack().
							popMatrix();
					RenderSystem.applyModelViewMatrix();
				}
				this.rendering = false;
				restore();
			}
		}
	}

	private void capture()
	{
		this.state.capture();
		this.fogStart = RenderSystem.getShaderFogStart();
		this.drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		this.readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		GL11.glGetIntegerv(GL11.GL_VIEWPORT, this.viewport);
		GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, this.colorMask);
		GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, this.clearColor);
		this.clearDepth = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
		this.previousProjection.set(RenderSystem.getProjectionMatrix());
		this.previousSorting = RenderSystem.getVertexSorting();
	}

	private void restore()
	{
		RenderSystem.setProjectionMatrix(this.previousProjection, this.previousSorting);
		GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.drawFramebuffer);
		GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFramebuffer);
		RenderSystem.viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
		RenderSystem.colorMask(this.colorMask[0] != 0, this.colorMask[1] != 0, this.colorMask[2] != 0, this.colorMask[3] != 0);
		RenderSystem.clearColor(this.clearColor[0], this.clearColor[1], this.clearColor[2], this.clearColor[3]);
		GlStateManager._clearDepth(this.clearDepth);
		RenderSystem.setShaderFogStart(this.fogStart);
		this.state.restore();
	}

	/**
	 * Drop idle GPU/buffer resources while keeping the presentation reusable.
	 */
	public void release()
	{
		if (this.rendering)
			throw new IllegalStateException("Cannot dispose an active target");
		if (this.target != null)
		{
			capture();
			forgetOwnedBindings(this.target);
			try
			{
				this.target.destroyBuffers();
				liveTargets--;
			}
			finally
			{
				restore();
			}
		}
		if (this.context != null)
			this.context.close();
		if (this.storage != null)
			this.storage.close();
		this.target = null;
		this.context = null;
		this.storage = null;
		this.graphics = null;
		this.renderedDocument = null;
	}

	private void forgetOwnedBindings(TextureTarget target)
	{
		this.state.forgetTexture(target.getColorTextureId());
		this.state.forgetTexture(target.getDepthTextureId());
		if (this.drawFramebuffer == target.frameBufferId || this.readFramebuffer == target.frameBufferId)
		{
			RenderTarget main = Minecraft.getInstance().
					getMainRenderTarget();
			if (this.drawFramebuffer == target.frameBufferId)
				this.drawFramebuffer = main.frameBufferId;
			if (this.readFramebuffer == target.frameBufferId)
				this.readFramebuffer = main.frameBufferId;
			this.viewport[0] = this.viewport[1] = 0;
			this.viewport[2] = main.width;
			this.viewport[3] = main.height;
		}
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		release();
		this.closed = true;
	}
}
