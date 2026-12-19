/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.geometry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class LoadedBlockShapes
{
	private LoadedBlockShapes()
	{
	}

	public static boolean loaded(Level level, BlockPos pos)
	{
		return chunkAt(level, pos) != null;
	}

	public static Optional<BlockState> state(Level level, BlockPos pos)
	{
		LevelChunk chunk = chunkAt(level, pos);
		return chunk == null ? Optional.empty() : Optional.of(chunk.getBlockState(pos));
	}

	public static Optional<VoxelShape> collision(Level level, BlockPos pos)
	{
		return state(level, pos).map(state -> state.getCollisionShape(level, pos));
	}

	public static Optional<BlockHitResult> clip(Level level, ClipContext ray)
	{
		boolean blocked = BlockGetter.traverseBlocks(ray.getFrom(), ray.getTo(), level, (world, pos) ->
				loaded(world, pos) ? null : Boolean.TRUE, world -> Boolean.FALSE);
		return blocked ? Optional.empty() : Optional.of(level.clip(ray));
	}

	private static @Nullable LevelChunk chunkAt(Level level, BlockPos pos)
	{
		return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
	}
}
