/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2STransportSourceChoice;
import com.arcanc.biomorphosis.content.network.packets.C2SVesselToolAction;
import com.arcanc.biomorphosis.content.network.packets.S2CTransportSourceChoice;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselPreview;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectRenderers;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class VesselToolClient
{
	private static final KeyMapping MODE = key(Database.HotKeys.CONSTRUCTION_MODE, GLFW.GLFW_KEY_V);
	private static final KeyMapping BUILD = key(Database.HotKeys.CONSTRUCTION_CONFIRM, GLFW.GLFW_KEY_ENTER);
	private static final KeyMapping CLEAR = key(Database.HotKeys.CONSTRUCTION_CLEAR, GLFW.GLFW_KEY_BACKSPACE);

	private static @Nullable ClientLevel level;
	private static @Nullable S2CVesselPreview preview;
	private static @Nullable VesselPath previewPath;

	private VesselToolClient()
	{
	}

	public static void init(IEventBus modBus)
	{
		modBus.addListener(VesselToolClient :: keys);
		NeoForge.EVENT_BUS.addListener(VesselToolClient :: tick);
		NeoForge.EVENT_BUS.addListener(VesselToolClient :: render);
		NeoForge.EVENT_BUS.addListener(VesselToolClient :: unload);
	}

	private static KeyMapping key(String translationKey, int code)
	{
		return new KeyMapping(translationKey, KeyConflictContext.IN_GAME,
				InputConstants.Type.KEYSYM, code, Database.HotKeys.CATEGORY);
	}

	private static void keys(RegisterKeyMappingsEvent event)
	{
		event.register(MODE);
		event.register(BUILD);
		event.register(CLEAR);
	}

	private static void tick(ClientTickEvent.Post event)
	{
		Minecraft game = RenderHelper.mc();
		boolean cycle = MODE.consumeClick();
		boolean confirm = BUILD.consumeClick();
		boolean clear = CLEAR.consumeClick();
		if (game.player == null || game.screen != null || !VesselTool.isWrench(game.player.getMainHandItem()))
			return;
		if (cycle)
			NetworkEngine.sendToServer(new C2SVesselToolAction((byte)0));
		if (confirm && preview != null && level == game.level)
			NetworkEngine.sendToServer(new C2SVesselToolAction((byte)1));
		if (clear && VesselTool.mode(game.player.getMainHandItem()) != VesselTool.Mode.NORMAL)
			NetworkEngine.sendToServer(new C2SVesselToolAction((byte)2));
	}

	public static void receive(S2CVesselPreview message)
	{
		ClientLevel current = RenderHelper.mc().level;
		if (current == null || !current.dimension().location().equals(message.dimension()))
			return;
		level = current;
		preview = message.points().isEmpty() ? null : message;
		previewPath = message.points().size() > 1 ? new VesselPath(message.points(), message.radius()) : null;
	}

	public static void chooseTransportSource(S2CTransportSourceChoice message)
	{
		var game = RenderHelper.mc();
		if (game.player == null || game.level == null || game.screen != null ||
				!game.level.dimension().equals(message.source().dimension()) ||
				!VesselTool.isWrench(game.player.getMainHandItem()) ||
				VesselTool.mode(game.player.getMainHandItem()) != VesselTool.Mode.TRANSPORT)
			return;
		game.setScreen(new ConfirmScreen(items ->
		{
			NetworkEngine.sendToServer(new C2STransportSourceChoice(message.source(), message.face(), !items));
			game.setScreen(null);
		}, Component.translatable(Database.GUI.Peristalsis.SOURCE_CHOICE), Component.empty(),
				Component.translatable(Database.GUI.Receptors.ITEM), Component.translatable(Database.GUI.Receptors.FLUID))
		{
			@Override
			public boolean keyPressed(int key, int scanCode, int modifiers)
			{
				if (key != GLFW.GLFW_KEY_ESCAPE)
					return super.keyPressed(key, scanCode, modifiers);
				onClose();
				return true;
			}

			@Override
			public boolean isPauseScreen()
			{
				return false;
			}
		});
	}

	private static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() == level)
		{
			level = null;
			preview = null;
			previewPath = null;
		}
	}

	private static void render(RenderLevelStageEvent event)
	{
		Minecraft game = RenderHelper.mc();
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || game.level != level ||
				preview == null || game.player == null || !VesselTool.isWrench(game.player.getMainHandItem()) ||
				VesselTool.mode(game.player.getMainHandItem()) == VesselTool.Mode.NORMAL)
			return;

		var buffers = game.renderBuffers().bufferSource();
		WorldObjectRenderers.Context context = new WorldObjectRenderers.Context(event.getPoseStack(), buffers,
				event.getCamera().getPosition(), false, event.getPartialTick().getGameTimeDeltaPartialTick(false));
		int color = 0x9655e7bf;
		if (previewPath == null)
			VesselRenderers.sphere(preview.points().getFirst(), preview.radius(), color, context);
		else
			VesselRenderers.tube(previewPath, color, context);
		buffers.endBatch(RenderType.debugQuads());
	}
}
