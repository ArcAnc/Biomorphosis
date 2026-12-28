/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.arcanc.biomorphosis.content.gui.framework.effect.EffectParameters;
import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiMaterial;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.system.MemoryUtil;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class GuiMeshRenderer implements AutoCloseable
{
	private static final int MAX_CACHED_MESHES = 32;
	private static int liveMeshes;
	private static final String[] BREATHING = names("Breathing", EffectParameters.MAX_BREATHING);
	private static final String[] MUSCLE = names("Muscles", EffectParameters.MAX_MUSCLES);
	private static final String[] MUSCLE_AXES = names("MuscleAxes", EffectParameters.MAX_MUSCLES);
	private static final String[] RIPPLE = names("Ripples", EffectParameters.MAX_RIPPLES);
	private static final String[] RIPPLE_SHAPE = names("RippleShapes", EffectParameters.MAX_RIPPLES);
	private final Map<GuiMesh.Resolution, VertexBuffer> meshes = new LinkedHashMap<>(16, 0.75f, true);
	private final Matrix4f modelView = new Matrix4f();
	private final GuiRenderState state = new GuiRenderState();
	private boolean rendering;
	private int generatedMeshes, drawCalls;

	private static String[] names(String prefix, int count)
	{
		String[] names = new String[count];
		for (int i = 0; i < count; i++)
			names[i] = prefix + "[" + i + "]";
		return names;
	}

	public void begin(GuiGraphics graphics)
	{
		RenderSystem.assertOnRenderThread();
		if (this.rendering)
			throw new IllegalStateException("Recursive GUI render scope");
		this.state.capture();
		this.rendering = true;
		this.drawCalls = 0;
		try
		{
			graphics.flush();
		}
		catch (RuntimeException | Error exception)
		{
			this.rendering = false;
			this.state.restore();
			throw exception;
		}
	}

	public void end(GuiGraphics graphics)
	{
		if (! this.rendering)
			return;
		try
		{
			graphics.flush();
		}
		finally
		{
			this.rendering = false;
			this.state.restore();
		}
	}

	public void draw(GuiGraphics graphics, GuiMaterial material, GuiMesh.Resolution resolution, GuiMesh.Uv uv, float width, float height, int tint, float alpha, EffectParameters effects, float offsetX, float offsetY, float domainWidth, float domainHeight)
	{
		if (! this.rendering)
			throw new IllegalStateException("Draw outside GUI render scope");
		if (! material.format().
				equals(DefaultVertexFormat.POSITION_TEX_COLOR))
			throw new IllegalArgumentException("GUI renderer requires POSITION_TEX_COLOR");
		graphics.flush();
		try
		{
			ShaderInstance shader = material.shader();
			boolean organic = shader != null;
			if (! organic)
				shader = GameRenderer.getPositionTexColorShader();
			if (shader == null)
				return;
			ShaderInstance selected = shader;
			RenderSystem.setShader(() -> selected);
			RenderSystem.setShaderTexture(0, material.texture());
			RenderSystem.disableDepthTest();
			RenderSystem.depthMask(false);
			RenderSystem.disableCull();
			RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
			if (material.blend() == GuiMaterial.Blend.OPAQUE)
				RenderSystem.disableBlend();
			else
			{
				RenderSystem.enableBlend();
				if (material.blend() == GuiMaterial.Blend.ADDITIVE)
					RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
				else
					RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
			}
			RenderSystem.setShaderColor(((tint >>> 16) & 255) / 255f, ((tint >>> 8) & 255) / 255f, (tint & 255) / 255f, (tint >>> 24) / 255f * alpha);
			this.modelView.set(RenderSystem.getModelViewMatrix()).
					mul(graphics.pose().
							last().
							pose());
			if (organic)
			{
				shader.safeGetUniform("ElementSize").
						set(width, height);
				shader.safeGetUniform("DeformationDomain").
						set(offsetX, offsetY, domainWidth, domainHeight);
				shader.safeGetUniform("UvRect").
						set(uv.minU(), uv.minV(), uv.maxU(), uv.maxV());
				uploadEffects(shader, effects, material.supportedEffects());
				material.upload(shader, effects);
			}
			else
			{
				drawFallback(graphics, uv, width, height);
				return;
			}
			GuiMesh.Resolution selectedResolution = effects.deformed() ? resolution : GuiMesh.Resolution.SIMPLE;
			VertexBuffer mesh = this.meshes.get(selectedResolution);
			if (mesh == null)
			{
				mesh = upload(new GuiMesh(1, 1, selectedResolution, GuiMesh.Uv.FULL));
				this.meshes.put(selectedResolution, mesh);
				this.generatedMeshes++;
				if (this.meshes.size() > MAX_CACHED_MESHES)
				{
					Iterator<Map.Entry<GuiMesh.Resolution, VertexBuffer>> iterator = this.meshes.entrySet().
							iterator();
					iterator.next().
							getValue().
							close();
					liveMeshes--;
					iterator.remove();
				}
			}
			mesh.bind();
			shader.setDefaultUniforms(VertexFormat.Mode.TRIANGLES, this.modelView, RenderSystem.getProjectionMatrix(), RenderHelper.mc().
					getWindow());
			shader.apply();
			mesh.draw();
			VertexBuffer.unbind();
			this.drawCalls++;
		}
		finally
		{
			this.state.restoreFixed();
		}
	}

	private void drawFallback(GuiGraphics graphics, GuiMesh.Uv uv, float width, float height)
	{
		Matrix4f pose = graphics.pose().
				last().
				pose();
		BufferBuilder buffer = Tesselator.getInstance().
				begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		buffer.addVertex(pose, 0, 0, 0).
				setUv(uv.minU(), uv.minV()).
				setColor(- 1);
		buffer.addVertex(pose, 0, height, 0).
				setUv(uv.minU(), uv.maxV()).
				setColor(- 1);
		buffer.addVertex(pose, width, height, 0).
				setUv(uv.maxU(), uv.maxV()).
				setColor(- 1);
		buffer.addVertex(pose, width, 0, 0).
				setUv(uv.maxU(), uv.minV()).
				setColor(- 1);
		BufferUploader.drawWithShader(buffer.buildOrThrow());
		this.drawCalls++;
	}

	public static void uploadEffects(ShaderInstance shader, EffectParameters packet, int mask)
	{
		shader.safeGetUniform("EffectCounts").
				set((mask & GuiMaterial.BREATHING) != 0 ? packet.breathingCount() : 0f, (mask & GuiMaterial.MUSCLE) != 0 ? packet.muscleCount() : 0f, (mask & GuiMaterial.RIPPLE) != 0 ? packet.rippleCount() : 0f, 0f);
		for (int i = 0; i < BREATHING.length; i++)
			vector(shader, BREATHING[i], packet.breathing(), i * 4);
		for (int i = 0; i < MUSCLE.length; i++)
		{
			vector(shader, MUSCLE[i], packet.muscles(), i * 8);
			vector(shader, MUSCLE_AXES[i], packet.muscles(), i * 8 + 4);
		}
		for (int i = 0; i < RIPPLE.length; i++)
		{
			vector(shader, RIPPLE[i], packet.ripples(), i * 8);
			vector(shader, RIPPLE_SHAPE[i], packet.ripples(), i * 8 + 4);
		}
	}

	private static void vector(ShaderInstance shader, String name, float[] data, int offset)
	{
		shader.safeGetUniform(name).
				set(data[offset], data[offset + 1], data[offset + 2], data[offset + 3]);
	}

	private static VertexBuffer upload(GuiMesh mesh)
	{
		VertexBuffer gpu = new VertexBuffer(VertexBuffer.Usage.STATIC);
		try (ByteBufferBuilder vertices = new ByteBufferBuilder(mesh.vertexCount() * 24); ByteBufferBuilder indices = new ByteBufferBuilder(mesh.indexCount() * 4))
		{
			long vertexData = vertices.reserve(mesh.vertexCount() * 24);
			for (int i = 0; i < mesh.vertexCount(); i++)
			{
				long p = vertexData + i * 24L;
				MemoryUtil.memPutFloat(p, mesh.x(i));
				MemoryUtil.memPutFloat(p + 4, mesh.y(i));
				MemoryUtil.memPutFloat(p + 8, 0);
				MemoryUtil.memPutFloat(p + 12, mesh.u(i));
				MemoryUtil.memPutFloat(p + 16, mesh.v(i));
				MemoryUtil.memPutInt(p + 20, - 1);
			}
			long indexData = indices.reserve(mesh.indexCount() * 4);
			for (int i = 0; i < mesh.indexCount(); i++)
				MemoryUtil.memPutInt(indexData + i * 4L, mesh.index(i));
			gpu.bind();
			gpu.upload(new MeshData(Objects.requireNonNull(vertices.build()), new MeshData.DrawState(DefaultVertexFormat.POSITION_TEX_COLOR, mesh.vertexCount(), mesh.indexCount(), VertexFormat.Mode.TRIANGLES, VertexFormat.IndexType.INT)));
			gpu.uploadIndexBuffer(Objects.requireNonNull(indices.build()));
			liveMeshes++;
			return gpu;
		}
		catch (RuntimeException | Error exception)
		{
			gpu.close();
			throw exception;
		}
		finally
		{
			VertexBuffer.unbind();
		}
	}

	public int cachedMeshes()
	{
		return this.meshes.size();
	}

	public static int liveMeshes()
	{
		return liveMeshes;
	}

	public int generatedMeshes()
	{
		return this.generatedMeshes;
	}

	public int drawCalls()
	{
		return this.drawCalls;
	}

	@Override
	public void close()
	{
		for (VertexBuffer mesh : this.meshes.values())
			mesh.close();
		liveMeshes -= this.meshes.size();
		this.meshes.clear();
	}
}
