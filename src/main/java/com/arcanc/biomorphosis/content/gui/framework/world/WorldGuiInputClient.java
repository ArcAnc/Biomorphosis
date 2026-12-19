/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;


public final class WorldGuiInputClient
{
	private static final WorldGuiRaycast RAYCAST = new WorldGuiRaycast();
	private static int consumedButtons;

	private WorldGuiInputClient()
	{
	}
	
	public static void register(IEventBus modEventBus)
	{
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, true, WorldGuiInputClient :: mouseButton);
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldGuiInputClient :: interactionKey);
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldGuiInputClient :: scroll);
		NeoForge.EVENT_BUS.addListener(WorldGuiInputClient :: tick);
	}
	
	public static void refresh(Camera camera, float partialTick)
	{
		Minecraft mc = RenderHelper.mc();
		WorldGuiManager manager = WorldGuiManager.get();
		if (! available(mc))
		{
			manager.interaction().
					clear();
			return;
		}
		ClientLevel level = Objects.requireNonNull(mc.level);
		Objects.requireNonNull(mc.player);
		Vec3 origin = camera.getPosition();
		Vec3 direction = new Vec3(camera.getLookVector());
		Vec3 eye = mc.player.getEyePosition(partialTick);
		WorldGuiHit hit = RAYCAST.pick(manager.candidates(level.dimension()), level.dimension(), origin, direction, eye, Double.POSITIVE_INFINITY);
		if (hit != null)
		{
			Vec3 end = origin.add(direction.normalize().
					scale(hit.distance() + 1.0e-5));
			HitResult block = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)
			{
				@Override
				public VoxelShape getBlockShape(BlockState state, BlockGetter getter, BlockPos position)
				{
					return state.canOcclude() ? super.getBlockShape(state, getter, position) : Shapes.empty();
				}
			});
			if (block.getType() != HitResult.Type.MISS && origin.distanceTo(block.getLocation()) <= hit.distance() + 1.0e-7)
				hit = null;
		}
		manager.interaction().
				update(hit);
	}

	private static void refresh()
	{
		Minecraft mc = RenderHelper.mc();
		refresh(mc.gameRenderer.getMainCamera(), mc.getTimer().
				getGameTimeDeltaPartialTick(false));
	}

	private static boolean available(Minecraft mc)
	{
		return mc.level != null &&
				mc.player != null &&
				!mc.player.isDeadOrDying() &&
				!ChrysalisOccupant.isLocked(mc.player) &&
				mc.screen == null &&
				mc.getOverlay() == null &&
				mc.isWindowActive() &&
				mc.mouseHandler.isMouseGrabbed();
	}

	private static void mouseButton(InputEvent.MouseButton.Pre event)
	{
		int button = event.getButton();
		if (button < 0 || button > GLFW.GLFW_MOUSE_BUTTON_LAST)
			return;
		int mask = 1 << button;
		if (event.getAction() == GLFW.GLFW_RELEASE && (consumedButtons & mask) != 0)
		{
			consumedButtons &= ~ mask;
			refresh();
			WorldGuiManager.get().
					interaction().
					release(button);
			event.setCanceled(true);
			return;
		}
		if (event.isCanceled() || event.getAction() != GLFW.GLFW_PRESS || ! available(RenderHelper.mc()))
			return;
		if ((consumedButtons & mask) != 0)
		{
			event.setCanceled(true);
			return;
		}
		refresh();
		if (WorldGuiManager.get().
				interaction().
				press(button))
		{
			consumedButtons |= mask;
			event.setCanceled(true);
		}
	}

	private static void interactionKey(InputEvent.InteractionKeyMappingTriggered event)
	{
		InputConstants.Key key = event.getKeyMapping().
				getKey();
		if (key.getType() == InputConstants.Type.MOUSE && key.getValue() >= 0 && key.getValue() <= GLFW.GLFW_MOUSE_BUTTON_LAST && (consumedButtons & 1 << key.getValue()) != 0)
		{
			event.setCanceled(true);
			event.setSwingHand(false);
		}
	}

	private static void scroll(InputEvent.MouseScrollingEvent event)
	{
		if (! available(RenderHelper.mc()))
			return;
		refresh();
		if (WorldGuiManager.get().
				interaction().
				scroll(event.getScrollDeltaX(), event.getScrollDeltaY()))
			event.setCanceled(true);
	}

	private static void tick(ClientTickEvent.Post event)
	{
		Minecraft mc = RenderHelper.mc();
		if (! available(mc))
			WorldGuiManager.get().
					interaction().
					clear();
		if (mc.player == null || mc.level == null || ! mc.isWindowActive())
			consumedButtons = 0;
	}
}
