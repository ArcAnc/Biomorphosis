/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public abstract class BioBallisticOrganBlock extends BioNorphDependentBlock<BioBallisticOrganBlockEntity> implements BlockInterfaces.IWrencheable
{
	protected static final String RECEIVER = Database.MOD_ID + "_ballistic_receiver";
	protected static final String DIMENSION = Database.MOD_ID + "_ballistic_dimension";
	protected static final VoxelShape BASE_SHAPE = Shapes.or(
			box(0.75, 0, 0.75, 15.25, 1.25, 15.25),
			box(2, 1.25, 2, 14, 2.5, 14),
			box(5.75, 0.5, 12.75, 10.25, 4.25, 15.25));

	protected BioBallisticOrganBlock(Properties props)
	{
		super(Registration.BETypeReg.BE_BALLISTIC_ORGAN, props);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state)
	{
		return RenderShape.INVISIBLE;
	}

	public static boolean isReceiver(BlockState state)
	{
		return state.getBlock() instanceof BioBallisticReceiverBlock;
	}

	public static boolean isReceiver(ServerLevel level, BlockPos pos)
	{
		return LoadedBlockShapes.state(level, pos).
				filter(BioBallisticOrganBlock :: isReceiver).
				isPresent();
	}

	public static boolean isLauncher(ServerLevel level, BlockPos pos)
	{
		return LoadedBlockShapes.state(level, pos).
				filter(state -> state.getBlock() instanceof BioBallisticLauncherBlock).
				isPresent();
	}

	public static Component message(String key, Object... arguments)
	{
		return Component.translatable(Database.MOD_ID + ".ballistics." + key, arguments);
	}

	@Override
	public final InteractionResult onUsed(ItemStack stack, UseOnContext context)
	{
		if (!(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null)
			return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
		Player player = context.getPlayer();
		BlockPos pos = context.getClickedPos();
		if (!player.mayUseItemAt(pos, context.getClickedFace(), stack) || !level.mayInteract(player, pos))
			return InteractionResult.FAIL;
		configure(stack, level, pos, player);
		return InteractionResult.CONSUME;
	}

	protected abstract void configure(ItemStack stack, ServerLevel level, BlockPos pos, Player player);

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
	{
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel && placer instanceof Player player &&
				level.getBlockEntity(pos) instanceof BioBallisticOrganBlockEntity organ)
			organ.setOwner(player.getUUID());
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving)
	{
		if (level instanceof ServerLevel server && !state.is(replacement.getBlock()))
			BallisticNetwork.get(server).removeOrgan(pos);
		super.onRemove(state, level, pos, replacement, moving);
	}
}
