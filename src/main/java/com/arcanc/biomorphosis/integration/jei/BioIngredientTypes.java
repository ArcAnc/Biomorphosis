/**
 * @author ArcAnc
 * Created at: 02.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jei;

import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.helper.ItemHelper;
import com.arcanc.biomorphosis.util.inventory.item.StackWithChance;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

public class BioIngredientTypes
{
    public static final IIngredientType<StackWithChance> STACK_WITH_CHANCE_TYPE = () -> StackWithChance.class;

    public static final IIngredientType<IngredientWithSize> INGREDIENT_WITH_SIZE_TYPE = () -> IngredientWithSize.class;

	public static void addSizedInput(IRecipeLayoutBuilder builder, IRecipeSlotBuilder slot, IngredientWithSize ingredient)
	{
		List<ItemStack> stacks = ingredient.getItems().filter(stack -> !stack.isEmpty()).toList();
		if (stacks.isEmpty())
			return;

		slot.addIngredients(INGREDIENT_WITH_SIZE_TYPE, stacks.stream().
				map(stack -> new IngredientWithSize(Ingredient.of(stack.copyWithCount(1)), stack.getCount())).
				toList());
		IIngredientAcceptor<?> lookup = builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(stacks);
		builder.createFocusLink(slot, lookup);
	}

	public static void addChanceOutput(IRecipeLayoutBuilder builder, IRecipeSlotBuilder slot, StackWithChance result)
	{
		if (result.stack().isEmpty())
			return;

		slot.addIngredient(STACK_WITH_CHANCE_TYPE, result);
		IIngredientAcceptor<?> lookup = builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(result.stack());
		builder.createFocusLink(slot, lookup);
	}

	public static StackIdentity stackIdentity(ItemStack stack)
	{
		return new StackIdentity(ItemHelper.getRegistryName(stack.getItem()), stack.getComponentsPatch(), stack.getCount());
	}

	public record StackIdentity(ResourceLocation item, DataComponentPatch components, int count)
	{
	}
}
