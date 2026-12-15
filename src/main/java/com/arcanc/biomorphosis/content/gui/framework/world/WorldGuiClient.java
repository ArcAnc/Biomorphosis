/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber (modid = Database.MOD_ID, value = Dist.CLIENT)
public final class WorldGuiClient
{
	private WorldGuiClient()
	{
	}

	@SubscribeEvent
	public static void render(RenderLevelStageEvent event)
	{
		Minecraft mc = RenderHelper.mc();
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && mc.level != null)
		{
			WorldGuiManager.get().
					render(mc.level, event);
			WorldGuiInputClient.refresh(event.getCamera(), event.getPartialTick().
					getGameTimeDeltaPartialTick(false));
		}
	}

	@SubscribeEvent
	public static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ClientLevel level)
			RenderHelper.mc().
					execute(() -> WorldGuiManager.get().
							unload(level));
	}

	@SubscribeEvent
	public static void logout(ClientPlayerNetworkEvent.LoggingOut event)
	{
		RenderHelper.mc().
				execute(() -> WorldGuiManager.get().
						close());
	}

	@SubscribeEvent
	public static void chunkUnloaded(ChunkEvent.Unload event)
	{
		if (event.getLevel() instanceof ClientLevel level)
			RenderHelper.mc().
					execute(() -> WorldGuiManager.get().
							unloadChunk(level, event.getChunk().
									getPos()));
	}

	public static void invalidateResources()
	{
		GuiDocument.resourcesChanged();
		WorldGuiManager.get().invalidateContent();
	}

	@EventBusSubscriber (modid = Database.MOD_ID, value = Dist.CLIENT)
	public static final class Reload
	{
		private Reload()
		{
		}

		@SubscribeEvent
		public static void register(RegisterClientReloadListenersEvent event)
		{
			event.registerReloadListener((ResourceManagerReloadListener) resources -> RenderHelper.mc().execute(WorldGuiClient :: invalidateResources));
		}
	}
}
