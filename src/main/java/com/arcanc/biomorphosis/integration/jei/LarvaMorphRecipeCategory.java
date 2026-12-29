/**
 * @author ArcAnc
 * Created at: 07.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jei;

import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.RecipeReg;
import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.math.Axis;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public final class LarvaMorphRecipeCategory implements IRecipeCategory<RecipeHolder<LarvaMorphRecipe>>
{
	public static final RecipeType<RecipeHolder<LarvaMorphRecipe>> RECIPE_TYPE =
			RecipeType.createRecipeHolderType(RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().getId());
	private static final int WIDTH = 152;
	private static final int COLUMNS = 8;
	private static final int SLOT_STEP = 19;
	private static final int INPUT_Y = 3;
	private static final IDrawable SLOT_FRAME = new IDrawable()
	{
		@Override
		public int getWidth()
		{
			return 18;
		}

		@Override
		public int getHeight()
		{
			return 18;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y)
		{
			RenderHelper.renderRecipeSlot(graphics, x, y);
		}
	};

	private final IDrawable icon;
	private final IDrawable arrow;
	private final int height;

	public LarvaMorphRecipeCategory(IGuiHelper guiHelper)
	{
		this.icon = guiHelper.createDrawableItemStack(new ItemStack(BlockReg.MULTIBLOCK_CHAMBER));
		this.arrow = guiHelper.createAnimatedRecipeArrow(200);
		ClientLevel level = RenderHelper.mc().level;
		int maxInputs = level == null ? 1 : level.getRecipeManager().
				getAllRecipesFor(RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get()).
				stream().
				filter(holder -> holder.value().isAvailable(level)).
				mapToInt(holder -> holder.value().ingredients().size()).
				max().orElse(1);
		this.height = resultY(maxInputs) + 33;
	}

	@Override
	public RecipeType<RecipeHolder<LarvaMorphRecipe>> getRecipeType()
	{
		return RECIPE_TYPE;
	}

	@Override
	public Component getTitle()
	{
		return Component.translatable(Database.GUI.LarvaMorph.TITLE);
	}

	@Override
	public IDrawable getIcon()
	{
		return this.icon;
	}

	@Override
	public boolean isHandled(RecipeHolder<LarvaMorphRecipe> holder)
	{
		ClientLevel level = RenderHelper.mc().level;
		return level != null && holder.value().isAvailable(level);
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<LarvaMorphRecipe> holder, IFocusGroup focuses)
	{
		LarvaMorphRecipe recipe = holder.value();
		List<IngredientWithSize> inputs = recipe.ingredients();
		for (int index = 0; index < inputs.size(); index++)
		{
			int row = index / COLUMNS;
			int columns = Math.min(COLUMNS, inputs.size() - row * COLUMNS);
			int x = (WIDTH - (columns - 1) * SLOT_STEP - 16) / 2 + index % COLUMNS * SLOT_STEP;
			int y = INPUT_Y + row * SLOT_STEP;
			BioIngredientTypes.addSizedInput(builder,
					builder.addSlot(RecipeIngredientRole.INPUT, x, y).setBackground(SLOT_FRAME, -1, -1), inputs.get(index));
		}

		SpawnEggItem egg = SpawnEggItem.byId(recipe.result());
		if (egg != null)
			builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH / 2 - 8, resultY(inputs.size())).
					setBackground(SLOT_FRAME, -1, -1).
					addItemStack(new ItemStack(egg)).
					addRichTooltipCallback((slot, tooltip) ->
					{
						tooltip.getLines().clear();
						tooltip.add(recipe.result().getDescription());
					});
	}

	@Override
	public void draw(RecipeHolder<LarvaMorphRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY)
	{
		LarvaMorphRecipe recipe = holder.value();
		int y = resultY(recipe.ingredients().size());
		graphics.pose().pushPose();
		graphics.pose().translate((WIDTH + this.arrow.getHeight()) / 2f, y - this.arrow.getWidth() - 2, 0);
		graphics.pose().mulPose(Axis.ZP.rotationDegrees(90));
		this.arrow.draw(graphics);
		graphics.pose().popPose();
		Font font = RenderHelper.mc().font;
		Component name = recipe.result().getDescription();
		graphics.drawString(font, name, (WIDTH - font.width(name)) / 2, y + 21, 0x404040, false);
		RenderHelper.renderRecipeTime(graphics, 5, y + 4, recipe.duration());
	}

	@Override
	public int getWidth()
	{
		return WIDTH;
	}

	@Override
	public int getHeight()
	{
		return this.height;
	}

	private int resultY(int inputs)
	{
		return INPUT_Y + Math.ceilDiv(inputs, COLUMNS) * SLOT_STEP + this.arrow.getWidth() + 3;
	}
}
