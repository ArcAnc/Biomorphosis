/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.renderer.ShaderInstance;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.*;

public final class GuiRenderState
{
	private boolean blend, depth, cull, depthMask, scissor;
	private int srcRgb, dstRgb, srcAlpha, dstAlpha, equationRgb, equationAlpha;
	private int activeTexture, vao, arrayBuffer, program, depthFunction;
	private final int[] textureBindings = new int[12], shaderTextures = new int[12], scissorBox = new int[4];
	private final float[] color = new float[4];
	private @Nullable ShaderInstance shader;

	public void capture()
	{
		this.blend = GL11.glIsEnabled(GL11.GL_BLEND);
		this.depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		this.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		this.depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		this.depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		this.srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
		this.dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
		this.srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
		this.dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
		this.equationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
		this.equationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
		this.scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
		GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, this.scissorBox);
		this.activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		for (int i = 0; i < this.textureBindings.length; i++)
		{
			RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
			this.textureBindings[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
			this.shaderTextures[i] = RenderSystem.getShaderTexture(i);
		}
		RenderSystem.activeTexture(this.activeTexture);
		this.shader = RenderSystem.getShader();
		this.program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		this.vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		this.arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
		System.arraycopy(RenderSystem.getShaderColor(), 0, this.color, 0, 4);
	}

	public void restore()
	{
		ShaderInstance current = RenderSystem.getShader();
		if (current != null)
			current.clear();
		RenderSystem.setShader(() -> this.shader);
		if (this.shader != null && this.shader.getId() == this.program)
			this.shader.apply();
		else
			GlStateManager._glUseProgram(this.program);

		for (int i = 0; i < this.textureBindings.length; i++)
		{
			RenderSystem.setShaderTexture(i, this.shaderTextures[i]);
			RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
			RenderSystem.bindTexture(this.textureBindings[i]);
		}
		RenderSystem.activeTexture(this.activeTexture);
		restoreFixed();
		RenderSystem.enableScissor(this.scissorBox[0], this.scissorBox[1], this.scissorBox[2], this.scissorBox[3]);
		if (! this.scissor)
			RenderSystem.disableScissor();
		VertexBuffer.unbind();
		GlStateManager._glBindVertexArray(this.vao);
		GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, this.arrayBuffer);
	}

	/**
	 * Deleted owned textures must not be resurrected by restoring a captured binding.
	 */
	public void forgetTexture(int texture)
	{
		if (texture <= 0)
			return;
		for (int i = 0; i < this.textureBindings.length; i++)
		{
			if (this.textureBindings[i] == texture)
				this.textureBindings[i] = 0;
			if (this.shaderTextures[i] == texture)
				this.shaderTextures[i] = 0;
		}
	}

	public void restoreFixed()
	{
		RenderSystem.setShaderColor(this.color[0], this.color[1], this.color[2], this.color[3]);
		if (this.blend)
			RenderSystem.enableBlend();
		else
			RenderSystem.disableBlend();
		if (this.depth)
			RenderSystem.enableDepthTest();
		else
			RenderSystem.disableDepthTest();
		if (this.cull)
			RenderSystem.enableCull();
		else
			RenderSystem.disableCull();
		RenderSystem.depthMask(this.depthMask);
		RenderSystem.depthFunc(this.depthFunction);
		RenderSystem.blendFuncSeparate(this.srcRgb, this.dstRgb, this.srcAlpha, this.dstAlpha);
		GL20.glBlendEquationSeparate(this.equationRgb, this.equationAlpha);
	}
}
