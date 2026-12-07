/**
 * @author ArcAnc
 * Created at: 05.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jei.ingredient;

import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.biomorphosis.util.inventory.item.StackWithChance;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.function.BiConsumer;

public class StackWithChanceRenderer implements IIngredientRenderer<StackWithChance>
{
	private final BiConsumer<ITooltipBuilder, ItemStack> setTooltipItem;

	public StackWithChanceRenderer(BiConsumer<ITooltipBuilder, ItemStack> setTooltipItem)
	{
		this.setTooltipItem = setTooltipItem;
	}

    @Override
    public void render(GuiGraphics guiGraphics, StackWithChance ingredient)
    {
        ItemStack stack = ingredient.stack();
        if (stack.isEmpty())
            return;
        Minecraft mc = RenderHelper.mc();
        guiGraphics.renderItem(stack, 0,0);
        guiGraphics.renderItemDecorations(mc.font, stack, 0,0);

        guiGraphics.drawString(mc.font, RenderHelper.formatChance(ingredient.chance()), 0, 20, -1, false);
    }

	@Override
	public List<Component> getTooltip(StackWithChance ingredient, TooltipFlag tooltipFlag)
	{
		return RenderHelper.getItemTooltipLines(ingredient.stack(), tooltipFlag);
	}

	@Override
	public void getTooltip(ITooltipBuilder tooltip, StackWithChance ingredient, TooltipFlag tooltipFlag)
	{
		ItemStack stack = ingredient.stack();
		tooltip.clear();
		tooltip.addAll(RenderHelper.getItemTooltipLines(stack, tooltipFlag));
		this.setTooltipItem.accept(tooltip, stack);
	}
}
