/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.data.recipe.ChamberRecipe;
import com.arcanc.biomorphosis.data.recipe.CrusherRecipe;
import com.arcanc.biomorphosis.data.recipe.ForgeRecipe;
import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.data.recipe.SqueezerRecipe;
import com.arcanc.biomorphosis.data.recipe.StomachRecipe;
import com.arcanc.biomorphosis.data.recipe.input.ChamberRecipeInput;
import com.arcanc.biomorphosis.data.recipe.input.CrusherRecipeInput;
import com.arcanc.biomorphosis.data.recipe.input.ForgeRecipeInput;
import com.arcanc.biomorphosis.data.recipe.input.LarvaMorphRecipeInput;
import com.arcanc.biomorphosis.data.recipe.input.SqueezerRecipeInput;
import com.arcanc.biomorphosis.data.recipe.input.StomachRecipeInput;
import com.arcanc.biomorphosis.util.Database;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RecipeReg
{
	public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, Database.MOD_ID);
	public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, Database.MOD_ID);

	public static final RecipeEntry<CrusherRecipe, CrusherRecipeInput> CRUSHER_RECIPE = new RecipeEntry<>("crusher", CrusherRecipe.CrusherRecipeSerializer :: new);
	public static final RecipeEntry<StomachRecipe, StomachRecipeInput> STOMACH_RECIPE = new RecipeEntry<>("stomach", StomachRecipe.StomachRecipeSerializer :: new);
	public static final RecipeEntry<ForgeRecipe, ForgeRecipeInput> FORGE_RECIPE = new RecipeEntry<>("forge", ForgeRecipe.ForgeRecipeSerializer :: new);
	public static final RecipeEntry<ChamberRecipe, ChamberRecipeInput> CHAMBER_RECIPE = new RecipeEntry<>("chamber", ChamberRecipe.ChamberRecipeSerializer :: new);
	public static final RecipeEntry<SqueezerRecipe, SqueezerRecipeInput> SQUEEZER_RECIPE = new RecipeEntry<>("squeezer", SqueezerRecipe.SqueezerRecipeSerializer :: new);

	public static final RecipeEntry<LarvaMorphRecipe, LarvaMorphRecipeInput> LARVA_MORPH_RECIPE =
			new RecipeEntry<>("larva_morph", LarvaMorphRecipe.LarvaMorphRecipeSerializer :: new);

	public static class RecipeEntry<R extends Recipe<I>, I extends RecipeInput>
	{
		private final DeferredHolder<RecipeType<?>, RecipeType<R>> recipeType;
		private final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<R>> serializer;

		public RecipeEntry(String name, Supplier<RecipeSerializer<R>> serializer)
		{
			this.recipeType = RECIPE_TYPES.register(name, () -> new RecipeType<>()
			{
				@Override
				public String toString()
				{
					return Database.rl(name).toString();
				}
			});
			this.serializer = RECIPE_SERIALIZERS.register(name, serializer);
		}

		public DeferredHolder<RecipeType<?>, RecipeType<R>> getRecipeType()
		{
			return this.recipeType;
		}

		public DeferredHolder<RecipeSerializer<?>, RecipeSerializer<R>> getSerializer()
		{
			return this.serializer;
		}
	}

	static void init(IEventBus bus)
	{
		RECIPE_TYPES.register(bus);
		RECIPE_SERIALIZERS.register(bus);
	}
}
