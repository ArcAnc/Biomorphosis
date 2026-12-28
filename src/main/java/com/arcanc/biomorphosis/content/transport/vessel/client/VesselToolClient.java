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
import com.arcanc.biomorphosis.content.network.packets.C2SVesselToolAction;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselPreview;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectRenderers;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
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
		if (confirm && preview != null && !preview.live() && previewing())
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
		preview = message.points().isEmpty() && !message.live() ? null : message;
		previewPath = message.points().size() > 1 ? new VesselPath(message.points(), message.radius()) : null;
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

	static boolean previewing()
	{
		Minecraft game = RenderHelper.mc();
		return preview != null && game.level == level && game.player != null && VesselTool.isWrench(game.player.getMainHandItem()) &&
				VesselTool.mode(game.player.getMainHandItem()) == (preview.live() || previewPath != null ?
						VesselTool.Mode.VESSEL : VesselTool.Mode.NODE);
	}

	private static void render(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || !previewing() || preview == null)
			return;

		MultiBufferSource.BufferSource buffers = RenderHelper.mc().renderBuffers().bufferSource();
		WorldObjectRenderers.Context context = new WorldObjectRenderers.Context(event.getPoseStack(), buffers,
				event.getCamera().getPosition(), false, event.getPartialTick().getGameTimeDeltaPartialTick(false));
		double radius = preview.radius();
		if (previewPath != null)
			VesselRenderers.tube(previewPath, preview.live() ? 0xa54ce593 : 0xb350dcff, context);
		else if (!preview.live())
			VesselRenderers.sphere(preview.points().getFirst(), radius, 0x9655e7bf, context);
		for (Vec3 marker : preview.waypoints())
			VesselRenderers.sphere(marker, radius * 1.4, 0xeaffd66b, context);
		if (preview.blocked().isPresent())
			VesselRenderers.sphere(preview.blocked().get(), radius * 1.6, 0xeeff514b, context);
		else if (preview.live() && previewPath != null && !preview.points().getLast().equals(preview.waypoints().getLast()))
			VesselRenderers.sphere(preview.points().getLast(), radius * 1.25, 0xd875ffbf, context);
		buffers.endBatch(RenderType.debugQuads());
	}
}
