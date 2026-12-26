/**
 * @author ArcAnc
 * Created at: 29.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.content.block.BlockInterfaces;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class WrenchItem extends BioBaseItem
{
    public WrenchItem(Properties properties)
    {
        super(properties);
    }

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag)
	{
		super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
		tooltipComponents.add(Component.translatable(Database.GUI.Construction.MODE, VesselTool.mode(stack).label()));
	}

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack,
                                                     UseOnContext context)
    {
		if (VesselTool.mode(stack) != VesselTool.Mode.NORMAL)
		{
			if (context.getHand() != InteractionHand.MAIN_HAND || context.getPlayer() == null)
				return InteractionResult.PASS;
			if (context.getPlayer() instanceof ServerPlayer player)
				VesselTool.use(player, context);
			return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
		}

		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		return BlockHelper.castTileEntity(level, pos, BlockInterfaces.IWrencheable.class).
				map(tile -> tile.onUsed(stack, context)).
				orElseGet(() ->
				{
					BlockState state = level.getBlockState(pos);
					if (state.getBlock() instanceof BlockInterfaces.IWrencheable wrencheable)
						return wrencheable.onUsed(stack, context);
					return super.onItemUseFirst(stack, context);
				});
	}
}
