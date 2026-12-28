/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticAim;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BioBallisticLauncherBlock extends BioBallisticOrganBlock
{
	// The chamber and barrel stay on the vertical axis. Only the renderer applies aim_pitch.
	private static final VoxelShape SHAPE = Shapes.or(BASE_SHAPE,
			box(7.25, 1, 2.125, 8.75, 5.125, 4.125),
			box(3, 2.5, 3, 13, 4, 13),
			box(3.25, 4, 3.25, 12.75, 6, 12.75),
			box(3.625, 6, 3.625, 12.375, 7.75, 12.375),
			box(2.75, 2.5, 4.125, 13.25, 8.25, 11.875),
			box(3.875, 7.75, 3.875, 12.125, 14.375, 12.125),
			box(2.625, 8.25, 5.25, 13.375, 9.625, 10.75),
			box(2.75, 12.625, 5.375, 13.25, 13.5, 10.625));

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
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
	{
		if (!player.getMainHandItem().isEmpty() || player.isShiftKeyDown() || player.isSpectator())
			return InteractionResult.PASS;
		if (level instanceof ServerLevel server && player instanceof ServerPlayer user)
		{
			if (!server.mayInteract(user, pos) || !user.mayUseItemAt(pos, hit.getDirection(), ItemStack.EMPTY))
				return InteractionResult.FAIL;
			BallisticNetwork network = BallisticNetwork.get(server);
			NetworkEngine.sendToPlayer(user, new S2CBallisticAim(server.dimension().location(), pos, Vec3.ZERO,
					network.phase(pos), network.snapshot(pos), S2CBallisticAim.Mode.CONFIGURE));
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected void configure(ItemStack stack, ServerLevel level, BlockPos pos, Player player)
	{
		CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		if (!data.contains(RECEIVER) || !level.dimension().location().toString().equals(data.getString(DIMENSION)))
		{
			BallisticNetwork network = BallisticNetwork.get(level);
			if (player instanceof ServerPlayer server)
				NetworkEngine.sendToPlayer(server, new S2CBallisticAim(level.dimension().location(), pos,
						network.aim(pos).orElseGet(() -> Vec3.directionFromRotation(-25, player.getYRot()).scale(1.2)), network.phase(pos), network.snapshot(pos), S2CBallisticAim.Mode.AIM));
			return;
		}
		BlockPos target = BlockPos.of(data.getLong(RECEIVER));
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag ->
		{
			tag.remove(RECEIVER);
			tag.remove(DIMENSION);
		});
		boolean high = player.isShiftKeyDown();
		if (!BallisticNetwork.get(level).configure(pos, target, high))
			player.displayClientMessage(message("invalid_receiver"), true);
		else
			player.displayClientMessage(message(high ? "linked_high" : "linked_low", target.toShortString()), true);
	}
}
