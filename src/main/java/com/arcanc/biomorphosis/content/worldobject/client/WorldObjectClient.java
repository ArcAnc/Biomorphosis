/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject.client;

import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiClient;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SWorldObjectAction;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.client.ReceptorInspection;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.client.VesselRenderers;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectIndex;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectRaycast;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class WorldObjectClient
{
	private static final int RENDER_DISTANCE = 128;
	private static @Nullable ClientLevel level;
	private static boolean removingReceptor;
	private static WorldObjectIndex index = new WorldObjectIndex();

	private WorldObjectClient()
	{
	}

	public static void register(IEventBus modEventBus)
	{
		NeoForge.EVENT_BUS.addListener(WorldObjectClient :: render);
		NeoForge.EVENT_BUS.addListener(WorldObjectClient :: releaseAttack);
		NeoForge.EVENT_BUS.addListener(EventPriority.LOW, WorldObjectClient :: interact);
		NeoForge.EVENT_BUS.addListener(WorldObjectClient :: logout);
		NeoForge.EVENT_BUS.addListener(WorldObjectClient :: respawn);
		NeoForge.EVENT_BUS.addListener(WorldObjectClient :: unload);
	}

	public static void receive(ResourceLocation dimension, UUID id, Optional<WorldObjectSnapshot> snapshot)
	{
		ClientLevel current = RenderHelper.mc().level;
		if (current == null || !current.dimension().location().equals(dimension))
			return;
		if (level != current)
		{
			clear();
			level = current;
		}
		if (snapshot.isEmpty())
		{
			index.remove(id);
			VesselRenderers.discard(id);
		}
		else if (snapshot.get().id().equals(id))
			index.put(snapshot.get());
	}

	private static void render(RenderLevelStageEvent event)
	{
		Minecraft game = RenderHelper.mc();
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null || game.level != level)
			return;
		Vec3 camera = event.getCamera().getPosition();
		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		Optional<WorldObjectRaycast.Hit> hit = game.player == null ? Optional.empty() : pick(game, game.player, partial);
		MultiBufferSource.BufferSource buffers = game.renderBuffers().bufferSource();
		for (WorldObjectSnapshot snapshot : index.query(new AABB(camera, camera).inflate(RENDER_DISTANCE)))
		{
			WorldObject object = snapshot.object();
			AABB bounds = object instanceof VesselObject vessel ? VesselRenderers.renderBounds(vessel) : object.bounds();
			if (object instanceof ReceptorObject)
				bounds = bounds.inflate(ReceptorObject.RADIUS);
			if (event.getFrustum().isVisible(bounds))
			{
				boolean targeted = hit.isPresent() && hit.get().snapshot().id().equals(snapshot.id());
				WorldObjectRenderers.Context context = new WorldObjectRenderers.Context(event.getPoseStack(), buffers, camera, targeted, partial);
				WorldObjectRenderers.render(object, context);
				if (targeted && game.player != null && !game.options.hideGui && game.screen == null &&
						(VesselTool.isWrench(game.player.getMainHandItem()) || VesselTool.isWrench(game.player.getOffhandItem())))
					if (object instanceof VesselObject vessel)
						VesselRenderers.direction(vessel, hit.orElseThrow().position(), context);
					else if (object instanceof ReceptorObject receptor)
						VesselRenderers.links(receptor, snapshot, level, index, context);
			}
		}
		buffers.endBatch(RenderType.lines());
		buffers.endBatch(RenderType.debugQuads());
		VesselRenderers.flush(event, buffers, camera, partial);
	}

	private static void releaseAttack(ClientTickEvent.Post event)
	{
		if (removingReceptor && !RenderHelper.mc().options.keyAttack.isDown())
			removingReceptor = false;
	}

	private static void interact(InputEvent.InteractionKeyMappingTriggered event)
	{
		Minecraft game = RenderHelper.mc();
		LocalPlayer player = game.player;
		if (player == null || player.isSpectator() || level == null || game.level != level || game.screen != null)
			return;

		// A held attack can fire again after the server removes the receptor under the crosshair.
		if (event.isAttack() && removingReceptor)
		{
			event.setCanceled(true);
			event.setSwingHand(false);
			return;
		}

		Optional<WorldObjectRaycast.Hit> hit = pick(game, player, 1);
		if (hit.isEmpty() || !(hit.get().snapshot().object() instanceof WorldObject.Interactable object))
			return;

		WorldObject.Action action;
		if (event.isPickBlock())
			action = WorldObject.Action.SELECT;
		else if (event.isAttack())
			action = WorldObject.Action.DESTROY;
		else if (event.isUseItem())
			action = player.isShiftKeyDown() ? WorldObject.Action.EDIT : WorldObject.Action.USE;
		else
			return;

		if (!object.accepts(action, player.getMainHandItem(), player.registryAccess()))
			return;
		event.setCanceled(true);
		event.setSwingHand(false);
		if (event.getHand() == InteractionHand.MAIN_HAND)
		{
			if (action == WorldObject.Action.DESTROY && object instanceof ReceptorObject)
				removingReceptor = true;
			WorldObjectSnapshot target = hit.get().snapshot();
			NetworkEngine.sendToServer(new C2SWorldObjectAction(level.dimension().location(), target.id(), target.revision(), action));
		}
	}

	public static List<WorldObjectSnapshot> query(AABB bounds)
	{
		return index.query(bounds);
	}

	public static Optional<WorldObjectRaycast.Hit> pick(Minecraft game, LocalPlayer player, float partialTick)
	{
		if (level == null || game.level != level)
			return Optional.empty();
		Optional<WorldObjectRaycast.Hit> hit = WorldObjectRaycast.pick(index, player, partialTick, snapshot -> true);
		if (game.hitResult != null && game.hitResult.getType() == HitResult.Type.ENTITY && hit.isPresent())
		{
			Vec3 eye = player.getEyePosition(partialTick);
			if (eye.distanceToSqr(game.hitResult.getLocation()) <= eye.distanceToSqr(hit.get().position()))
				return Optional.empty();
		}
		return hit;
	}

	private static void logout(ClientPlayerNetworkEvent.LoggingOut event)
	{
		clear();
	}

	private static void respawn(ClientPlayerNetworkEvent.Clone event)
	{
		clear();
	}

	private static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() == level)
			clear();
	}

	private static void clear()
	{
		level = null;
		removingReceptor = false;
		index = new WorldObjectIndex();
		ReceptorInspection.clear();
		VesselRenderers.clear();
	}
}
