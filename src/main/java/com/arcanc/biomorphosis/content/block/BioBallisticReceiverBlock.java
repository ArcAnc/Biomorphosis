/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.util.helper.VoxelShapeHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BioBallisticReceiverBlock extends BioBallisticOrganBlock
{
	private static final VoxelShape PETAL = Shapes.or(
			box(12, 4.5, 4.25, 15, 7.25, 11.75),
			box(12.375, 7.25, 4.75, 15.875, 11.125, 11.25));
	private static final VoxelShape SHAPE = Shapes.or(BASE_SHAPE,
			box(2.5, 2.5, 2.5, 13.5, 5.625, 13.5),
			PETAL,
			VoxelShapeHelper.rotate(PETAL, VoxelShapeHelper.BLOCK_ROT_Y_90),
			VoxelShapeHelper.rotate(PETAL, VoxelShapeHelper.BLOCK_ROT_Y_180),
			VoxelShapeHelper.rotate(PETAL, VoxelShapeHelper.BLOCK_ROT_Y_270));

	public BioBallisticReceiverBlock(Properties props)
	{
		super(props);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPE;
	}

	@Override
	protected void configure(ItemStack stack, ServerLevel level, BlockPos pos, Player player)
	{
		CustomData.update(DataComponents.CUSTOM_DATA, stack, data ->
		{
			data.putLong(RECEIVER, pos.asLong());
			data.putString(DIMENSION, level.dimension().location().toString());
		});
		player.displayClientMessage(message("selected", pos.toShortString()), true);
	}
}
