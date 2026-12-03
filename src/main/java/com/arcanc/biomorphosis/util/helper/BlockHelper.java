/**
 * @author ArcAnc
 * Created at: 29.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.helper;

import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;

public class BlockHelper
{
    public static final class BlockProperties
    {
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        public static final BooleanProperty LIT = BlockStateProperties.LIT;
        public static final BooleanProperty TIP = BooleanProperty.create("tip");

        public static final EnumProperty<Direction> HORIZONTAL_FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

        public static final BooleanProperty IS_DOUBLE = BooleanProperty.create("is_double");

        public static final EnumProperty<MultiblockState> MULTIBLOCK_STATE = EnumProperty.create("multiblock_state", MultiblockState.class);
    }

    public static Optional<BlockEntity> getTileEntity(BlockGetter world, Vec3 pos)
    {
        if (pos != null)
        {
            return getTileEntity(world, BlockPos.containing(pos));
        }
        return Optional.empty();
    }

    public static Optional<BlockEntity> getTileEntity(BlockGetter world, BlockPos pos)
    {
        if (world != null)
        {
            return Optional.ofNullable(world.getBlockEntity(pos));
        }
        return Optional.empty();
    }

	public static boolean isBlockAvailable(BlockGetter world, BlockPos pos)
	{
		if (world.isOutsideBuildHeight(pos))
			return true;
		if (world instanceof ServerLevel server)
			return getLoadedChunk(server, pos) != null;
		return !(world instanceof Level level) || level.hasChunkAt(pos);
	}

	public static BlockHitResult clipLoadedBlocks(ServerLevel level, ClipContext context)
	{
		Vec3 start = context.getFrom();
		Vec3 end = context.getTo();
		Vec3 direction = start.subtract(end);
		BlockHitResult miss = BlockHitResult.miss(end, Direction.getNearest(direction.x, direction.y, direction.z), BlockPos.containing(end));
		return BlockGetter.traverseBlocks(start, end, context, (clip, pos) ->
		{
			if (!isBlockAvailable(level, pos))
				return miss;
			BlockState state = level.getBlockState(pos);
			return level.clipWithInteractionOverride(start, end, pos, clip.getBlockShape(state, level, pos), state);
		}, clip -> miss);
	}

	public static boolean canFitMob(ServerLevel level, @Nullable Entity except, AABB bounds)
	{
		return canFitMob(level, except, bounds, entity -> true);
	}

	public static boolean canFitMob(ServerLevel level, @Nullable Entity except, AABB bounds, Predicate<Entity> obstructs)
	{
		return bounds.minY >= level.getMinBuildHeight() && bounds.maxY <= level.getMaxBuildHeight() &&
				level.hasChunksAt(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
						BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)) &&
				level.getWorldBorder().isWithinBounds(bounds) &&
				level.noBlockCollision(except, bounds) && !level.containsAnyLiquid(bounds) &&
				level.getEntities(except, bounds.inflate(1.0E-7), entity -> obstructs.test(entity) &&
						(entity instanceof LivingEntity && entity.isAlive() && bounds.intersects(entity.getBoundingBox()) ||
								!entity.isSpectator() && (except == null ? entity.canBeCollidedWith() : except.canCollideWith(entity)))).
						isEmpty();
	}

	public static @Nullable BlockEntity getLoadedBlockEntity(ServerLevel level, BlockPos pos)
	{
		LevelChunk chunk = getLoadedChunk(level, pos);
		return chunk == null ? null : chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
	}

	private static @Nullable LevelChunk getLoadedChunk(ServerLevel level, BlockPos pos)
	{
		return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
	}

    @SuppressWarnings("unchecked")
    public static <T> Optional<T> castTileEntity(BlockEntity tile, Class<T> to)
    {
        if (tile != null && to.isAssignableFrom(tile.getClass()))
        {
            T entity = (T) tile;
            return Optional.of(entity);
        }
        return Optional.empty();
    }

    public static <T> Optional<T> castTileEntity(BlockGetter world, BlockPos pos, Class<T> to)
    {
        if (world != null && pos != null)
        {
            return getTileEntity(world, pos).flatMap(tile -> castTileEntity(tile, to));
        }
        return Optional.empty();
    }

    public static <T> Optional<T> castTileEntity(BlockGetter world, Vec3 pos, Class<T> to)
    {
        if (world != null && pos != null)
        {
            return castTileEntity(world, BlockPos.containing(pos.x(), pos.y(), pos.z()), to);
        }
        return Optional.empty();
    }

    public static BlockState nextDirection(BlockState state)
    {
        if (state.hasProperty(BlockProperties.FACING))
        {
            int dirIndex = state.getValue(BlockProperties.FACING).get3DDataValue();
            return state.setValue(BlockProperties.FACING, Direction.from3DDataValue((dirIndex + 1) % Direction.values().length));
        }
        return state;
    }

    public static BlockState nextHorizontalDirection(BlockState state)
    {
        if (state.hasProperty(BlockProperties.HORIZONTAL_FACING))
        {
            int dirIndex = state.getValue(BlockProperties.HORIZONTAL_FACING).get2DDataValue();
            return state.setValue(BlockProperties.HORIZONTAL_FACING, Direction.from2DDataValue((dirIndex + 1) % 4));
        }
        return state;
    }
    
    public static BlockState getRandomStateFromTag(TagKey<Block> tag, Level level)
    {
        return BuiltInRegistries.BLOCK.getTag(tag).map(holders -> holders.
                getRandomElement(level.random).orElseThrow()).
                orElseThrow().
                value().
                defaultBlockState();
    }

    public static boolean statesEquivalent(BlockState expected, BlockState actual)
    {
        if (expected.getBlock() != actual.getBlock())
            return false;

        for (Property<?> property : expected.getProperties())
        {
            if (!actual.hasProperty(property))
                return false;

            Comparable<?> expectedValue = expected.getValue(property);
            Comparable<?> actualValue = actual.getValue(property);

            if (!expectedValue.equals(actualValue))
                return false;
        }

        return true;
    }

    public static ResourceLocation getRegistryName (Block block)
    {
        return BuiltInRegistries.BLOCK.getKey(block);
    }
}
