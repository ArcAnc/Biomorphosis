/**
 * @author ArcAnc
 * Created at: 07.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.recipe.input;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

public record LarvaMorphRecipeInput(List<ItemStack> deposits) implements RecipeInput
{
	@Override
	public ItemStack getItem(int index)
	{
		return this.deposits.get(index);
	}

	@Override
	public int size()
	{
		return this.deposits.size();
	}
}
