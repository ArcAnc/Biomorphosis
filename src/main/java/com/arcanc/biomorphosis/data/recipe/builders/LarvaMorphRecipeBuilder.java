/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.recipe.builders;

import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

public final class LarvaMorphRecipeBuilder
{
	private final EntityType<?> result;
	private final int duration;
	private final List<IngredientWithSize> inputs = new ArrayList<>();

	private LarvaMorphRecipeBuilder(EntityType<?> result, int duration)
	{
		this.result = result;
		this.duration = duration;
	}

	public static LarvaMorphRecipeBuilder newBuilder(EntityType<?> result, int duration)
	{
		return new LarvaMorphRecipeBuilder(result, duration);
	}

	public LarvaMorphRecipeBuilder addInput(ItemLike item, int amount)
	{
		return addInput(Ingredient.of(item), amount);
	}

	public LarvaMorphRecipeBuilder addInput(Ingredient ingredient, int amount)
	{
		return addInput(new IngredientWithSize(ingredient, amount));
	}

	public LarvaMorphRecipeBuilder addInput(IngredientWithSize input)
	{
		this.inputs.add(input);
		return this;
	}

	public void save(RecipeOutput output)
	{
		output.accept(EntityType.getKey(this.result).withPrefix("larva_morph/"), build(), null);
	}

	public LarvaMorphRecipe build()
	{
		return new LarvaMorphRecipe(this.inputs, this.result, this.duration);
	}
}
