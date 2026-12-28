/**
 * @author ArcAnc
 * Created at: 04.03.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.helper.VoxelShapeHelper;
import com.mojang.math.OctahedralGroup;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

public class BioFluidTransmitterBlock extends BioNorphDependentBlock<BioFluidTransmitter>
{
	public static final MapCodec<BioFluidTransmitterBlock> CODEC = simpleCodec(BioFluidTransmitterBlock :: new);
	public static final EnumProperty<Direction> FACING = BlockHelper.BlockProperties.FACING;

	public static final EnumProperty<Rotation> ROLL = EnumProperty.create("roll", Rotation.class);

	private static final Map<Direction, OctahedralGroup> MOUNTS = Map.of(
			Direction.DOWN, OctahedralGroup.IDENTITY,
			Direction.UP, OctahedralGroup.ROT_180_FACE_YZ,
			Direction.NORTH, OctahedralGroup.ROT_90_X_POS,
			Direction.SOUTH, OctahedralGroup.ROT_90_X_NEG,
			Direction.EAST, OctahedralGroup.ROT_90_Z_POS,
			Direction.WEST, OctahedralGroup.ROT_90_Z_NEG);
	private static final Map<Rotation, Map<Direction, VoxelShape>> SHAPES = createShapes();

	private static Map<Rotation, Map<Direction, VoxelShape>> createShapes()
	{
		VoxelShape shape = Shapes.or(
				box(0.5, 0, 0.5, 15.5, 1, 15.5),
				box(1, 1, 1, 15, 4, 15),
				box(3, 4, 3.5, 8, 8.5, 12.5),
				box(8, 4, 3.5, 13, 7.5, 12.5),
				box(4, 6, 4, 12, 11, 12),
				box(5, 11, 7, 11.5, 16, 10));
		for (int x : new int[]{1, 12})
			for (int z : new int[]{1, 12})
			{
				int postX = x == 1 ? 1 : 13;
				int postZ = z == 1 ? 1 : 13;
				shape = Shapes.or(shape, box(x, 4, z, x + 3, 5.5, z + 3),
						box(postX, 5.5, postZ, postX + 2, 11, postZ + 2));
			}

		Map<Rotation, Map<Direction, VoxelShape>> shapes = new EnumMap<>(Rotation.class);
		for (Rotation roll : Rotation.values())
		{
			VoxelShape turned = VoxelShapeHelper.rotate(shape, roll.rotation());
			Map<Direction, VoxelShape> mounted = new EnumMap<>(Direction.class);
			MOUNTS.forEach((support, mount) -> mounted.put(support, VoxelShapeHelper.rotate(turned, mount)));
			shapes.put(roll, mounted);
		}
		return shapes;
	}

	public BioFluidTransmitterBlock(Properties blockProps)
	{
		super(BioFluidTransmitter :: new, blockProps);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state)
	{
		return RenderShape.INVISIBLE;
	}

	@Override
	protected BlockState getInitDefaultState()
	{
		BlockState state = super.getInitDefaultState();
		if (state.hasProperty(FACING))
			state = state.setValue(FACING, Direction.NORTH).setValue(ROLL, Rotation.NONE);
		return state;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		Direction support = context.getClickedFace().getOpposite();
		Direction front = context.getHorizontalDirection().getOpposite();
		if (support.getAxis().isHorizontal())
		{
			Vec3 offset = context.getClickLocation().subtract(Vec3.atCenterOf(context.getClickedPos())).
					with(support.getAxis(), 0);
			front = offset.lengthSqr() < 1e-8 ? Direction.UP : Direction.getNearest(offset.x, offset.y, offset.z);
		}
		return orient(super.getStateForPlacement(context), support, front);
	}

	public static Direction front(BlockState state)
	{
		return MOUNTS.get(state.getValue(FACING)).rotate(state.getValue(ROLL).rotate(Direction.NORTH));
	}

	private static BlockState orient(BlockState state, Direction support, Direction front)
	{
		Direction local = MOUNTS.get(support).inverse().rotate(front);
		for (Rotation roll : Rotation.values())
			if (roll.rotate(Direction.NORTH) == local)
				return state.setValue(FACING, support).setValue(ROLL, roll);
		throw new IllegalArgumentException("Transmitter front must be perpendicular to its support");
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror)
	{
		return orient(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(front(state)));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation)
	{
		return orient(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(front(state)));
	}

	@Override
	protected VoxelShape getShape(BlockState state,
								  BlockGetter level,
								  BlockPos pos,
								  CollisionContext context)
	{
		return SHAPES.get(state.getValue(ROLL)).get(state.getValue(FACING));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(FACING, ROLL);
	}

	@Override
	protected MapCodec<BioFluidTransmitterBlock> codec()
	{
		return CODEC;
	}
}
