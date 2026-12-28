/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world.render;

import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiMeshRenderer;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderState;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiMaterial;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiShaders;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiInstance;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.SurfaceMesh;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.*;

public final class WorldGuiRenderer implements AutoCloseable
{
	private static final int MAX_GRIDS = 16;
	private static final float MIN_OPACITY = 0.001f;
	private static int liveMeshes;
	private final GuiRenderState state = new GuiRenderState();
	private final Matrix4f pose = new Matrix4f(), modelView = new Matrix4f();
	private final Map<GuiMesh.Resolution, Grid> grids = new LinkedHashMap<>(16, 0.75f, true);
	private final Map<SurfaceMesh, Fallback> fallbacks = new IdentityHashMap<>();
	private final Set<SurfaceMesh> usedFallbacks = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Vector3d vertex = new Vector3d();
	private int drawCalls, uploads;

	public int drawCalls()
	{
		return this.drawCalls;
	}

	public int uploads()
	{
		return this.uploads;
	}

	public static int liveMeshes()
	{
		return liveMeshes;
	}

	public void render(List<WorldGuiInstance> instances, RenderLevelStageEvent event)
	{
		render(instances, event, GuiShaders.world());
	}

	public void render(List<WorldGuiInstance> instances, RenderLevelStageEvent event, @Nullable ShaderInstance shader)
	{
		this.drawCalls = 0;
		if (instances.isEmpty())
		{
			close();
			return;
		}
		this.state.capture();
		this.usedFallbacks.clear();
		try
		{
			for (WorldGuiInstance instance : instances)
				if (instance.opacity() >= MIN_OPACITY)
					instance.presentation().
							render(instance.document());
			boolean curvedShader = shader != null;
			if (shader == null)
				shader = GameRenderer.getPositionTexColorShader();
			if (shader == null)
				return;
			ShaderInstance selected = shader;
			RenderSystem.setShader(() -> selected);
			RenderSystem.setShaderColor(1, 1, 1, 1);
			RenderSystem.enableDepthTest();
			RenderSystem.depthFunc(GL11.GL_LEQUAL);
			RenderSystem.depthMask(true);
			RenderSystem.disableCull();
			RenderSystem.enableBlend();
			RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
			RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
			for (WorldGuiInstance instance : instances)
			{
				float opacity = instance.opacity();
				if (opacity < MIN_OPACITY || ! instance.presentation().
						ready())
					continue;
				float rgb = curvedShader ? 1 : opacity;
				RenderSystem.setShaderColor(rgb, rgb, rgb, opacity);
				SurfaceMesh surface = instance.surface().
						visualGeometry();
				Grid grid = grid(surface.resolution());
				VertexBuffer buffer = curvedShader ? grid.buffer : fallback(surface, grid.topology);
				instance.transform().
						matrix(event.getCamera().
								getPosition(), this.pose);
				this.modelView.set(event.getModelViewMatrix()).
						mul(this.pose);
				RenderSystem.setShaderTexture(0, instance.presentation().
						target().
						getColorTextureId());
				if (curvedShader)
				{
					shader.safeGetUniform("SurfaceSize").
							set(surface.width(), surface.height());
					shader.safeGetUniform("SurfaceCurve").
							set(surface.curvature(), surface.vertical() ? 1f : 0f);
					shader.safeGetUniform("SurfaceLogicalSize").
							set((float) instance.document().
									root().width.get(), (float) instance.document().
									root().height.get());
					shader.safeGetUniform("SurfaceRelief").
							set(instance.effects().
									relief());
					GuiMeshRenderer.uploadEffects(shader, instance.effects().
							parameters(), GuiMaterial.ALL_EFFECTS);
				}
				buffer.bind();
				shader.setDefaultUniforms(VertexFormat.Mode.TRIANGLES, this.modelView, event.getProjectionMatrix(), Minecraft.getInstance().
						getWindow());
				shader.apply();
				buffer.draw();
				VertexBuffer.unbind();
				this.drawCalls++;
			}
		}
		finally
		{
			this.fallbacks.entrySet().
					removeIf(entry ->
					{
						if (this.usedFallbacks.contains(entry.getKey()))
							return false;
						entry.getValue().
								close();
						return true;
					});
			this.usedFallbacks.clear();
			this.state.restore();
		}
	}

	private Grid grid(GuiMesh.Resolution resolution)
	{
		Grid result = this.grids.get(resolution);
		if (result != null)
			return result;
		GuiMesh topology = new GuiMesh(1, 1, resolution, GuiMesh.Uv.FULL);
		VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
		try
		{
			upload(buffer, topology, null);
		}
		catch (RuntimeException | Error exception)
		{
			buffer.close();
			throw exception;
		}
		liveMeshes++;
		result = new Grid(topology, buffer);
		this.grids.put(resolution, result);
		if (this.grids.size() > MAX_GRIDS)
		{
			Iterator<Map.Entry<GuiMesh.Resolution, WorldGuiRenderer.Grid>> iterator = this.grids.entrySet().
					iterator();
			iterator.next().
					getValue().
					close();
			iterator.remove();
		}
		return result;
	}

	private VertexBuffer fallback(SurfaceMesh surface, GuiMesh topology)
	{
		this.usedFallbacks.add(surface);
		Fallback result = this.fallbacks.get(surface);
		if (result == null)
		{
			result = new Fallback();
			this.fallbacks.put(surface, result);
			liveMeshes++;
		}
		if (result.revision != surface.revision())
		{
			upload(result.buffer, topology, surface);
			result.revision = surface.revision();
		}
		return result.buffer;
	}

	private void upload(VertexBuffer buffer, GuiMesh topology, @Nullable SurfaceMesh surface)
	{
		BufferBuilder vertices = Tesselator.getInstance().
				begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int i = 0; i < topology.indexCount(); i++)
		{
			int index = topology.index(i);
			if (surface == null)
				this.vertex.set(topology.x(index) - 0.5, 0.5 - topology.y(index), 0);
			else
				surface.vertex(index, this.vertex);
			vertices.addVertex((float) this.vertex.x, (float) this.vertex.y, (float) this.vertex.z).
					setUv(topology.u(index), 1 - topology.v(index)).
					setColor(- 1);
		}
		buffer.bind();
		try
		{
			buffer.upload(vertices.buildOrThrow());
			this.uploads++;
		}
		finally
		{
			VertexBuffer.unbind();
		}
	}

	@Override
	public void close()
	{
		for (Grid grid : this.grids.values())
			grid.close();
		this.grids.clear();
		for (Fallback fallback : this.fallbacks.values())
			fallback.close();
		this.fallbacks.clear();
		this.usedFallbacks.clear();
		this.drawCalls = 0;
	}

	private record Grid(GuiMesh topology, VertexBuffer buffer) implements AutoCloseable
	{
		@Override
		public void close()
		{
			this.buffer.close();
			liveMeshes--;
		}
	}

	private static final class Fallback implements AutoCloseable
	{
		private final VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
		private long revision;

		@Override
		public void close()
		{
			this.buffer.close();
			liveMeshes--;
		}
	}
}
