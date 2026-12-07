/**
 * @author ArcAnc
 * Created at: 01.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jei;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.integration.jei.ingredient.IngredientWithSizeHelper;
import com.arcanc.biomorphosis.integration.jei.ingredient.IngredientWithSizeRenderer;
import com.arcanc.biomorphosis.integration.jei.ingredient.StackWithChanceHelper;
import com.arcanc.biomorphosis.integration.jei.ingredient.StackWithChanceRenderer;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.biomorphosis.util.inventory.item.StackWithChance;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

@JeiPlugin
public class BioJeiPlugin implements IModPlugin
{
	private @Nullable IIngredientManager ingredientManager;

	@Override
	public void registerIngredients(IModIngredientRegistration registration)
	{
		registration.register(BioIngredientTypes.INGREDIENT_WITH_SIZE_TYPE, Set.of(),
				new IngredientWithSizeHelper(this :: itemRecipeUid), new IngredientWithSizeRenderer(this :: setTooltipItem), IngredientWithSize.CODEC.codec());
		registration.register(BioIngredientTypes.STACK_WITH_CHANCE_TYPE, Set.of(),
				new StackWithChanceHelper(this :: itemRecipeUid), new StackWithChanceRenderer(this :: setTooltipItem), StackWithChance.CODEC);
	}

	private @Nullable Object itemRecipeUid(ItemStack stack)
	{
		return this.ingredientManager == null ? null :
				this.ingredientManager.getIngredientHelper(VanillaTypes.ITEM_STACK).getUid(stack, UidContext.Recipe);
	}

	private void setTooltipItem(ITooltipBuilder tooltip, ItemStack stack)
	{
		if (this.ingredientManager != null && !stack.isEmpty())
			this.ingredientManager.createTypedIngredient(VanillaTypes.ITEM_STACK, stack, false).ifPresent(tooltip :: setIngredient);
	}

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration)
    {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ChamberRecipeCategory(guiHelper),
				new LarvaMorphRecipeCategory(guiHelper),
                new CrusherRecipeCategory(guiHelper),
                new SqueezerRecipeCategory(guiHelper),
                new StomachRecipeCategory(guiHelper),
                new ForgeRecipeCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration)
    {
		this.ingredientManager = registration.getIngredientManager();
        ClientLevel level = RenderHelper.mc().level;
        if (level == null)
            return;
        RecipeManager recipeManager = level.getRecipeManager();
        registration.addRecipes(ChamberRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get()));
        registration.addRecipes(CrusherRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.CRUSHER_RECIPE.getRecipeType().get()));
	    registration.addRecipes(SqueezerRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.SQUEEZER_RECIPE.getRecipeType().get()));
        registration.addRecipes(StomachRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.STOMACH_RECIPE.getRecipeType().get()));
        registration.addRecipes(ForgeRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.FORGE_RECIPE.getRecipeType().get()));
		registration.addRecipes(LarvaMorphRecipeCategory.RECIPE_TYPE, recipeManager.getAllRecipesFor(Registration.RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration)
    {
        registration.addRecipeCatalyst(Registration.BlockReg.MULTIBLOCK_CHAMBER, ChamberRecipeCategory.RECIPE_TYPE);
		registration.addRecipeCatalyst(Registration.BlockReg.MULTIBLOCK_CHAMBER, LarvaMorphRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(Registration.BlockReg.CRUSHER, CrusherRecipeCategory.RECIPE_TYPE);
	    registration.addRecipeCatalyst(Registration.BlockReg.SQUEEZER, SqueezerRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(Registration.BlockReg.STOMACH, StomachRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(Registration.BlockReg.FORGE, ForgeRecipeCategory.RECIPE_TYPE);
    }
    
    @Override
    public ResourceLocation getPluginUid()
    {
        return Database.Integration.JeiInfo.ID;
    }
}
