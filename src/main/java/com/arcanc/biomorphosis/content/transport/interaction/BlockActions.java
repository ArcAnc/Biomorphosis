/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class BlockActions
{
	private BlockActions()
	{
	}

	static boolean plan(WorldAction action, InteractionExecutionPlan plan, @Nullable InteractionParticipant actor, ItemStack stack)
	{
		ServerLevel level = plan.level();
		BlockPos pos;
		if (actor instanceof InteractionParticipant.BlockView block)
			pos = block.pos();
		else if (actor instanceof InteractionParticipant.FluidView fluid)
			pos = fluid.pos();
		else
			return false;
		if (!actor.present(level) || !level.isAreaLoaded(pos, 1))
			return false;
		BlockState state = level.getBlockState(pos);
		BlockPos above = pos.above();
		boolean prepared = switch (action.kind())
		{
			case HARVEST -> state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) &&
					stack.canPerformAction(ItemAbilities.HOE_DIG) && action.wear(plan, stack);
			case MINE -> !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0 &&
					(!state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state)) && action.wear(plan, stack);
			case BRUSH -> level.getBlockEntity(pos) instanceof BrushableBlockEntity && action.wear(plan, stack);
			case FISH -> state.getFluidState().is(FluidTags.WATER) && level.isEmptyBlock(above) && action.wear(plan, stack);
			case PLACE -> stack.is(net.minecraft.tags.ItemTags.PLANKS) && stack.getItem() instanceof BlockItem item &&
					!item.getBlock().defaultBlockState().hasBlockEntity() &&
					stack.getComponentsPatch().isEmpty() && action.consume(plan);
			case PLANT -> stack.getItem() instanceof BlockItem && level.isEmptyBlock(above) && action.consume(plan);
			case COLLECT_HONEY -> state.getBlock() instanceof BeehiveBlock && state.getValue(BeehiveBlock.HONEY_LEVEL) == 5 &&
					action.exchange(plan, new StackResources.Item(Items.HONEY_BOTTLE.getDefaultInstance()));
			case COLLECT_FLUID -> state.getBlock() instanceof LiquidBlock && !state.hasBlockEntity() &&
					state.getFluidState().isSource() &&
					plan.collect(action.participant(), new StackResources.Fluid(
							new FluidStack(state.getFluidState().getType(), FluidType.BUCKET_VOLUME)));
			case FILL_BUCKET -> state.getBlock() instanceof BucketPickup && state.getFluidState().isSource() &&
					state.getFluidState().getType().getBucket() != Items.AIR &&
					action.exchange(plan, new StackResources.Item(state.getFluidState().getType().getBucket().getDefaultInstance()));
			case EMPTY_BUCKET -> stack.getItem() instanceof BucketItem && !stack.is(Items.BUCKET) && level.isEmptyBlock(above) &&
					action.exchange(plan, new StackResources.Item(Items.BUCKET.getDefaultInstance()));
			case ABSORB_WATER -> state.is(Blocks.WATER) && action.exchange(plan, new StackResources.Item(Items.WET_SPONGE.getDefaultInstance()));
			case PRIME -> action.wear(plan, stack);
			case PULSE, NOTE -> true;
			default -> action.consume(plan);
		};
		return prepared && plan.act(() -> actor.present(level) && WorldAction.automated(level, pos, stack,
				player -> apply(action, plan, pos, state, player)));
	}

	private static boolean apply(WorldAction action, InteractionExecutionPlan plan, BlockPos pos, BlockState state, ServerPlayer player)
	{
		ServerLevel level = plan.level();
		ItemStack held = player.getMainHandItem();
		BlockPos above = pos.above();
		return switch (action.kind())
		{
			case HARVEST -> harvest(level, pos, state, player);
			case MINE -> state.canHarvestBlock(level, pos, player) && player.gameMode.destroyBlock(pos) && level.getBlockState(pos) != state;
			case BRUSH -> level.getBlockEntity(pos) instanceof BrushableBlockEntity brush && brush.brush(level.getGameTime(), player, Direction.UP);
			case FISH -> fish(level, pos, player);
			case PLACE ->
			{
				Vec3 normal = plan.contact().axis();
				Direction face = Direction.getNearest(normal.x, normal.y, normal.z);
				yield place(level, pos.relative(face), ((BlockItem)held.getItem()).getBlock().defaultBlockState(), player, face);
			}
			case PLANT -> place(level, above, ((BlockItem)held.getItem()).getBlock().defaultBlockState(), player);
			case FERTILIZE -> BoneMealItem.applyBonemeal(held, level, pos, player);
			case COLLECT_HONEY -> level.setBlockAndUpdate(pos, state.setValue(BeehiveBlock.HONEY_LEVEL, 0));
			case WAX -> HoneycombItem.getWaxed(state).filter(result -> level.setBlockAndUpdate(pos, result)).isPresent();
			case COLLECT_FLUID -> mayBreak(level, pos, state, player) && level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			case FILL_BUCKET ->
			{
				if (!mayBreak(level, pos, state, player))
					yield false;
				BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
				ItemStack picked = ((BucketPickup)state.getBlock()).pickupBlock(player, level, pos, state);
				if (ItemStack.matches(picked, state.getFluidState().getType().getBucket().getDefaultInstance()))
					yield true;
				if (level.getBlockState(pos) != state)
					snapshot.restore();
				yield false;
			}
			case EMPTY_BUCKET -> level.mayInteract(player, above) && ((BucketItem)held.getItem()).emptyContents(player, level, above, null, held);
			case ABSORB_WATER -> mayBreak(level, pos, state, player) && level.removeBlock(pos, false);
			case CHANGE_BLOCK -> action.state().filter(result -> !state.hasBlockEntity() && !result.hasBlockEntity() &&
					result != state && state.getDestroySpeed(level, pos) >= 0 && mayBreak(level, pos, state, player) &&
					level.setBlockAndUpdate(pos, result)).isPresent();
			case HYDRATE -> state.hasProperty(FarmBlock.MOISTURE) && state.getValue(FarmBlock.MOISTURE) < 7 &&
					level.setBlockAndUpdate(pos, state.setValue(FarmBlock.MOISTURE, 7));
			case EXTINGUISH -> state.is(BlockTags.FIRE) ? level.removeBlock(pos, false) :
					state.getOptionalValue(BlockStateProperties.LIT).orElse(false) &&
							level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
			case IGNITE -> place(level, above, Blocks.FIRE.defaultBlockState(), player);
			case GROW_NORPH -> place(level, above, Registration.BlockReg.NORPH.get().defaultBlockState(), player);
			case PRIME ->
			{
				if (!state.is(Blocks.TNT) || !mayBreak(level, pos, state, player))
					yield false;
				state.onCaughtFire(level, pos, Direction.UP, player);
				yield level.removeBlock(pos, false);
			}
			case NOTE ->
			{
				if (!state.is(Blocks.NOTE_BLOCK) || !level.isEmptyBlock(above))
					yield false;
				level.blockEvent(pos, state.getBlock(), 0, 0);
				level.gameEvent(player, GameEvent.NOTE_BLOCK_PLAY, pos);
				yield true;
			}
			case PULSE -> pulse(level, pos, state, plan.contact().space());
			default -> false;
		};
	}

	private static boolean pulse(ServerLevel level, BlockPos pos, BlockState state, UUID space)
	{
		if (state.getBlock() instanceof ButtonBlock button && !state.getValue(ButtonBlock.POWERED))
		{
			button.press(state, level, pos, null);
			return true;
		}
		if (!(state.getBlock() instanceof BasePressurePlateBlock))
			return false;
		BlockState pressed = state.hasProperty(BlockStateProperties.POWERED) ? state.setValue(BlockStateProperties.POWERED, true) :
				state.setValue(BlockStateProperties.POWER, PeristalticNetwork.get(level).signal(space));
		if (pressed == state || !level.setBlockAndUpdate(pos, pressed))
			return false;
		level.updateNeighborsAt(pos.below(), state.getBlock());
		level.scheduleTick(pos, state.getBlock(), 10);
		return true;
	}

	public static boolean mayBreak(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player)
	{
		return !CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, pos, state).isCanceled() && level.getBlockState(pos) == state;
	}

	public static boolean place(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player)
	{
		return place(level, pos, state, player, Direction.UP);
	}

	private static boolean place(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, Direction face)
	{
		if (!level.isAreaLoaded(pos, 1) || !level.isEmptyBlock(pos) || !level.mayInteract(player, pos) ||
				!level.getWorldBorder().isWithinBounds(pos) || !state.canSurvive(level, pos) || state.hasBlockEntity())
			return false;
		BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
		if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS))
			return false;
		if (EventHooks.onBlockPlace(player, snapshot, face))
		{
			snapshot.restore();
			return false;
		}
		level.updateNeighborsAt(pos, state.getBlock());
		return true;
	}

	private static boolean harvest(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player)
	{
		if (!(state.getBlock() instanceof CropBlock crop) || !mayBreak(level, pos, state, player))
			return false;
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, player.getMainHandItem());
		ItemStack seed = crop.getCloneItemStack(level, pos, state);
		Optional<ItemStack> replant = drops.stream().filter(drop -> drop.is(seed.getItem())).findFirst();
		if (!level.setBlockAndUpdate(pos, replant.isPresent() ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState()))
			return false;
		replant.ifPresent(drop -> drop.shrink(1));
		for (ItemStack drop : drops)
			Block.popResource(level, pos, drop);
		return true;
	}

	private static boolean fish(ServerLevel level, BlockPos pos, ServerPlayer player)
	{
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).
				withParameter(LootContextParams.TOOL, player.getMainHandItem()).create(LootContextParamSets.FISHING);
		LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING_FISH);
		for (ItemStack drop : table.getRandomItems(params))
			Block.popResource(level, pos.above(), drop);
		return true;
	}
}
