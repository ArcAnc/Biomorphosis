/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.shader;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

@EventBusSubscriber (modid = Database.MOD_ID, value = Dist.CLIENT)
public final class GuiShaders
{
	private static @Nullable ShaderInstance organic, breathing, world;

	@Nullable
	public static ShaderInstance world()
	{
		return world;
	}

	private GuiShaders()
	{
	}

	@Nullable
	public static ShaderInstance organic()
	{
		return organic;
	}

	@Nullable
	public static ShaderInstance breathing()
	{
		return breathing;
	}

	@SubscribeEvent
	public static void register(RegisterShadersEvent event)
	{
		organic = breathing = world = null;
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(), Database.rl("world_gui"), DefaultVertexFormat.POSITION_TEX_COLOR), shader -> world = shader);
		}
		catch (IOException | RuntimeException exception)
		{
			LogUtils.getLogger().
					error("World GUI shader unavailable; using vanilla textured shader", exception);
		}
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(), Database.rl("gui_organic"), DefaultVertexFormat.POSITION_TEX_COLOR), shader -> organic = shader);
		}
		catch (IOException | RuntimeException exception)
		{
			LogUtils.getLogger().
					error("GUI organic shader unavailable; using undeformed GUI surfaces", exception);
		}
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(), Database.rl("gui_breathing"), DefaultVertexFormat.POSITION_TEX_COLOR), shader -> breathing = shader);
		}
		catch (IOException | RuntimeException exception)
		{
			LogUtils.getLogger().
					error("GUI breathing shader unavailable; using undeformed GUI surfaces", exception);
		}
	}
}
