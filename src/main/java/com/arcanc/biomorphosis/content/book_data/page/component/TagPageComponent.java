/**
 * @author ArcAnc
 * Created at: 02.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component;

import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.List;

public class TagPageComponent extends AbstractPageComponent
{
	private final List<ItemStack> toRender;
	private ItemStack displayed = ItemStack.EMPTY;

	public TagPageComponent(String tagType, ResourceLocation location)
	{
		super(0, 0, 18, 18, Component.empty());
		this.toRender = switch (tagType)
		{
			case "item" -> BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, location)).orElseThrow().stream().
					map(ItemStack :: new).
					toList();
			case "block" -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, location)).orElseThrow().stream().
					map(holder -> new ItemStack(holder.value())).
					toList();
			case "fluid" -> BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID, location)).orElseThrow().stream().
					map(holder -> new FluidStack(holder, 1)).
					map(FluidUtil :: getFilledBucket).
					toList();
			default -> throw new IllegalArgumentException("Unsupported tag registry " + tagType);
		};
		if (this.toRender.isEmpty())
			throw new IllegalArgumentException("Empty tag " + location);
	}

	@Override
	public boolean updatesContinuously()
	{
		return this.toRender.size() > 1 && this.displayed != RenderHelper.getStackAtCurrentTime(this.toRender);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		ItemStack stack = RenderHelper.getStackAtCurrentTime(this.toRender);
		this.displayed = stack;
		graphics.renderItem(stack, getX() + 1, getY() + 1);
		if (isHovered())
			GuiTooltips.show(graphics, RenderHelper.mc().font, stack, mouseX, mouseY);
	}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput)
    {

    }
}
