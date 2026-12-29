/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A nearby trunk is distinct from physical block contact. Proximity must never activate ordinary tool use. */
public record TransportTree(BlockPos pos, BlockState state) implements InteractionParticipant
{
	private static final double REACH = 1;
	private static final int MAX_LOGS = 32;
	private static final GameProfile CUTTER = new GameProfile(UUID.fromString("9f8bd81f-5699-403c-ab4b-68c38daebf18"), "[BioAxe]");

	@Override
	public Key key()
	{
		return new Key(InteractionTypeReg.TRUNK.get(), new UUID(0, this.pos.asLong()));
	}

	@Override
	public boolean present(ServerLevel level)
	{
		return LoadedBlockShapes.state(level, this.pos).orElse(null) == this.state;
	}

	public static @Nullable TransportTree nearby(ServerLevel level, Vec3 at, InteractionParticipant.Cargo cargo)
	{
		if (!(cargo.cargo().resource() instanceof StackResources.Item item) || !item.canPerformAction(ItemAbilities.AXE_DIG) ||
				cargo.velocity().lengthSqr() < 1e-10)
			return null;
		AABB bounds = new AABB(at, at).inflate(REACH);
		double nearest = REACH * REACH;
		TransportTree result = null;
		for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
				BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
		{
			BlockState state = LoadedBlockShapes.state(level, cursor).orElse(null);
			if (state == null || !state.is(BlockTags.LOGS) || state.hasBlockEntity() ||
					state.getOptionalValue(BlockStateProperties.AXIS).orElse(Direction.Axis.Y) != Direction.Axis.Y)
				continue;
			double distance = new AABB(cursor).distanceToSqr(at);
			if (distance > nearest)
				continue;
			ClipContext ray = new ClipContext(at, Vec3.atCenterOf(cursor), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
			if (LoadedBlockShapes.clip(level, ray).filter(hit -> hit.getBlockPos().equals(cursor)).isEmpty())
				continue;
			nearest = distance;
			result = new TransportTree(cursor.immutable(), state);
		}
		return result;
	}

	private boolean trunk(BlockState candidate)
	{
		return candidate.is(this.state.getBlock()) && !candidate.hasBlockEntity() &&
				candidate.getOptionalValue(BlockStateProperties.AXIS).orElse(Direction.Axis.Y) == Direction.Axis.Y;
	}

	/** Follow just the rooted column. Never flood-fill across touching crowns or into beams. */
	@Nullable
	Cut plan(ServerLevel level, ItemStack axe)
	{
		if (!present(level) || !axe.canPerformAction(ItemAbilities.AXE_DIG) || !level.isAreaLoaded(this.pos, 1))
			return null;
		BlockPos base = this.pos;
		while (trunk(level.getBlockState(base.below())))
		{
			base = base.below();
			if (this.pos.getY() - base.getY() >= MAX_LOGS)
				return null;
		}
		if (!level.getBlockState(base.below()).is(BlockTags.DIRT))
			return null;
		ArrayList<InteractionParticipant.BlockView> logs = new ArrayList<BlockView>();
		for (BlockPos cursor = base; trunk(level.getBlockState(cursor)); cursor = cursor.above())
		{
			BlockState log = level.getBlockState(cursor);
			if (logs.size() >= MAX_LOGS || log.getDestroySpeed(level, cursor) < 0 || !level.getWorldBorder().isWithinBounds(cursor))
				return null;
			logs.add(new BlockView(cursor, log));
		}
		if (logs.size() < 3 || !crown(level, logs.getLast().pos()))
			return null;
		ItemStack tool = axe.copy();
		int count = 0;
		while (count < logs.size() && !axe.isEmpty())
		{
			axe.hurtAndBreak(1, level, null, broken ->
			{
			});
			count++;
		}
		return new Cut(List.copyOf(logs.subList(0, count)), tool, count == logs.size());
	}

	private static boolean crown(ServerLevel level, BlockPos top)
	{
		int leaves = 0;
		for (Direction direction : Direction.values())
		{
			BlockState leaf = level.getBlockState(top.relative(direction));
			if (leaf.is(BlockTags.LEAVES) && !leaf.getOptionalValue(BlockStateProperties.PERSISTENT).orElse(true) && ++leaves >= 2)
				return true;
		}
		return false;
	}

	// Vanilla support reaches six face-connected leaves. A competing log can be up to
	// twelve steps away from our trunk, so inspect the outer leaves before removing any.
	private static final int LEAF_REACH = 6;
	private static final int MAX_LEAF_VISITS = 1024;

	private static void clearCrown(ServerLevel level, List<BlockView> logs)
	{
		FakePlayer player = FakePlayerFactory.get(level, CUTTER);
		LinkedHashMap<BlockPos, Integer> distance = new LinkedHashMap<BlockPos, Integer>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<BlockPos>();
		HashMap<BlockPos, Integer> other = new HashMap<BlockPos, Integer>();
		for (InteractionParticipant.BlockView log : logs)
		{
			queue.add(log.pos());
			distance.put(log.pos(), 0);
		}
		while (!queue.isEmpty())
		{
			BlockPos pos = queue.removeFirst();
			int depth = distance.get(pos);
			for (Direction face : Direction.values())
			{
				BlockPos next = pos.relative(face);
				if (distance.containsKey(next))
					continue;
				BlockState state = LoadedBlockShapes.state(level, next).orElse(null);
				if (state == null || state.is(BlockTags.LOGS))
				{
					if (depth > 0)
						other.put(pos, 1);
					continue;
				}
				if (!state.is(BlockTags.LEAVES) || depth >= 2 * LEAF_REACH - 1)
					continue;
				if (distance.size() >= MAX_LEAF_VISITS)
				{
					other.put(pos, 1);
					continue;
				}
				distance.put(next, depth + 1);
				queue.addLast(next);
			}
		}

		// Shared leaves stay with the standing tree on ties. Never cross a gap in the canopy.
		queue.addAll(other.keySet());
		while (!queue.isEmpty())
		{
			BlockPos pos = queue.removeFirst();
			int depth = other.get(pos);
			if (depth >= LEAF_REACH)
				continue;
			for (Direction face : Direction.values())
			{
				BlockPos next = pos.relative(face);
				if (distance.getOrDefault(next, 0) > 0 && other.putIfAbsent(next, depth + 1) == null)
					queue.addLast(next);
			}
		}

		for (Map.Entry<BlockPos, Integer> entry : distance.entrySet())
		{
			BlockPos pos = entry.getKey();
			int depth = entry.getValue();
			if (depth == 0 || depth > LEAF_REACH || depth >= other.getOrDefault(pos, LEAF_REACH + 1))
				continue;
			BlockState leaf = LoadedBlockShapes.state(level, pos).orElse(null);
			if (leaf == null || !leaf.is(BlockTags.LEAVES) || leaf.hasBlockEntity() ||
					leaf.getOptionalValue(BlockStateProperties.PERSISTENT).orElse(true) || leaf.getDestroySpeed(level, pos) < 0 ||
					!level.isAreaLoaded(pos, 1) || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos) ||
					CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, pos, leaf).isCanceled())
				continue;
			if (LoadedBlockShapes.state(level, pos).orElse(null) == leaf)
				level.destroyBlock(pos, true, player);
		}
	}

	record Cut(List<BlockView> logs, ItemStack tool, boolean complete)
	{
		boolean clearLeaves(ServerLevel level)
		{
			clearCrown(level, this.logs);
			return true;
		}

		boolean apply(ServerLevel level)
		{
			FakePlayer player = FakePlayerFactory.get(level, CUTTER);
			ItemStack held = player.getMainHandItem();
			player.setItemInHand(InteractionHand.MAIN_HAND, this.tool);
			try
			{
				for (InteractionParticipant.BlockView log : this.logs)
					if (!log.present(level) || !level.mayInteract(player, log.pos()) ||
							!log.state().canHarvestBlock(level, log.pos(), player) ||
							CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, log.pos(), log.state()).isCanceled())
						return false;
				for (InteractionParticipant.BlockView log : this.logs)
					if (!log.present(level))
						return false;
				// Do not emit loot until the entire prepared cut has succeeded.
				for (int i = 0; i < this.logs.size(); i++)
				{
					InteractionParticipant.BlockView log = this.logs.get(i);
					if (log.present(level) && level.removeBlock(log.pos(), false))
						continue;
					for (int removed = i - 1; removed >= 0; removed--)
					{
						InteractionParticipant.BlockView previous = this.logs.get(removed);
						if (level.getBlockState(previous.pos()) == previous.state().getFluidState().createLegacyBlock())
							level.setBlockAndUpdate(previous.pos(), previous.state());
					}
					return false;
				}
				for (InteractionParticipant.BlockView log : this.logs)
				{
					level.gameEvent(GameEvent.BLOCK_DESTROY, log.pos(), GameEvent.Context.of(player, log.state()));
					Block.dropResources(log.state(), level, log.pos(), null, player, this.tool);
					level.levelEvent(2001, log.pos(), Block.getId(log.state()));
				}
				return true;
			}
			finally
			{
				player.setItemInHand(InteractionHand.MAIN_HAND, held);
			}
		}
	}
}
