/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.recipe;

import com.arcanc.biomorphosis.content.entity.squad.SwarmUnit;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.data.tags.base.BioEntityTags;
import com.arcanc.biomorphosis.util.inventory.item.IngredientAllocation;
import com.google.common.base.Preconditions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

public record LarvaMorphRecipe(List<IngredientWithSize> ingredients, EntityType<?> result, int duration)
{
	private static final Codec<List<IngredientWithSize>> INGREDIENTS =
			ExtraCodecs.nonEmptyList(IngredientWithSize.CODEC.codec().listOf());

	public static final Codec<LarvaMorphRecipe> CODEC = RecordCodecBuilder.create(instance -> instance.
			group(
					INGREDIENTS.fieldOf("ingredients").forGetter(LarvaMorphRecipe :: ingredients),
					BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("result").forGetter(LarvaMorphRecipe :: result),
					ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(LarvaMorphRecipe :: duration)).
			apply(instance, LarvaMorphRecipe :: new));

	public LarvaMorphRecipe
	{
		ingredients = List.copyOf(ingredients);
		Preconditions.checkArgument(!ingredients.isEmpty(), "Larva morph recipes need at least one ingredient");
		Preconditions.checkArgument(ingredients.stream().allMatch(ingredient -> ingredient.amount() > 0),
				"Larva morph ingredient amounts must be positive");
		Preconditions.checkArgument(duration > 0, "Larva morph duration must be positive");
	}

	public boolean isAvailable(Level level)
	{
		return this.result != Registration.EntityReg.MOB_LARVA.getEntityHolder().get() &&
				this.result != Registration.EntityReg.MOB_QUEEN_GUARD.getEntityHolder().get() &&
				this.result.is(BioEntityTags.SWARM) && this.result.isEnabled(level.enabledFeatures()) &&
				SwarmUnit.allows(level, this.result);
	}

	public int acceptedCount(List<ItemStack> deposited, ItemStack offered)
	{
		List<ItemStack> stacks = new ArrayList<>(deposited);
		stacks.add(offered);
		IngredientAllocation allocation = new IngredientAllocation(this.ingredients, stacks);
		if (!assignDeposits(allocation, deposited))
			return 0;
		return allocation.assign(deposited.size(), offered.getCount());
	}

	public Optional<List<Integer>> depositedAmounts(List<ItemStack> deposited)
	{
		IngredientAllocation allocation = new IngredientAllocation(this.ingredients, deposited);
		if (!assignDeposits(allocation, deposited))
			return Optional.empty();
		return Optional.of(IntStream.range(0, this.ingredients.size()).
				map(ingredient -> this.ingredients.get(ingredient).amount() - allocation.remaining(ingredient)).
				boxed().
				toList());
	}

	private boolean assignDeposits(IngredientAllocation allocation, List<ItemStack> deposited)
	{
		for (int stack = 0; stack < deposited.size(); stack++)
		{
			int count = deposited.get(stack).getCount();
			if (allocation.assign(stack, count) != count)
				return false;
		}
		return true;
	}

	public boolean matches(List<ItemStack> deposited, Level level)
	{
		if (!isAvailable(level))
			return false;
		long required = this.ingredients.stream().mapToLong(IngredientWithSize :: amount).sum();
		return deposited.stream().mapToLong(ItemStack :: getCount).sum() == required &&
				assignDeposits(new IngredientAllocation(this.ingredients, deposited), deposited);
	}
}
