/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL43;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class VesselShaderRenderer
{
	private static @Nullable VesselShader shader;
	private static final RenderType LAYER = RenderType.create("biomorphosis_vessel", VesselMesh.FORMAT,
			VertexFormat.Mode.TRIANGLES, RenderType.SMALL_BUFFER_SIZE, false, false,
			RenderType.CompositeState.builder().
					setShaderState(new RenderStateShard.ShaderStateShard(() -> shader)).
					setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY).
					setWriteMaskState(RenderType.COLOR_WRITE).
					createCompositeState(false));
	private static final VesselRenderBatch BATCH = new VesselRenderBatch();
	private static final List<VesselRenderBatch.Draw> VISIBLE = new ArrayList<>();
	private static final Comparator<VesselRenderBatch.Draw> BACK_TO_FRONT =
			Comparator.comparingDouble(VesselRenderBatch.Draw :: distanceSquared).reversed();
	private static final Matrix4f VIEW = new Matrix4f();

	private VesselShaderRenderer()
	{
	}

	static void register(IEventBus modEventBus)
	{
		modEventBus.addListener(VesselShaderRenderer :: registerShader);
		modEventBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(
				(ResourceManagerReloadListener) resources -> VesselResourceColors.clear()));
	}

	private static void registerShader(RegisterShadersEvent event)
	{
		shader = null;
		if (!GL.getCapabilities().OpenGL43 || GL11.glGetInteger(GL43.GL_MAX_VERTEX_SHADER_STORAGE_BLOCKS) == 0)
			return;
		try
		{
			event.registerShader(new VesselShader(event.getResourceProvider()), program -> shader = (VesselShader)program);
		}
		catch (IOException exception)
		{
			Database.LOGGER.warn("Failed to load the vessel shader", exception);
		}
	}

	static boolean enqueue(VesselObject vessel, int color, boolean targeted, Vec3 camera)
	{
		if (shader == null)
			return false;
		VISIBLE.add(new VesselRenderBatch.Draw(vessel, color, targeted, vessel.bounds().getCenter().distanceToSqr(camera)));
		return true;
	}

	static void flush(RenderLevelStageEvent event, Vec3 camera, float partialTick)
	{
		VesselShaderRenderer.VesselShader program = shader;
		if (program == null || VISIBLE.isEmpty())
		{
			VISIBLE.clear();
			return;
		}

		ShaderInstance previousShader = RenderSystem.getShader();
		LAYER.setupRenderState();
		try
		{
			VIEW.set(RenderSystem.getModelViewMatrix()).mul(event.getPoseStack().last().pose());
			program.setDefaultUniforms(VertexFormat.Mode.TRIANGLES, VIEW, event.getProjectionMatrix(), RenderHelper.mc().getWindow());
			program.apply();
			VISIBLE.sort(BACK_TO_FRONT);
			BATCH.draw(VISIBLE, camera, partialTick);
		}
		finally
		{
			VertexBuffer.unbind();
			program.clear();
			LAYER.clearRenderState();
			RenderSystem.setShader(() -> previousShader);
			VISIBLE.clear();
		}
	}

	static void discard(UUID id)
	{
		BATCH.discard(id);
	}

	static void clear()
	{
		BATCH.close();
		VISIBLE.clear();
	}

	private static final class VesselShader extends ShaderInstance
	{
		private VesselShader(ResourceProvider resources) throws IOException
		{
			super(resources, Database.rl("vessel"), VesselMesh.FORMAT);
			if (GL43.glGetProgramResourceIndex(getId(), GL43.GL_SHADER_STORAGE_BLOCK, "VesselFrame") == -1)
			{
				close();
				throw new IOException("Vessel shader storage block is missing");
			}
		}
	}
}
