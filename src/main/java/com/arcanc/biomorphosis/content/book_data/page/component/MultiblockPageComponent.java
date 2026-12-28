/**
 * @author ArcAnc
 * Created at: 06.01.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component;


import com.arcanc.biomorphosis.content.block.multiblock.definition.DynamicMultiblockDefinition;
import com.arcanc.biomorphosis.content.block.multiblock.definition.GrowthPattern;
import com.arcanc.biomorphosis.content.block.multiblock.definition.IMultiblockDefinition;
import com.arcanc.biomorphosis.content.block.multiblock.definition.PartsMap;
import com.arcanc.biomorphosis.content.gui.component.info.InfoArea;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.pulselib.content.animatable.PItemAnimatable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class MultiblockPageComponent extends AbstractPageComponent
{
	private static final int SLOT_SIZE = 20;
	private static final int MAX_PER_ROW = 5;
	private static final int MATERIALS_WIDTH = MAX_PER_ROW * SLOT_SIZE;
	private static final int RESULT_WIDTH = 52;
	private static final int RESULT_ICON_SIZE = 36;
	private static final int ARROW_WIDTH = 22, ARROW_HEIGHT = 15;
	private static final int GAP = 6;

	private final List<IngredientWithSize> ingredients;
	private final ItemStack result;
	private final Component resultName;
	private final boolean cycles;
	private long displayedSecond;

	public MultiblockPageComponent(ResourceLocation multiblockAddress)
	{
		super(0, 0, 0, 0, Component.empty());
		Minecraft mc = RenderHelper.mc();
		Preview preview = preview(multiblockAddress);
		this.ingredients = preview.ingredients();
		this.result = new ItemStack(preview.block().getBlock());
		this.resultName = preview.block().getBlock().getName();
		this.cycles = this.ingredients.stream().anyMatch(ingredient -> ingredient.getItems().skip(1).findAny().isPresent());
		int inputHeight = SLOT_SIZE * Math.ceilDiv(this.ingredients.size(), MAX_PER_ROW);
		int resultHeight = this.result.isEmpty() ? mc.font.wordWrapHeight(this.resultName, RESULT_WIDTH) : RESULT_ICON_SIZE;
		setSize(this.ingredients.isEmpty() ? RESULT_WIDTH : MATERIALS_WIDTH + 2 * GAP + ARROW_WIDTH + RESULT_WIDTH,
				Math.max(inputHeight, Math.max(resultHeight, ARROW_HEIGHT)));
	}

	public static ItemStack previewResult(ResourceLocation multiblockAddress)
	{
		return new ItemStack(preview(multiblockAddress).block().getBlock());
	}

	private static Preview preview(ResourceLocation multiblockAddress)
	{
		Minecraft mc = RenderHelper.mc();
		ClientPacketListener connection = mc.getConnection();
		if (connection == null || mc.level == null)
			throw new IllegalStateException("A client level is required to show a multiblock");
		IMultiblockDefinition definition = connection.registryAccess().
				lookupOrThrow(Registration.MultiblockReg.DEFINITION_KEY).
				getOrThrow(ResourceKey.create(Registration.MultiblockReg.DEFINITION_KEY, multiblockAddress)).
				value();

		if (definition instanceof DynamicMultiblockDefinition dynamic)
		{
			BlockState placedBlock = dynamic.getPattern().map(GrowthPattern :: anchor).orElseGet(dynamic :: getAllowedBlockType);
			if (placedBlock == null)
				throw new IllegalArgumentException("Multiblock has no result block: " + multiblockAddress);
			return new Preview(List.of(), placedBlock);
		}
		PartsMap structure = definition.getStructure(mc.level, BlockPos.ZERO);
		return new Preview(List.copyOf(structure.getStructure()), structure.getPlacedBlock());
	}

	private record Preview(List<IngredientWithSize> ingredients, BlockState block)
	{
	}

	@Override
	public boolean updatesContinuously()
	{
		return this.result.getItem() instanceof PItemAnimatable<?> || this.cycles && this.displayedSecond != Util.getMillis() / 1000;
	}

	@Override
	protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
	{
		Minecraft mc = RenderHelper.mc();
		List<IngredientWithSize> ingredients = this.ingredients;
		this.displayedSecond = Util.getMillis() / 1000;

		int rows = Math.ceilDiv(ingredients.size(), MAX_PER_ROW);
		int centerX = getX() + MATERIALS_WIDTH / 2;
		int startY = getY() + (getHeight() - rows * SLOT_SIZE) / 2;
		for (int row = 0; row < rows; row++)
		{
			int start = row * MAX_PER_ROW;
			int end = Math.min(start + MAX_PER_ROW, ingredients.size());
			int countInRow = end - start;

			int rowWidth = countInRow * SLOT_SIZE;
			int startX = centerX - rowWidth / 2;
			int y = startY + row * SLOT_SIZE;

			for (int q = 0; q < countInRow; q++)
			{
				int x = startX + q * SLOT_SIZE;
				ItemStack stack = RenderHelper.getStackAtCurrentTime(ingredients.get(start + q));

				guiGraphics.renderItem(stack, x + 2, y + 2);
				guiGraphics.renderItemDecorations(mc.font, stack, x + 2, y + 2);

				if (mouseX >= x && mouseX < x + SLOT_SIZE &&
						mouseY >= y && mouseY < y + SLOT_SIZE)
					GuiTooltips.show(guiGraphics, mc.font, stack, mouseX, mouseY);
			}
		}
		if (!ingredients.isEmpty())
			guiGraphics.blit(InfoArea.PROGRESS, getX() + MATERIALS_WIDTH + GAP, getY() + (getHeight() - ARROW_HEIGHT) / 2,
					0, 0, ARROW_WIDTH, ARROW_HEIGHT, 32, 32);
		renderResult(guiGraphics, mc, mouseX, mouseY);
	}

	private void renderResult(GuiGraphics graphics, Minecraft minecraft, int mouseX, int mouseY)
	{
		int left = getX() + getWidth() - RESULT_WIDTH;
		if (this.result.isEmpty())
		{
			int y = getY() + (getHeight() - minecraft.font.wordWrapHeight(this.resultName, RESULT_WIDTH)) / 2;
			graphics.drawWordWrap(minecraft.font, this.resultName, left, y, RESULT_WIDTH, 0xff371921);
			return;
		}

		int x = left + (RESULT_WIDTH - RESULT_ICON_SIZE) / 2;
		int y = getY() + (getHeight() - RESULT_ICON_SIZE) / 2;
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(x, y, 0);
			graphics.pose().scale(2, 2, 1);
			RenderHelper.renderRecipeSlot(graphics, 0, 0);
			graphics.renderItem(this.result, 1, 1);
		}
		finally
		{
			graphics.pose().popPose();
		}
		if (mouseX >= x && mouseX < x + RESULT_ICON_SIZE && mouseY >= y && mouseY < y + RESULT_ICON_SIZE)
			GuiTooltips.show(graphics, minecraft.font, this.result, mouseX, mouseY);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput)
	{

	}
}
