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
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.content.registration.RecipeReg;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.data.recipe.input.LarvaMorphRecipeInput;
import com.arcanc.biomorphosis.data.tags.base.BioEntityTags;
import com.arcanc.biomorphosis.util.inventory.item.IngredientAllocation;
import com.google.common.base.Preconditions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

public record LarvaMorphRecipe(List<IngredientWithSize> ingredients, EntityType<?> result, int duration) implements Recipe<LarvaMorphRecipeInput>
{
	private static final Codec<List<IngredientWithSize>> INGREDIENTS =
			ExtraCodecs.nonEmptyList(IngredientWithSize.CODEC.codec().listOf());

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
		return this.result != EntityReg.MOB_LARVA.getEntityHolder().get() &&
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

	@Override
	public boolean matches(LarvaMorphRecipeInput input, Level level)
	{
		if (!isAvailable(level))
			return false;
		List<ItemStack> deposited = input.deposits();
		long required = this.ingredients.stream().mapToLong(IngredientWithSize :: amount).sum();
		return deposited.stream().mapToLong(ItemStack :: getCount).sum() == required &&
				assignDeposits(new IngredientAllocation(this.ingredients, deposited), deposited);
	}

	@Override
	public ItemStack assemble(LarvaMorphRecipeInput input, HolderLookup.Provider registries)
	{
		return ItemStack.EMPTY;
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries)
	{
		return ItemStack.EMPTY;
	}

	@Override
	public NonNullList<Ingredient> getIngredients()
	{
		NonNullList<Ingredient> inputs = NonNullList.create();
		for (IngredientWithSize ingredient : this.ingredients)
			inputs.add(ingredient.ingredient());
		return inputs;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height)
	{
		return false;
	}

	@Override
	public boolean isSpecial()
	{
		return true;
	}

	@Override
	public RecipeSerializer<LarvaMorphRecipe> getSerializer()
	{
		return RecipeReg.LARVA_MORPH_RECIPE.getSerializer().get();
	}

	@Override
	public RecipeType<LarvaMorphRecipe> getType()
	{
		return RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get();
	}

	public static final class LarvaMorphRecipeSerializer implements RecipeSerializer<LarvaMorphRecipe>
	{
		private static final MapCodec<LarvaMorphRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.
				group(
						INGREDIENTS.fieldOf("ingredients").forGetter(LarvaMorphRecipe :: ingredients),
						BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("result").forGetter(LarvaMorphRecipe :: result),
						ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(LarvaMorphRecipe :: duration)).
				apply(instance, LarvaMorphRecipe :: new));

		private static final StreamCodec<RegistryFriendlyByteBuf, LarvaMorphRecipe> STREAM_CODEC = StreamCodec.composite(
				IngredientWithSize.STREAM_CODEC.
						apply(ByteBufCodecs.list()),
				LarvaMorphRecipe :: ingredients,
				ByteBufCodecs.registry(Registries.ENTITY_TYPE),
				LarvaMorphRecipe :: result,
				ByteBufCodecs.VAR_INT,
				LarvaMorphRecipe :: duration,
				LarvaMorphRecipe :: new);

		@Override
		public MapCodec<LarvaMorphRecipe> codec()
		{
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, LarvaMorphRecipe> streamCodec()
		{
			return STREAM_CODEC;
		}
	}
}
