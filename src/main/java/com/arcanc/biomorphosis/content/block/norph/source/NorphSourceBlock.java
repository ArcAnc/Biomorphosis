/**
 * @author ArcAnc
 * Created at: 09.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.norph.source;

import com.arcanc.biomorphosis.content.block.BioBaseEntityBlock;
import com.arcanc.biomorphosis.content.block.norph.NorphBlock;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.helper.VoxelShapeHelper;
import com.arcanc.biomorphosis.util.helper.ZoneHelper;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class NorphSourceBlock extends BioBaseEntityBlock<NorphSource>
{
	private static final Map<Direction, VoxelShape> BY_DIRECTION = VoxelShapeHelper.rotateHorizontal(Shapes.or(
			box(4, 7, 5, 11, 14, 11),
			box(6, 0, 4.5, 15.5, 3, 11.5),
			box(6, 3, 4.5, 14, 6, 11.5),
			box(6, 6, 4.5, 13, 9, 11.5),
			box(8, 9, 4.5, 11.5, 11.5, 11.5),
			box(6, 0, 1, 13, 2, 15),
			box(6, 2, 3.5, 13, 4, 12.5),
			box(2, 0, 6, 9, 3, 10),
			box(3, 3, 6, 10, 6, 10),
			box(4, 6, 6, 8, 8.5, 10),
			box(2, 0, 3, 5, 11, 5.5),
			box(3.5, 0, 4, 6.5, 11, 7),
			box(5, 0, 5.5, 8, 11, 8.5),
			box(2, 0, 10.5, 5, 11, 13.5),
			box(3.5, 0, 9, 6.5, 11, 12),
			box(5, 0, 8, 8, 11, 10.5),
			box(0.75, 8, 2, 3, 10, 4),
			box(2, 8, 1, 4, 10, 3),
			box(1, 8, 12.5, 3, 10, 14.5),
			box(2.5, 8, 13.5, 4.5, 10, 15.5)));

    public static final EnumProperty<Direction> HORIZONTAL_FACING = BlockHelper.BlockProperties.HORIZONTAL_FACING;

    public static final MapCodec<NorphSourceBlock> CODEC = simpleCodec(NorphSourceBlock :: new);

	public NorphSourceBlock(Properties props)
	{
		super(Registration.BETypeReg.BE_NORPH_SOURCE, props);
	}

    @Override
    public void setPlacedBy(Level level,
                            BlockPos pos,
                            BlockState state,
                            @Nullable LivingEntity placer,
                            ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel serverLevel))
            return;
        if (placer == null)
            return;
        for (Direction dir : Direction.values())
        {
            if (dir.getAxis().isVertical())
                continue;

            BlockPos relative = pos.relative(dir);
            BlockState placedFace = Registration.BlockReg.NORPH_OVERLAY.get().defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
            boolean canSurvive = placedFace.canSurvive(level, relative);
            if (serverLevel.getBlockState(relative).canBeReplaced() && canSurvive)
            {
                serverLevel.setBlock(relative, placedFace, Block.UPDATE_ALL);
                serverLevel.blockUpdated(pos, Blocks.AIR);
                state.updateNeighbourShapes(level, pos, NorphBlock.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void randomTick(BlockState state,
                              ServerLevel level,
                              BlockPos pos,
                              RandomSource random)
    {
        boolean flag = false;
        for(Direction dir : Direction.values())
            if (dir.getAxis().isHorizontal() &&
                level.getBlockState(pos.relative(dir)).
                        is(BioBlockTags.NORPH))
                flag = true;
        if (!flag)
            ZoneHelper.getPoses(pos, ZoneHelper.RadiusOptions.of(ZoneHelper.ZoneType.SQUARE, 2, 2, 2)).findAny().
                ifPresent(checkPos ->
                {
                    BlockState checkState = level.getBlockState(checkPos);
                    BlockState toTestState = Registration.BlockReg.NORPH_OVERLAY.get().defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
                    if (!checkState.is(BioBlockTags.NORPH_SOURCE) &&
                        !checkState.is(BioBlockTags.NORPH_AVOID) &&
                        !checkState.is(BioBlockTags.NORPH) &&
                        toTestState.canSurvive(level, checkPos))
                    {
                        level.setBlockAndUpdate(checkPos, toTestState);
                        level.blockUpdated(pos, Blocks.AIR);
                        state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
                    }
                });
    }

    @Override
    protected BlockState getInitDefaultState()
    {
        return super.getInitDefaultState().setValue(HORIZONTAL_FACING, Direction.NORTH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return super.getStateForPlacement(context).setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot)
    {
        return state.setValue(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @SuppressWarnings("deprecation")
    @Override
    public BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return BY_DIRECTION.get(state.getValue(HORIZONTAL_FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(HORIZONTAL_FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected MapCodec<NorphSourceBlock> codec()
    {
        return CODEC;
    }
}
