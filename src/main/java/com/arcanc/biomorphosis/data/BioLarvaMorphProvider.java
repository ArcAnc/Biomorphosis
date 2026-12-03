/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.data.recipe.builders.LarvaMorphRecipeBuilder;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BioLarvaMorphProvider extends BioRegistryData
{
	private final Map<ResourceLocation, LarvaMorphRecipe> recipes = new LinkedHashMap<>();

	@Override
	protected void addContent()
	{
		var flesh = Registration.ItemReg.FLESH_PIECE.get();
		addRecipe(LarvaMorphRecipeBuilder.newBuilder(Registration.EntityReg.MOB_SWARMLING.getEntityHolder().get(), 200).
				addInput(flesh, 8).
				addInput(Items.BONE_MEAL, 4));
		addRecipe(LarvaMorphRecipeBuilder.newBuilder(Registration.EntityReg.MOB_ZIRIS.getEntityHolder().get(), 300).
				addInput(flesh, 12).
				addInput(Items.FEATHER, 8));
		addRecipe(LarvaMorphRecipeBuilder.newBuilder(Registration.EntityReg.MOB_QUEEN_GUARD.getEntityHolder().get(), 400).
				addInput(flesh, 16).
				addInput(Items.IRON_INGOT, 8));
		addRecipe(LarvaMorphRecipeBuilder.newBuilder(Registration.EntityReg.MOB_INFESTOR.getEntityHolder().get(), 360).
				addInput(flesh, 16).
				addInput(Ingredient.of(Items.FERMENTED_SPIDER_EYE, Items.IRON_INGOT), 8));
	}

	private void addRecipe(LarvaMorphRecipeBuilder builder)
	{
		LarvaMorphRecipe recipe = builder.build();
		this.recipes.put(EntityType.getKey(recipe.result()), recipe);
	}

	@Override
	protected void registerContent(RegistrySetBuilder registrySetBuilder)
	{
		registrySetBuilder.add(Registration.LarvaMorphReg.RECIPE_KEY, context ->
				this.recipes.forEach((id, recipe) ->
						context.register(getResourceKey(Registration.LarvaMorphReg.RECIPE_KEY, id), recipe)));
	}
}
