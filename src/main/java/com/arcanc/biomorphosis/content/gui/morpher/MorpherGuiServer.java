/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.morpher;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockMorpher;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CMorpherContents;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-owned, read-only previews. Nothing is broadcast to all players or chunk watchers.
 */
@EventBusSubscriber (modid = Database.MOD_ID)
public final class MorpherGuiServer
{
	private static final Map<ServerLevel, Map<BlockPos, Preview>> LEVELS = new HashMap<>();
	private static final MorpherGuiGeometry GEOMETRY = new MorpherGuiGeometry();
	private static final int LOOK_GRACE_TICKS = 3;

	private MorpherGuiServer()
	{
	}

	@SubscribeEvent
	public static void tick(ServerTickEvent.Post event)
	{
		for (ServerLevel level : event.getServer().
				getAllLevels())
		{
			long now = level.getGameTime();
			for (ServerPlayer player : level.players())
				if (player.isAlive() && player.containerMenu == player.inventoryMenu)
					focus(level, player, now);
			Map<BlockPos, Preview> previews = LEVELS.get(level);
			if (previews == null)
				continue;
			Iterator<Preview> iterator = previews.values().
					iterator();
			while (iterator.hasNext())
			{
				Preview preview = iterator.next();
				MultiblockMorpher morpher = morpher(level, preview.position);
				if (now - preview.lastFocus > LOOK_GRACE_TICKS || morpher == null || morpher.isRemoved())
				{
					preview.hide(level);
					iterator.remove();
				}
				else
					preview.update(level, morpher, now);
			}
			if (previews.isEmpty())
				LEVELS.remove(level);
		}
	}

	private static void focus(ServerLevel level, ServerPlayer player, long now)
	{
		Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
		double reach = Math.min(player.blockInteractionRange(), MorpherGuiGeometry.VIEW_DISTANCE);
		double nearest = MorpherGuiGeometry.VIEW_DISTANCE;
		Map<BlockPos, Preview> previews = LEVELS.get(level);
		Preview selected = null;
		if (previews != null)
			for (Preview preview : previews.values())
			{
				if (! MorpherGuiGeometry.inRange(player.position(), preview.position))
					continue;
				double distance = GEOMETRY.rayDistance(preview.position, eye, look);
				if (distance < nearest)
				{
					nearest = distance;
					selected = preview;
				}
			}
		Vec3 end = eye.add(look.scale(selected == null ? reach : Math.max(reach, nearest)));
		// Never load chunks just to discover a preview or test an obstruction.
		boolean loaded = BlockGetter.traverseBlocks(eye, end, level, (world, position) -> world.getChunkSource().
				getChunkNow(position.getX() >> 4, position.getZ() >> 4) == null ? Boolean.FALSE : null, world -> Boolean.TRUE);
		if (! loaded)
			return;
		BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		double obstacle = block.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : eye.distanceTo(block.getLocation());
		if (selected != null && nearest < obstacle)
			selected.lastFocus = now;
		else if (block.getType() == HitResult.Type.BLOCK && obstacle <= reach && morpher(level, block.getBlockPos()) != null && MorpherGuiGeometry.inRange(player.position(), block.getBlockPos()))
			LEVELS.computeIfAbsent(level, ignored -> new HashMap<>()).
					computeIfAbsent(block.getBlockPos(), Preview :: new).lastFocus = now;
	}

	@Nullable
	private static MultiblockMorpher morpher(ServerLevel level, BlockPos position)
	{
		LevelChunk chunk = level.getChunkSource().
				getChunkNow(position.getX() >> 4, position.getZ() >> 4);
		return chunk != null && chunk.getBlockEntity(position) instanceof MultiblockMorpher morpher ? morpher : null;
	}

	@SubscribeEvent
	public static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			LEVELS.remove(level);
	}

	@SubscribeEvent
	public static void stopped(ServerStoppedEvent event)
	{
		LEVELS.clear();
	}

	private static final class Preview
	{
		private final BlockPos position;
		private final Set<UUID> recipients = new HashSet<>();
		private List<ItemStack> items = List.of();
		private long lastFocus;

		private Preview(BlockPos position)
		{
			this.position = position.immutable();
		}

		private boolean recipient(ServerPlayer player, ServerLevel level)
		{
			return player.level() == level && MorpherGuiGeometry.canReceive(player.level().
					dimension(), player.position(), level.dimension(), this.position);
		}

		private void update(ServerLevel level, MultiblockMorpher morpher, long now)
		{
			boolean changed = this.items.size() != MultiblockMorpher.INPUT_SLOTS;
			for (int slot = 0; ! changed && slot < MultiblockMorpher.INPUT_SLOTS; slot++)
				changed = ! ItemStack.matches(this.items.get(slot), morpher.getInputItemHandler().
						getStackInSlot(slot));
			if (changed)
			{
				List<ItemStack> snapshot = new ArrayList<>(MultiblockMorpher.INPUT_SLOTS);
				for (int slot = 0; slot < MultiblockMorpher.INPUT_SLOTS; slot++)
					snapshot.add(morpher.getInputItemHandler().
							getStackInSlot(slot).
							copy());
				this.items = List.copyOf(snapshot);
			}
			this.recipients.removeIf(id ->
			{
				ServerPlayer player = level.getServer().
						getPlayerList().
						getPlayer(id);
				return player == null || ! recipient(player, level);
			});
			S2CMorpherContents packet = null;
			for (ServerPlayer player : level.players())
				if (recipient(player, level) && (this.recipients.add(player.getUUID()) || changed || now % 10 == 0))
				{
					if (packet == null)
						packet = new S2CMorpherContents(level.dimension(), this.position, true, this.items);
					NetworkEngine.sendToPlayer(player, packet);
				}
		}

		private void hide(ServerLevel level)
		{
			S2CMorpherContents packet = new S2CMorpherContents(level.dimension(), this.position, false, List.of());
			for (UUID id : this.recipients)
			{
				ServerPlayer player = level.getServer().
						getPlayerList().
						getPlayer(id);
				if (player != null && recipient(player, level))
					NetworkEngine.sendToPlayer(player, packet);
			}
		}
	}
}
