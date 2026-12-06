/**
 * @author ArcAnc
 * Created at: 15.01.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock;


import com.arcanc.biomorphosis.content.block.multiblock.base.type.StaticMultiblockPartBlock;
import com.arcanc.biomorphosis.content.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class MultiblockChrysalisBlock extends StaticMultiblockPartBlock<MultiblockChrysalis>
{
	public MultiblockChrysalisBlock(Properties props)
	{
		super(Registration.BETypeReg.BE_MULTIBLOCK_CHRYSALIS, props);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
	{
		if (player instanceof ServerPlayer serverPlayer && !player.isShiftKeyDown() &&
				level.getBlockEntity(pos) instanceof MultiblockChrysalis part)
		{
			MultiblockChrysalis master = part.getGuiMaster();
			if (master != null && master.tryResumeMutation(serverPlayer))
				return InteractionResult.CONSUME;
		}

		return super.useWithoutItem(state, level, pos, player, hit);
	}
}
