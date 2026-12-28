/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant.BlockView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** A block tool action has no player, inventory or implicit right-click fallback. */
record TransportToolUse(BlockView block, UseOnContext context, ItemAbility ability, BlockState expected)
{
	private static final Collection<ItemAbility> REGISTERED = ItemAbility.getActions();
	private static List<ItemAbility> ordered = List.of();

	private static List<ItemAbility> abilities()
	{
		if (ordered.size() != REGISTERED.size())
			ordered = REGISTERED.stream().sorted(Comparator.comparing(ItemAbility :: name)).toList();
		return ordered;
	}

	static boolean supported(InteractionParticipant actor)
	{
		if (!(actor instanceof InteractionParticipant.Cargo cargo) || !(cargo.cargo().resource() instanceof StackResources.Item item))
			return false;
		for (ItemAbility ability : abilities())
			if (item.canPerformAction(ability))
				return true;
		return false;
	}

	static @Nullable TransportToolUse simulate(ServerLevel level, BlockView block, Vec3 at, ItemStack stack)
	{
		BlockPos pos = block.pos();
		if (!block.present(level) || !level.isAreaLoaded(pos, 1) || !level.getWorldBorder().isWithinBounds(pos))
			return null;
		Vec3 corner = Vec3.atLowerCornerOf(pos);
		VoxelShape shape = block.state().getShape(level, pos);
		Vec3 point = shape.closestPointTo(at.subtract(corner)).map(corner :: add).orElse(at);
		Vec3 offset = at.subtract(point);
		if (offset.lengthSqr() < 1e-10)
			offset = at.subtract(Vec3.atCenterOf(pos));
		Direction face = Direction.getNearest(offset.x, offset.y, offset.z);
		BlockHitResult hit = new BlockHitResult(point, face, pos, false);
		UseOnContext context = new UseOnContext(level, null, InteractionHand.MAIN_HAND, stack, hit);
		for (ItemAbility ability : abilities())
		{
			if (!stack.canPerformAction(ability) || !allowed(level, hit, ability))
				continue;
			BlockState result = block.state().getToolModifiedState(context, ability, true);
			if (result != null && result != block.state())
				return new TransportToolUse(block, context, ability, result);
		}
		return null;
	}

	private static boolean allowed(ServerLevel level, BlockHitResult hit, ItemAbility ability)
	{
		if (ability == ItemAbilities.SHOVEL_FLATTEN)
			return hit.getDirection() != Direction.DOWN && level.isEmptyBlock(hit.getBlockPos().above());
		return hit.getDirection() != Direction.DOWN || ability != ItemAbilities.HOE_TILL && ability != ItemAbilities.SHOVEL_DOUSE;
	}

	void charge(ServerLevel level, ItemStack copy)
	{
		if (copy.is(Items.FIRE_CHARGE) && this.ability == ItemAbilities.FIRESTARTER_LIGHT)
			copy.shrink(1);
		else if (copy.isDamageableItem())
			copy.hurtAndBreak(1, level, null, broken ->
			{
			});
	}

	boolean apply(ServerLevel level)
	{
		if (!this.block.present(level) || !this.context.getItemInHand().canPerformAction(this.ability))
			return false;
		BlockState result = this.block.state().getToolModifiedState(this.context, this.ability, false);
		if (result != this.expected || !this.block.present(level) || !level.setBlockAndUpdate(this.block.pos(), result))
			return false;
		level.gameEvent(GameEvent.BLOCK_CHANGE, this.block.pos(), GameEvent.Context.of(result));
		return true;
	}
}
