/**
 * @author ArcAnc
 * Created at: 02.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jei.ingredient;

import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.integration.jei.BioIngredientTypes;
import com.arcanc.biomorphosis.util.Database;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.stream.Collectors;

public class IngredientWithSizeHelper implements IIngredientHelper<IngredientWithSize>
{
	private final Function<ItemStack, @Nullable Object> itemRecipeUid;

	public IngredientWithSizeHelper(Function<ItemStack, @Nullable Object> itemRecipeUid)
	{
		this.itemRecipeUid = itemRecipeUid;
	}

    @Override
    public IIngredientType<IngredientWithSize> getIngredientType()
    {
        return BioIngredientTypes.INGREDIENT_WITH_SIZE_TYPE;
    }

    @Override
    public String getDisplayName(IngredientWithSize ingredient)
    {
        return ingredient.getItems().findFirst().orElse(ItemStack.EMPTY).getHoverName().getString();
    }
    
	@Override
	public String getUniqueId(IngredientWithSize ingredient, UidContext context)
	{
		return ingredient.getItems().
				map(BioIngredientTypes :: stackIdentity).
				map(Object :: toString).
				sorted().
				collect(Collectors.joining(",", "sized[", "]"));
	}

	@Override
	public Object getUid(IngredientWithSize ingredient, UidContext context)
	{
		ItemStack[] stacks = ingredient.ingredient().getItems();
		if (context == UidContext.Recipe && stacks.length == 1)
		{
			Object uid = this.itemRecipeUid.apply(stacks[0]);
			if (uid != null)
				return uid;
		}
		return ingredient.getItems().map(BioIngredientTypes :: stackIdentity).collect(Collectors.toUnmodifiableSet());
	}

	@Override
	public boolean isValidIngredient(IngredientWithSize ingredient)
	{
		return ingredient.amount() > 0 && ingredient.getItems().anyMatch(stack -> !stack.isEmpty());
	}

    @Override
    public ResourceLocation getResourceLocation(IngredientWithSize ingredient)
    {
        return Database.rl("ingredient_with_size");
    }

    @Override
    public IngredientWithSize copyIngredient(IngredientWithSize ingredient)
    {
        return new IngredientWithSize(ingredient.ingredient(), ingredient.amount());
    }

    @Override
    public String getErrorInfo(@Nullable IngredientWithSize ingredient) {
        return "";
    }
}
