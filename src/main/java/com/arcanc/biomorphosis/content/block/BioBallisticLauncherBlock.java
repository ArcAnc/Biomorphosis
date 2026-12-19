/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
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

public final class BioBallisticLauncherBlock extends BioBallisticOrganBlock
{
	private static final VoxelShape SHAPE = Shapes.or(BASE_SHAPE,
			box(7.25, 1, 2.125, 8.75, 5.125, 4.125),
			box(2.75, 2.5, 3, 13.25, 5.5, 13),
			box(3, 5.5, 3.5, 13, 8.25, 12.5),
			box(2.625, 7.25, 3.25, 13.375, 10.75, 11.375),
			box(2.625, 10.75, 1.625, 13.375, 13.25, 10.75),
			box(3.75, 13.25, 4, 12.25, 14.25, 10),
			box(3.75, 14.25, 6.25, 12.25, 15.5, 10));

	public BioBallisticLauncherBlock(Properties props)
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
		var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		if (!data.contains(RECEIVER) || !level.dimension().location().toString().equals(data.getString(DIMENSION)))
		{
			player.displayClientMessage(message("select_first"), true);
			return;
		}
		BlockPos target = BlockPos.of(data.getLong(RECEIVER));
		boolean high = player.isShiftKeyDown();
		if (!BallisticNetwork.get(level).configure(pos, target, high))
			player.displayClientMessage(message("invalid_receiver"), true);
		else
			player.displayClientMessage(message(high ? "linked_high" : "linked_low", target.toShortString()), true);
	}
}
