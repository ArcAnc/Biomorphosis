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
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.IShearable;

final class EntityActions
{
	private EntityActions()
	{
	}

	static boolean plan(WorldAction action, InteractionExecutionPlan plan, InteractionParticipant.EntityView view, ItemStack stack)
	{
		ServerLevel level = plan.level();
		Entity entity = level.getEntity(view.id());
		if (entity == null || !entity.isAlive() || entity.isSpectator() || entity instanceof Player ||
				entity instanceof TamableAnimal pet && pet.isTame() || entity.getBoundingBox().distanceToSqr(plan.contact().location().position()) > 4)
			return false;
		if (action.kind() == WorldAction.Kind.COLLECT && entity instanceof ItemEntity drop)
		{
			if (!(plan.participant(action.participant()).orElse(null) instanceof InteractionParticipant.Cargo actor) ||
					drop.hasPickUpDelay() || drop.getTarget() != null || drop.getItem().isEmpty())
				return false;
			double radius = PeristalticMedium.pickupRadius(actor);
			Vec3 from = plan.contact().location().position();
			if (radius <= 0 || drop.getBoundingBox().distanceToSqr(from) > radius * radius ||
					LoadedBlockShapes.clip(level, new ClipContext(from, drop.getBoundingBox().getCenter(),
							ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drop)).
							filter(hit -> hit.getType() == HitResult.Type.MISS).isEmpty())
				return false;
			ItemStack picked = drop.getItem().copy();
			return plan.collect(action.participant(), new StackResources.Item(picked)) && plan.act(() ->
			{
				if (!drop.isAlive() || !ItemStack.matches(picked, drop.getItem()) || drop.hasPickUpDelay() || drop.getTarget() != null)
					return false;
				drop.discard();
				return true;
			});
		}
		if (!(entity instanceof LivingEntity living))
			return false;
		BlockPos pos = living.blockPosition();
		boolean prepared = switch (action.kind())
		{
			case MILK -> living instanceof Cow cow && !cow.isBaby() && (stack.is(Items.BUCKET) ||
					stack.is(Items.BOWL) && cow instanceof MushroomCow) &&
					action.exchange(plan, new StackResources.Item((stack.is(Items.BOWL) ? Items.MUSHROOM_STEW : Items.MILK_BUCKET).getDefaultInstance()));
			case SHEAR -> living instanceof IShearable && action.wear(plan, stack);
			case STRIKE -> living instanceof Enemy && (stack.isDamageableItem() ? action.wear(plan, stack) : action.consume(plan));
			case POTION -> stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).hasEffects() &&
					action.exchange(plan, new StackResources.Item(Items.GLASS_BOTTLE.getDefaultInstance()));
			case CLEANSE -> stack.is(Items.MILK_BUCKET) ? action.exchange(plan, new StackResources.Item(Items.BUCKET.getDefaultInstance())) :
					action.consume(plan);
			default -> action.consume(plan);
		};
		return prepared && plan.act(() -> living.isAlive() && WorldAction.automated(level, pos, stack, player ->
		{
			switch (action.kind())
			{
				case MILK ->
				{
					return true;
				}
				case FEED ->
				{
					if (!(living instanceof Animal animal) || !animal.isFood(stack) || animal.getAge() != 0 || !animal.canFallInLove())
						return false;
					animal.setInLove(null);
					return animal.isInLove();
				}
				case SHEAR ->
				{
					IShearable shearable = (IShearable)living;
					if (!shearable.isShearable(player, stack, level, pos))
						return false;
					for (ItemStack drop : shearable.onSheared(player, stack, level, pos))
						shearable.spawnShearedDrop(level, pos, drop);
					return true;
				}
				case NAME ->
				{
					Component name = stack.get(DataComponents.CUSTOM_NAME);
					if (!(living instanceof Mob mob) || name == null || name.equals(mob.getCustomName()))
						return false;
					mob.setCustomName(name);
					mob.setPersistenceRequired();
					return true;
				}
				case EQUIP ->
				{
					if (!(living instanceof Mob || living instanceof ArmorStand) || stack.isEmpty())
						return false;
					EquipmentSlot slot = living.getEquipmentSlotForItem(stack);
					if (!living.getItemBySlot(slot).isEmpty() || !living.canUseSlot(slot))
						return false;
					living.setItemSlot(slot, stack.copyWithCount(1));
					return true;
				}
				case DYE ->
				{
					if (!(living instanceof Sheep sheep) || sheep.isSheared() || !(stack.getItem() instanceof DyeItem dye) ||
							sheep.getColor() == dye.getDyeColor())
						return false;
					sheep.setColor(dye.getDyeColor());
					return true;
				}
				case CURE ->
				{
					return living instanceof ZombieVillager zombie && zombie.hasEffect(MobEffects.WEAKNESS) && !zombie.isConverting() &&
							zombie.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction() && zombie.isConverting();
				}
				case CLEANSE ->
				{
					return living.removeEffectsCuredBy(EffectCures.MILK);
				}
				case POTION ->
				{
					return potion(stack, living);
				}
				case STATUS ->
				{
					return action.effect().filter(effect -> living.addEffect(new MobEffectInstance(effect))).isPresent();
				}
				case STRIKE ->
				{
					DamageSource source = level.damageSources().playerAttack(player);
					float damage = action.power();
					if (plan.participant(action.participant()).orElse(null) instanceof InteractionParticipant.Cargo cargo)
						damage *= (float)Math.clamp(cargo.velocity().length() * 5, 0.25, 1.5);
					if (!living.hurt(source, EnchantmentHelper.modifyDamage(level, stack, living, source, damage)))
						return false;
					if (!stack.isEmpty())
						EnchantmentHelper.doPostAttackEffectsWithItemSource(level, living, source, stack);
					return true;
				}
				case FREEZE ->
				{
					if (!living.canFreeze())
						return false;
					living.setTicksFrozen(living.getTicksFrozen() + (int)action.power());
					return true;
				}
				case DOUSE ->
				{
					if (!living.isOnFire())
						return false;
					living.clearFire();
					return true;
				}
				case BURN ->
				{
					if (living.fireImmune() || living.isOnFire())
						return false;
					living.igniteForSeconds(action.power());
					return true;
				}
				default ->
				{
					return false;
				}
			}
		}));
	}

	static boolean potion(ItemStack stack, LivingEntity target)
	{
		boolean applied = false;
		for (MobEffectInstance effect : stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects())
			if (effect.getEffect().value().isInstantenous())
			{
				effect.getEffect().value().applyInstantenousEffect(null, null, target, effect.getAmplifier(), 1);
				applied = true;
			}
			else
				applied |= target.addEffect(new MobEffectInstance(effect));
		return applied;
	}
}
