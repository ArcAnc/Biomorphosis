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
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class CargoActions
{
	private CargoActions()
	{
	}

	static boolean plan(WorldAction action, InteractionExecutionPlan plan, InteractionParticipant.Cargo cargo,
						@Nullable InteractionParticipant actor, ItemStack stack)
	{
		ServerLevel level = plan.level();
		Vec3 at = plan.contact().location().position();
		BlockPos pos = BlockPos.containing(at);
		return switch (action.kind())
		{
			case STIMULATE -> plan.act(() -> PeristalticNetwork.get(level).stimulate(plan.contact().space(), action.power()));
			case REPAIR -> actor instanceof InteractionParticipant.ObjectView view && repair(action, plan, view);
			case HEAT -> !stack.isEmpty() && PeristalticNetwork.get(level).heat(plan, cargo, action.power(),
					() -> smelt(action, plan, stack));
			case SMELT -> smelt(action, plan, stack);
			case WEATHER -> stack.getItem() instanceof BlockItem item && WeatheringCopper.getNext(item.getBlock()).
					filter(block -> block.asItem() != Items.AIR && plan.replaceResource(action.participant(),
							new StackResources.Item(stack.transmuteCopy(block.asItem(), stack.getCount())))).isPresent();
			case BOUNCE, BLINK -> deflect(action, plan, cargo);
			case VIBRATION -> plan.act(() ->
			{
				level.gameEvent(null, GameEvent.STEP, pos);
				return true;
			});
			case EXPLODE -> action.power() <= 4 && level.isAreaLoaded(pos, 12) && action.consume(plan) &&
					plan.act(() ->
					{
						level.explode(null, at.x, at.y, at.z, action.power(), Level.ExplosionInteraction.TNT);
						return true;
					});
			case HATCH -> action.consume(plan) && plan.act(() ->
			{
				if (level.random.nextInt(8) != 0)
					return true;
				Chicken chicken = EntityType.CHICKEN.create(level);
				if (chicken == null)
					return false;
				chicken.setAge(-24000);
				chicken.moveTo(at.x, at.y, at.z);
				return level.addFreshEntity(chicken);
			});
			case BURST -> action.consume(plan) && plan.act(() -> burst(action, level, at, stack));
			default -> false;
		};
	}

	private static boolean smelt(WorldAction action, InteractionExecutionPlan plan, ItemStack stack)
	{
		if (stack.isEmpty())
			return false;
		SingleRecipeInput input = new SingleRecipeInput(stack.copyWithCount(1));
		ServerLevel level = plan.level();
		RecipeHolder<SmeltingRecipe> recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level).orElse(null);
		if (recipe == null)
			return false;
		ItemStack output = recipe.value().assemble(input, level.registryAccess());
		int count = output.getCount() * stack.getCount();
		return !output.isEmpty() && count <= output.getMaxStackSize() &&
				plan.replaceResource(action.participant(), new StackResources.Item(output.copyWithCount(count)));
	}

	private static boolean repair(WorldAction action, InteractionExecutionPlan plan, InteractionParticipant.ObjectView view)
	{
		WorldObjectManager objects = WorldObjectManager.get(plan.level());
		if (!view.present(plan.level()) || !(objects.find(view.id()).orElseThrow().object() instanceof VesselObject vessel) ||
				vessel.integrity() >= vessel.tissue().integrity())
			return false;
		float integrity = Math.min(vessel.tissue().integrity(), vessel.integrity() + action.power());
		VesselObject healed = new VesselObject(vessel.id(), vessel.owner(), vessel.profile(), vessel.tissue(), vessel.path(), vessel.anchors(),
				vessel.contacts(), integrity, vessel.topologyVersion(), vessel.geometryVersion(), vessel.dye(), vessel.wall());
		return action.consume(plan) && plan.act(() -> objects.replace(healed, view.revision()).isPresent());
	}

	private static boolean deflect(WorldAction action, InteractionExecutionPlan plan, InteractionParticipant.Cargo cargo)
	{
		if (!(cargo.cargo().movement().orElse(null) instanceof BallisticMedium.Flight flight))
			return false;
		Vec3 at = cargo.cargo().position().position();
		Vec3 velocity = flight.velocity();
		if (action.kind() == WorldAction.Kind.BOUNCE)
			return plan.deflect(action.participant(), at, velocity.scale(action.power()));
		ServerLevel level = plan.level();
		Vec3 end = at.add(velocity.normalize().scale(action.radius()));
		BlockPos pos = BlockPos.containing(end);
		if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) ||
				!level.isAreaLoaded(pos, 1) || !level.noCollision(AABB.ofSize(end, 0.28, 0.28, 0.28)))
			return false;
		return plan.deflect(action.participant(), end, velocity);
	}

	private static boolean burst(WorldAction action, ServerLevel level, Vec3 at, ItemStack stack)
	{
		PotionContents potion = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		if (potion.hasEffects() || action.effect().isPresent())
		{
			AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
			cloud.setRadius(action.radius());
			cloud.setDuration(100);
			cloud.setPotionContents(potion);
			action.effect().ifPresent(effect -> cloud.addEffect(new MobEffectInstance(effect)));
			return level.addFreshEntity(cloud);
		}
		int radius = action.radius();
		BlockPos center = BlockPos.containing(at);
		if (!level.isAreaLoaded(center, radius + 1))
			return false;
		int limit = stack.isEmpty() && action.state().isPresent() ? action.amount() / 1000 : action.amount();
		if (limit == 0)
			return false;
		int placed = 0;
		for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 1, radius)))
		{
			if (center.distSqr(cursor) > radius * radius)
				continue;
			BlockPos pos = cursor.immutable();
			if (WorldAction.automated(level, pos, stack, player ->
			{
				if (stack.is(Items.BONE_MEAL))
					return BoneMealItem.applyBonemeal(stack.copy(), level, pos, player);
				if (action.state().isPresent())
					return BlockActions.place(level, pos, action.state().get(), player);
				if (stack.getItem() instanceof BlockItem item)
					return BlockActions.place(level, pos, item.getBlock().defaultBlockState(), player);
				return level.getBlockState(pos).is(BlockTags.FIRE) && level.removeBlock(pos, false);
			}) && ++placed >= limit)
				break;
		}
		return placed > 0;
	}
}
