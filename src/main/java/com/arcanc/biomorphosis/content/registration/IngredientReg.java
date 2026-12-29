/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.Database;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class IngredientReg
{
	public static final DeferredRegister<IngredientType<?>> INGREDIENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, Database.MOD_ID);

	public static final DeferredHolder<IngredientType<?>, IngredientType<IngredientWithSize>> SIZED_INGREDIENT = INGREDIENT_TYPES.register(
			"sized_ingredient",
			() -> new IngredientType<>(IngredientWithSize.CODEC, IngredientWithSize.STREAM_CODEC));

	static void init (IEventBus bus)
	{
		INGREDIENT_TYPES.register(bus);
	}
}
