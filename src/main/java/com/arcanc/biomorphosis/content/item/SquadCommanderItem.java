/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import com.arcanc.biomorphosis.content.network.packets.S2CSquadControl;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.data.tags.base.BioEntityTags;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;

public final class SquadCommanderItem extends BioBaseItem
{
	public SquadCommanderItem(Properties properties)
	{
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
	{
		if (player instanceof ServerPlayer serverPlayer)
			useCommand(serverPlayer);
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
	}

	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context)
	{
		if (context.getPlayer() instanceof ServerPlayer player)
			useCommand(player);
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
	}

	private static void useCommand(ServerPlayer player)
	{
		if (!SquadOrders.holdingTool(player))
			return;
		if (player.isShiftKeyDown())
			S2CSquadControl.send(player);
		else
			SquadOrders.get(player.serverLevel()).issue(player, SquadOrders.Kind.MOVE);
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand)
	{
		if (!(target instanceof Mob) || !target.getType().is(BioEntityTags.SWARM))
			return InteractionResult.PASS;
		if (player instanceof ServerPlayer viewer && SquadOrders.holdingTool(viewer))
		{
			UUID owner = SwarmOwnership.getOwner(target).orElse(null);
			if (!viewer.getUUID().equals(owner))
			{
				viewer.displayClientMessage(Component.translatable(owner == null ?
						Database.SquadControl.UNOWNED : Database.SquadControl.OTHER_OWNER, target.getDisplayName()), true);
				return InteractionResult.CONSUME;
			}
			SwarmSquads data = SwarmSquads.get(viewer.serverLevel());
			int slot = SquadOrders.get(viewer.serverLevel()).selected(viewer);
			if (slot == 0)
				viewer.displayClientMessage(Component.translatable(Database.SquadControl.NO_SQUAD), true);
			else if (viewer.isShiftKeyDown())
			{
				if (data.remove(viewer.getUUID(), slot, List.of(target.getUUID())) > 0)
					viewer.displayClientMessage(Component.translatable(Database.SquadControl.UNASSIGNED, target.getDisplayName(), slot), true);
			}
			else if (data.assign(viewer.getUUID(), slot, List.of(target)) > 0)
				viewer.displayClientMessage(Component.translatable(Database.SquadControl.ASSIGNED, target.getDisplayName(), slot), true);
		}
		return InteractionResult.sidedSuccess(player.level().isClientSide());
	}
}
