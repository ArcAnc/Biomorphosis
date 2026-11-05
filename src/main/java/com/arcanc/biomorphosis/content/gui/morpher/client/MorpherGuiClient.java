/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.morpher.client;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockMorpher;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Playback;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiItem;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPanel;
import com.arcanc.biomorphosis.content.gui.framework.effect.BreathingEffect;
import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiAnchor;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiInstance;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiManager;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.CurvedSurface;
import com.arcanc.biomorphosis.content.gui.morpher.MorpherGuiGeometry;
import com.arcanc.biomorphosis.content.network.packets.S2CMorpherContents;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@EventBusSubscriber (modid = Database.MOD_ID, value = Dist.CLIENT)
public final class MorpherGuiClient
{
	private static final Map<BlockPos, Preview> PREVIEWS = new HashMap<>();
	private static final long LEASE_NANOS = 2_000_000_000L;
	private static @Nullable ClientLevel level;

	private MorpherGuiClient()
	{
	}

	public static void receive(S2CMorpherContents packet)
	{
		Minecraft mc = RenderHelper.mc();
		ClientLevel current = mc.level;
		if (current == null || mc.player == null || ! current.dimension().
				equals(packet.dimension()))
			return;
		if (level != current)
		{
			clear();
			level = current;
		}
		if (! MorpherGuiGeometry.canReceive(current.dimension(), mc.player.position(), packet.dimension(), packet.position()))
		{
			remove(packet.position());
			return;
		}
		if (! packet.visible())
		{
			Preview preview = PREVIEWS.get(packet.position());
			if (preview != null)
				preview.visible(false);
			return;
		}
		if (! (current.getBlockEntity(packet.position()) instanceof MultiblockMorpher))
			return;
		Preview preview = PREVIEWS.get(packet.position());
		if (preview == null || preview.gui.closed())
		{
			preview = new Preview(current.dimension(), packet.position());
			PREVIEWS.put(packet.position(), preview);
		}
		preview.contents(packet.items());
		preview.received = System.nanoTime();
		preview.visible(true);
	}

	@SubscribeEvent (priority = EventPriority.HIGHEST)
	public static void render(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
			return;
		Minecraft mc = RenderHelper.mc();
		ClientLevel current = mc.level;
		if (current == null || level != current || mc.player == null)
		{
			clear();
			return;
		}
		long now = System.nanoTime();
		Iterator<Map.Entry<BlockPos, Preview>> iterator = PREVIEWS.entrySet().
				iterator();
		while (iterator.hasNext())
		{
			Map.Entry<BlockPos, Preview> entry = iterator.next();
			Preview preview = entry.getValue();
			boolean discard = preview.gui.closed() || ! MorpherGuiGeometry.inRange(mc.player.position(), entry.getKey()) || ! (current.getBlockEntity(entry.getKey()) instanceof MultiblockMorpher);
			if (! discard)
			{
				if (now - preview.received > LEASE_NANOS)
					preview.visible(false);
				discard = preview.hidden();
			}
			if (discard)
			{
				WorldGuiManager.get().
						remove(preview.gui);
				iterator.remove();
			}
		}
	}

	@SubscribeEvent
	public static void logout(ClientPlayerNetworkEvent.LoggingOut event)
	{
		clear();
	}

	@SubscribeEvent
	public static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ClientLevel unloaded)
			RenderHelper.mc().
					execute(() ->
					{
						if (level == unloaded)
							clear();
					});
	}

	private static void remove(BlockPos position)
	{
		Preview preview = PREVIEWS.remove(position);
		if (preview != null)
			WorldGuiManager.get().
					remove(preview.gui);
	}

	private static void clear()
	{
		for (Preview preview : PREVIEWS.values())
			WorldGuiManager.get().
					remove(preview.gui);
		PREVIEWS.clear();
		level = null;
	}

	private static final class Preview
	{
		private final WorldGuiInstance gui;
		private final GuiItem[] items = new GuiItem[MultiblockMorpher.INPUT_SLOTS];
		private @Nullable Playback transition;
		private long received;
		private boolean shown;

		private Preview(ResourceKey<Level> dimension, BlockPos position)
		{
			GuiDocument document = new GuiDocument(MorpherGuiGeometry.LOGICAL_WIDTH, MorpherGuiGeometry.LOGICAL_HEIGHT);
			document.add(new GuiPanel(MorpherGuiGeometry.LOGICAL_WIDTH, MorpherGuiGeometry.LOGICAL_HEIGHT, 0xee956a7e));
			document.add(new GuiPanel(MorpherGuiGeometry.LOGICAL_WIDTH - 2, MorpherGuiGeometry.LOGICAL_HEIGHT - 2, 0xf02c202b)).
					position(1, 1);
			for (int slot = 0; slot < this.items.length; slot++)
			{
				int x = 5 + slot % 6 * 16, y = 5 + slot / 6 * 16;
				document.add(new GuiPanel(14, 14, 0xff78515e)).
						position(x, y);
				document.add(new GuiPanel(12, 12, 0xff201922)).
						position(x + 1, y + 1);
				this.items[slot] = document.add(new GuiItem(ItemStack.EMPTY));
				this.items[slot].position(x + 1, y + 1).
						pivot(0, 0);
				this.items[slot].scaleX.set(0.75);
				this.items[slot].scaleY.set(0.75);
			}
			Quaternionf rotation = new Quaternionf();
			WorldGuiAnchor anchor = ((WorldGuiAnchor) (world, partialTick, pose) ->
			{
				Minecraft mc = RenderHelper.mc();
				if (mc.player == null || ! MorpherGuiGeometry.inRange(mc.player.position(), position))
					return false;
				pose.position(MorpherGuiGeometry.centre(position)).
						orientation(MorpherGuiGeometry.facing(position, mc.gameRenderer.getMainCamera().
								getPosition(), rotation));
				return true;
			}).inChunk(new ChunkPos(position));
			this.gui = new WorldGuiInstance(dimension, document, new CurvedSurface(MorpherGuiGeometry.WIDTH, MorpherGuiGeometry.HEIGHT, GuiMesh.Resolution.LOW, 0, CurvedSurface.Axis.HORIZONTAL), anchor, MorpherGuiGeometry.LOGICAL_WIDTH * 4, MorpherGuiGeometry.LOGICAL_HEIGHT * 4);
			this.gui.renderDistance(MorpherGuiGeometry.VIEW_DISTANCE);
			this.gui.interactionDistance(MorpherGuiGeometry.VIEW_DISTANCE);
			this.gui.twoSidedInteraction(true);
			this.gui.effects().
					add(new BreathingEffect().period(3.5f).
							amplitude(0.012f));
			this.gui.opacityProperty().
					set(0);
			WorldGuiManager.get().
					add(this.gui);
		}

		private void visible(boolean visible)
		{
			if (this.shown == visible || this.gui.closed())
				return;
			this.shown = visible;
			if (this.transition != null)
				this.transition.stop();
			double target = visible ? 1 : 0;
			long duration = Math.max(1, Math.round((visible ? 220 : 180) * Math.abs(target - this.gui.opacity())));
			this.transition = this.gui.document().
					animations().
					play(Tween.to(this.gui.opacityProperty(), target, duration, Easing.EASE_IN_OUT));
		}

		private boolean hidden()
		{
			return ! this.shown && (this.transition == null || this.transition.isFinished());
		}

		private void contents(List<ItemStack> contents)
		{
			for (int slot = 0; slot < this.items.length; slot++)
				this.items[slot].stack(contents.get(slot));
		}
	}
}
