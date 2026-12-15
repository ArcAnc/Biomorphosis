/**
 * @author ArcAnc
 * Created at: 06.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component.recipes;

import com.arcanc.biomorphosis.api.book.recipe.RecipeRenderer;
import com.arcanc.biomorphosis.content.book_data.page.component.EntityPageComponent;
import com.arcanc.biomorphosis.content.event.CustomEvents;
import com.arcanc.biomorphosis.content.gui.component.icon.FluidIcon;
import com.arcanc.biomorphosis.content.gui.component.info.ProgressInfoArea;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.*;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.biomorphosis.util.inventory.item.StackWithChance;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class RecipeRenderHandler
{
	private static final ResourceLocation RECIPE_TEXTURE = Database.GUI.getTexturePath("gui/book/book");

    /*FIXME: переписать на кастомные компоненты. Потому что заебало вручную отрисовывать все текстуры предметов*/

    public static void registerRenderers()
    {
        NeoForge.EVENT_BUS.addListener(RecipeRenderHandler :: addRecipeRenderers);
    }

	private static void addRecipeRenderers(final CustomEvents.AddRecipeRenderer event)
	{
		event.addRenderer(RecipeType.CRAFTING, new CraftingRecipeRenderer());
		CookingRecipeRenderer cookingRecipeRenderer = new CookingRecipeRenderer();
		event.addRenderer(RecipeType.BLASTING, cookingRecipeRenderer);
		event.addRenderer(RecipeType.CAMPFIRE_COOKING, cookingRecipeRenderer);
		event.addRenderer(RecipeType.SMELTING, cookingRecipeRenderer);
		event.addRenderer(RecipeType.SMOKING, cookingRecipeRenderer);
		event.addRenderer(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), new ChamberRecipeRenderer());
		event.addRenderer(Registration.RecipeReg.CRUSHER_RECIPE.getRecipeType().get(),
				new MachineRecipeRenderer<>(CrusherRecipe.class, CrusherRecipe :: input, recipe -> new MachineOutput(recipe.result(), FluidStack.EMPTY, recipe.secondaryResults()), true));
		event.addRenderer(Registration.RecipeReg.FORGE_RECIPE.getRecipeType().get(),
				new MachineRecipeRenderer<>(ForgeRecipe.class, ForgeRecipe :: input, recipe -> new MachineOutput(recipe.result()), true));
		event.addRenderer(Registration.RecipeReg.STOMACH_RECIPE.getRecipeType().get(),
				new MachineRecipeRenderer<>(StomachRecipe.class, StomachRecipe :: input, recipe -> new MachineOutput(recipe.result()), true));
		event.addRenderer(Registration.RecipeReg.SQUEEZER_RECIPE.getRecipeType().get(),
				new MachineRecipeRenderer<>(SqueezerRecipe.class, SqueezerRecipe :: input, recipe -> new MachineOutput(recipe.result()), false));
		event.addRenderer(Registration.RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get(), new LarvaMorphRecipeRenderer());
	}

    private static class CraftingRecipeRenderer implements RecipeRenderer
    {
		private static final int SLOT_STEP = 18;

        private CraftingRecipeRenderer()
        {
        }

        @Override
        public void renderRecipe(Recipe<?> recipe, int xPos, int yPos, GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks)
        {
            if (recipe.getType().equals(RecipeType.CRAFTING))
            {
                CraftingRecipe craftingRecipe = (CraftingRecipe)recipe;
				if (craftingRecipe instanceof ShapedRecipe shapedRecipe)
					renderShapedRecipe(shapedRecipe, xPos + 1, yPos + 1, guiGraphics, mouseX, mouseY, partialTicks);
				else if (craftingRecipe instanceof ShapelessRecipe shapelessRecipe)
					renderShapelessRecipe(shapelessRecipe, xPos + 1, yPos + 1, guiGraphics, mouseX, mouseY, partialTicks);
            }
        }

        private void renderShapelessRecipe(ShapelessRecipe recipe, int xPos, int yPos, GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks)
        {
            final List<Vec2> positions = new ArrayList<>();
            Vec2 imagePos = Vec2.ZERO;
			final int partW = SLOT_STEP;
            final int partH = getHeight() / 3;
            for (int yy = 0; yy < 3; yy++)
            {
                for (int xx = 0; xx < 3; xx++)
                {
                    positions.add(xx+ (yy * 3), new Vec2(xPos + (xx *partW), yPos + (yy * partH)));
                }
            }

            imagePos = new Vec2(xPos + 4 * partW - 10, yPos + partH);
            positions.add(new Vec2(xPos + 5 * partW, yPos + partH));

            ItemStack highlighted = ItemStack.EMPTY;
            ItemStack stack = ItemStack.EMPTY;

            List<Ingredient> ingr = recipe.getIngredients();
            Minecraft mc = RenderHelper.mc();
            ItemStack result = recipe.assemble(CraftingInput.EMPTY, mc.level.registryAccess());
            for (int q = 0 ; q < ingr.size(); q++)
            {
                Ingredient in = ingr.get(q);
                stack = RenderHelper.getStackAtCurrentTime(in);

                guiGraphics.pose().pushPose();

                guiGraphics.blit(RECIPE_TEXTURE, (int)positions.get(q).x - 1, (int)positions.get(q).y - 1, 217, 0, 18, 18, 256, 256);
                guiGraphics.renderItem(stack, (int)positions.get(q).x, (int)positions.get(q).y);
                guiGraphics.pose().popPose();
                if (mouseX >= (int)positions.get(q).x && mouseY >= (int)positions.get(q).y && mouseX <= (int)positions.get(q).x + 16 && mouseY <= positions.get(q).y + 16)
                    highlighted = stack;
            }

            guiGraphics.renderItem(result, (int)positions.get(9).x, (int)positions.get(9).y);

            guiGraphics.blit(RECIPE_TEXTURE, (int)imagePos.x, (int)imagePos.y - 18, 234, 69, 22, 15, 256, 256);

            guiGraphics.pose().pushPose();
            guiGraphics.blit(RECIPE_TEXTURE, (int)imagePos.x, (int)imagePos.y, 234, 53, 22, 15, 256, 256);

            guiGraphics.pose().popPose();

			if (!highlighted.isEmpty())
				GuiTooltips.show(guiGraphics, mc.font, highlighted, mouseX, mouseY);
            else if (mouseX >= imagePos.x && mouseY >= imagePos.y - 18 && mouseX <= imagePos.x + 22 && mouseY <= imagePos.y - 18 + 15)
                GuiTooltips.show(guiGraphics, mc.font, List.of(Component.translatable(Database.GUI.GuideBook.Pages.Components.SHAPELESS)), Optional.empty(), mouseX, mouseY);

        }

        private void renderShapedRecipe(ShapedRecipe recipe, int xPos, int yPos, GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks)
        {
            final List<Vec2> positions = new ArrayList<>();
            Vec2 imagePos = Vec2.ZERO;
			final int partW = SLOT_STEP;
            final int partH = getHeight() / 3;
            for (int yy = 0; yy < 3; yy++)
                for (int xx = 0; xx < 3; xx++)
                    positions.add(xx+ (yy * 3), new Vec2(xPos + (xx *partW), yPos + (yy * partH)));
            
            imagePos = new Vec2(xPos + 4 * partW - 10, yPos + partH);
            positions.add(new Vec2(xPos + 5 * partW, yPos + partH));

            ItemStack highlighted = ItemStack.EMPTY;
            ItemStack stack = ItemStack.EMPTY;

            List<IngredientWithSize> ingr = new ArrayList<>(10);
            for (int slot = 0; slot < 10; slot++)
                ingr.add(null);

            List<Ingredient> patternIngredients = recipe.pattern.ingredients();
            int recipeWidth = recipe.pattern.width();
            int recipeHeight = recipe.pattern.height();
            for (int yy = 0; yy < recipeHeight; yy++)
            {
                for (int xx = 0; xx < recipeWidth; xx++)
                {
                    Ingredient ingredient = patternIngredients.get(xx + yy * recipeWidth);
                    if (!ingredient.isEmpty())
                        ingr.set(xx + yy * 3, new IngredientWithSize(ingredient, 1));
                }
            }
            Minecraft mc = RenderHelper.mc();
            ItemStack result = recipe.assemble(CraftingInput.EMPTY, mc.level.registryAccess());
            ingr.set(9, new IngredientWithSize(Ingredient.of(result.getItem()), result.getCount()));
            for (int q = 0 ; q < ingr.size(); q++)
            {
                IngredientWithSize in = ingr.get(q);
                stack = in != null ? RenderHelper.getStackAtCurrentTime(in) : ItemStack.EMPTY;

                guiGraphics.pose().pushPose();

                guiGraphics.blit(RECIPE_TEXTURE, (int)positions.get(q).x - 1, (int)positions.get(q).y - 1, 217, 0, 18, 18, 256, 256);
                guiGraphics.renderItem(stack, (int)positions.get(q).x, (int)positions.get(q).y);
                guiGraphics.pose().popPose();
                if (mouseX >= (int)positions.get(q).x && mouseY >= (int)positions.get(q).y && mouseX <= (int)positions.get(q).x + 16 && mouseY <= positions.get(q).y + 16)
                    highlighted = stack;
            }


            guiGraphics.pose().pushPose();
            guiGraphics.blit(RECIPE_TEXTURE, (int)imagePos.x, (int)imagePos.y, 234, 53, 22, 15, 256, 256);

            guiGraphics.pose().popPose();

			if (!highlighted.isEmpty())
				GuiTooltips.show(guiGraphics, mc.font, highlighted, mouseX, mouseY);
            else if (mouseX >= imagePos.x && mouseY >= imagePos.y && mouseX <= imagePos.x + 22 && mouseY <= imagePos.y + 15)
                GuiTooltips.show(guiGraphics, mc.font, List.of(Component.translatable(Database.GUI.GuideBook.Pages.Components.SHAPED)), Optional.empty(), mouseX, mouseY);
        }

        @Override
        public int getHeight()
        {
            return 55;
        }

        @Override
        public int getWidth()
        {
			return 6 * SLOT_STEP;
        }
    }

    private static class CookingRecipeRenderer implements RecipeRenderer
    {

        @Override
        public void renderRecipe(Recipe<?> recipe, int xPos, int yPos, GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks)
        {
            if (!(recipe instanceof AbstractCookingRecipe cookingRecipe))
                return;

            final List<Vec2> positions = new ArrayList<>();

            Vec2 arrowPos = Vec2.ZERO;
            Vec2 expPos = Vec2.ZERO;

            positions.add(new Vec2(xPos, yPos));
            positions.add(new Vec2(xPos + 22 + 4 + 18, yPos));
            arrowPos = new Vec2(xPos + 18 + 2, yPos );
            expPos = new Vec2(xPos + 18 + 4 + 22 + 4, yPos + 2);

            ItemStack highlighted = ItemStack.EMPTY;
            ItemStack stack = ItemStack.EMPTY;

            NonNullList<IngredientWithSize> ingr = NonNullList.create();
            ingr.add(new IngredientWithSize(cookingRecipe.getIngredients().getFirst(), 1));
            Minecraft mc = RenderHelper.mc();
            ItemStack result = cookingRecipe.assemble(new SingleRecipeInput(ItemStack.EMPTY), mc.level.registryAccess());
            ingr.add(new IngredientWithSize(Ingredient.of(result.getItem()), result.getCount()));
            int time = cookingRecipe.getCookingTime();
            float exp = cookingRecipe.getExperience();


            for (int q = 0; q < ingr.size(); q++)
            {
                guiGraphics.pose().pushPose();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0f);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.enableDepthTest();
                stack = RenderHelper.getStackAtCurrentTime(ingr.get(q));

                guiGraphics.blit(RECIPE_TEXTURE, (int)positions.get(q).x, (int)positions.get(q).y, 217, 0, 18, 18, 256, 256);
                guiGraphics.renderItem(stack, (int)positions.get(q).x, (int)positions.get(q).y);
                if (mouseX >= (int)positions.get(q).x && mouseY >= (int)positions.get(q).y && mouseX <= (int)positions.get(q).x + 16 && mouseY <= positions.get(q).y + 16)
                    highlighted = stack;
                guiGraphics.pose().popPose();
            }
            guiGraphics.pose().pushPose();
            //exp
            guiGraphics.blit(RECIPE_TEXTURE, (int)expPos.x + 18, (int)expPos.y + 2, 234, 86, 11, 11, 256, 256);
            guiGraphics.pose().popPose();

            guiGraphics.pose().pushPose();
            //palochka
            guiGraphics.blit(RECIPE_TEXTURE, (int)arrowPos.x, (int)arrowPos.y, 234, 53, RenderHelper.animateArrow(time), 15, 256, 256);
            guiGraphics.pose().popPose();

			if (!highlighted.isEmpty())
				GuiTooltips.show(guiGraphics, mc.font, highlighted, mouseX, mouseY);
            else if (mouseX >= arrowPos.x && mouseY >= arrowPos.y && mouseX <= arrowPos.x + 14 && mouseY <= arrowPos.y + 14)
                GuiTooltips.show(guiGraphics, mc.font, List.of(Component.translatable(Database.GUI.GuideBook.Pages.Components.TICKS, time)), Optional.empty(), mouseX, mouseY);
            else if (mouseX >= expPos.x + 18 && mouseY >= expPos.y + 2 && mouseX <= expPos.x + 18 + 11 && mouseY <= expPos.y + 2 +11)
                GuiTooltips.show(guiGraphics, mc.font, List.of(Component.translatable(Database.GUI.GuideBook.Pages.Components.EXP, exp)), Optional.empty(), mouseX, mouseY);
        }

        @Override
        public int getHeight()
        {
            return 18;
        }

        @Override
        public int getWidth()
        {
			return 77;
        }
    }

	private static final int SLOT_STEP = 19;
	private static final int ARROW_WIDTH = 22;
	private static final int ARROW_HEIGHT = 15;

	private static final class ProgressArrow
	{
		private int progress, duration;
		private final ProgressInfoArea area = new ProgressInfoArea(new Rect2i(0, 0, ARROW_WIDTH, ARROW_HEIGHT),
				new ProgressInfoArea.ProgressInfo(() -> this.progress, () -> this.duration));

		private void render(GuiGraphics graphics, int x, int y, int ticks, float partialTicks)
		{
			this.duration = Math.max(1, ticks);
			this.progress = ticks == 0 ? 0 : (int) (Util.getMillis() / 50 % this.duration);
			graphics.pose().pushPose();
			try
			{
				graphics.pose().translate(x, y, 0);
				this.area.render(graphics, -1, -1, partialTicks);
				graphics.pose().translate(-4, ARROW_HEIGHT + 3, 0);
				float scale = Math.min(1, 38f / (10 + RenderHelper.mc().font.width(Integer.toString(ticks))));
				graphics.pose().scale(scale, 1, 1);
				RenderHelper.renderRecipeTime(graphics, 0, 0, ticks);
			}
			finally
			{
				graphics.pose().popPose();
			}
		}
	}

	private static void showItemIfPresent(GuiGraphics graphics, Font font, ItemStack stack, int mouseX, int mouseY)
	{
		if (!stack.isEmpty())
			GuiTooltips.show(graphics, font, stack, mouseX, mouseY);
	}

	private static boolean overItem(double mouseX, double mouseY, int x, int y)
	{
		return mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17;
	}

	private static ItemStack renderStack(GuiGraphics graphics, Font font, ItemStack stack, int x, int y, double mouseX, double mouseY)
	{
		RenderHelper.renderRecipeSlot(graphics, x - 1, y - 1);
		graphics.renderItem(stack, x, y);
		graphics.renderItemDecorations(font, stack, x, y);
		return overItem(mouseX, mouseY, x, y) ? stack : ItemStack.EMPTY;
	}

	private static ItemStack renderIngredients(GuiGraphics graphics, Font font, List<IngredientWithSize> inputs,
											   Rect2i bounds, int columns, int mouseX, int mouseY)
	{
		if (inputs.isEmpty())
			return ItemStack.EMPTY;
		int rows = Math.ceilDiv(inputs.size(), columns);
		float scale = Math.min(1, (float) bounds.getHeight() / (rows * SLOT_STEP));
		float originX = bounds.getX() + bounds.getWidth() / 2f;
		float originY = bounds.getY() + (bounds.getHeight() - rows * SLOT_STEP * scale) / 2f;
		double localX = (mouseX - originX) / scale, localY = (mouseY - originY) / scale;
		ItemStack highlighted = ItemStack.EMPTY;
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(originX, originY, 0);
			graphics.pose().scale(scale, scale, 1);
			for (int index = 0; index < inputs.size(); index++)
			{
				int row = index / columns;
				int count = Math.min(columns, inputs.size() - row * columns);
				int x = (index % columns) * SLOT_STEP - count * SLOT_STEP / 2 + 1;
				int y = row * SLOT_STEP + 1;
				ItemStack stack = RenderHelper.getStackAtCurrentTime(inputs.get(index));
				ItemStack hovered = renderStack(graphics, font, stack, x, y, localX, localY);
				if (!hovered.isEmpty())
					highlighted = hovered;
			}
		}
		finally
		{
			graphics.pose().popPose();
		}
		return highlighted;
	}

	private static final class ChamberRecipeRenderer implements RecipeRenderer
	{
		private final ProgressArrow arrow = new ProgressArrow();

		@Override
		public void renderRecipe(Recipe<?> recipe, int x, int y, GuiGraphics graphics, int mouseX, int mouseY, float partialTicks)
		{
			if (!(recipe instanceof ChamberRecipe chamber))
				return;
			Font font = RenderHelper.mc().font;
			ItemStack input = renderIngredients(graphics, font, chamber.input(), new Rect2i(x, y, 114, getHeight()),
					6, mouseX, mouseY);
			this.arrow.render(graphics, x + 122, y + 18, chamber.getResources().time(), partialTicks);
			ItemStack output = renderStack(graphics, font, chamber.result(), x + 164, y + 17, mouseX, mouseY);
			showItemIfPresent(graphics, font, output.isEmpty() ? input : output, mouseX, mouseY);
		}

		@Override
		public int getHeight()
		{
			return 50;
		}

		@Override
		public int getWidth()
		{
			return 182;
		}
	}

	private record MachineOutput(ItemStack item, FluidStack fluid, List<StackWithChance> secondary)
	{
		private MachineOutput(ItemStack item)
		{
			this(item, FluidStack.EMPTY, List.of());
		}

		private MachineOutput(FluidStack fluid)
		{
			this(ItemStack.EMPTY, fluid, List.of());
		}
	}

	private static final class MachineRecipeRenderer<T extends BioBaseRecipe<?>> implements RecipeRenderer
	{
		private final Class<T> type;
		private final Function<T, IngredientWithSize> input;
		private final Function<T, MachineOutput> output;
		private final boolean biomass;
		private final ProgressArrow arrow = new ProgressArrow();

		private MachineRecipeRenderer(Class<T> type, Function<T, IngredientWithSize> input,
									  Function<T, MachineOutput> output, boolean biomass)
		{
			this.type = type;
			this.input = input;
			this.output = output;
			this.biomass = biomass;
		}

		@Override
		public void renderRecipe(Recipe<?> recipe, int x, int y, GuiGraphics graphics, int mouseX, int mouseY, float partialTicks)
		{
			if (!this.type.isInstance(recipe))
				return;
			T machine = this.type.cast(recipe);
			Font font = RenderHelper.mc().font;
			MachineOutput result = this.output.apply(machine);
			renderResources(graphics, font, x, y, machine.getResources(), this.biomass);
			int inputX = x + 43, outputX = x + 109, itemY = y + 44;
			ItemStack highlighted = renderStack(graphics, font, RenderHelper.getStackAtCurrentTime(this.input.apply(machine)),
					inputX, itemY, mouseX, mouseY);
			this.arrow.render(graphics, x + 75, itemY, machine.getResources().time(), partialTicks);
			if (result.fluid().isEmpty())
			{
				ItemStack output = renderStack(graphics, font, result.item(), outputX, itemY, mouseX, mouseY);
				if (!output.isEmpty())
					highlighted = output;
			}
			else
			{
				RenderHelper.renderRecipeSlot(graphics, outputX - 1, itemY - 1);
				new FluidIcon(result.fluid()).render(graphics, outputX, itemY, 16, 16);
				if (overItem(mouseX, mouseY, outputX, itemY))
					GuiTooltips.show(graphics, font, result.fluid().getHoverName(), mouseX, mouseY);
			}
			ItemStack secondary = renderSecondary(graphics, font, result.secondary(), x + 132, itemY, mouseX, mouseY);
			showItemIfPresent(graphics, font, secondary.isEmpty() ? highlighted : secondary, mouseX, mouseY);
		}

		@Override
		public int getHeight()
		{
			return 77;
		}

		@Override
		public int getWidth()
		{
			return 190;
		}
	}

	private static void renderResources(GuiGraphics graphics, Font font, int x, int y, BioBaseRecipe.ResourcesInfo resources, boolean biomass)
	{
		boolean details = Screen.hasShiftDown();
		if (!details)
			graphics.drawString(font, Component.translatable(Database.GUI.HOLD_SHIFT), x, y, 0xff371921, false);
		if (biomass)
			renderResource(graphics, font, x, y, Registration.FluidReg.BIOMASS.still().get(), resources.biomass().required(),
					resources.biomass().perSecond(), resources.time(), details, Optional.empty());
		resources.adrenaline().ifPresent(info -> renderResource(graphics, font, x + 64, y, Registration.FluidReg.ADRENALINE.still().get(),
				info.required(), info.perSecond(), resources.time(), details,
				Optional.of(Component.translatable(Database.Integration.JeiInfo.WITH_ADRENALINE, info.modifier()))));
		resources.acid().ifPresent(info -> renderResource(graphics, font, x + 128, y, Registration.FluidReg.ACID.still().get(),
				info.required(), info.perSecond(), resources.time(), details,
				Optional.of(Component.translatable(Database.Integration.JeiInfo.WITH_ACID, info.modifier()))));
	}

	private static void renderResource(GuiGraphics graphics, Font font, int x, int y, Fluid fluid, boolean required,
									   float amount, int time, boolean details, Optional<Component> modifier)
	{
		new FluidIcon(new FluidStack(fluid, (int) (amount * time))).render(graphics, x + 20, y + 12, 20, 10);
		if (details)
		{
			drawFitted(graphics, font, Component.translatable(required ? Database.Integration.JeiInfo.REQUIRED :
					Database.Integration.JeiInfo.OPTIONAL), x, y, 60);
			modifier.ifPresent(label -> drawFitted(graphics, font, label, x, y + 24, 60));
			drawFitted(graphics, font, Component.translatable(Database.Integration.JeiInfo.PER_TICK, amount), x, y + 33, 60);
		}
	}

	private static ItemStack renderSecondary(GuiGraphics graphics, Font font, List<StackWithChance> results,
											 int x, int y, int mouseX, int mouseY)
	{
		if (results.isEmpty())
			return ItemStack.EMPTY;
		int columns = 3, rowHeight = 27;
		float scale = Math.min(1, 31f / (Math.ceilDiv(results.size(), columns) * rowHeight));
		ItemStack highlighted = ItemStack.EMPTY;
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(x, y, 0);
			graphics.pose().scale(scale, scale, 1);
			for (int index = 0; index < results.size(); index++)
			{
				int slotX = index % columns * SLOT_STEP + 1;
				int slotY = index / columns * rowHeight;
				StackWithChance result = results.get(index);
				ItemStack hovered = renderStack(graphics, font, result.stack(), slotX, slotY, (mouseX - x) / scale, (mouseY - y) / scale);
				drawFitted(graphics, font, Component.literal(RenderHelper.formatChance(result.chance())), slotX - 1, slotY + 17, SLOT_STEP);
				if (!hovered.isEmpty())
					highlighted = hovered;
			}
		}
		finally
		{
			graphics.pose().popPose();
		}
		return highlighted;
	}

	private static void drawFitted(GuiGraphics graphics, Font font, Component text, int x, int y, int width)
	{
		float scale = Math.min(1, (float) width / Math.max(1, font.width(text)));
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(x, y, 0);
			graphics.pose().scale(scale, scale, 1);
			graphics.drawString(font, text, 0, 0, 0xff371921, false);
		}
		finally
		{
			graphics.pose().popPose();
		}
	}

	private static final class LarvaMorphRecipeRenderer implements RecipeRenderer
	{
		private static final int PREVIEW_WIDTH = 64;
		private static final int PREVIEW_HEIGHT = 38;
		private @Nullable EntityType<?> previewType;
		private @Nullable EntityPageComponent entityPreview;
		private final ProgressArrow arrow = new ProgressArrow();

		@Override
		public RecipeRenderer createForComponent()
		{
			return new LarvaMorphRecipeRenderer();
		}

		@Override
		public void renderRecipe(Recipe<?> recipe, int x, int y, GuiGraphics graphics, int mouseX, int mouseY, float partialTicks)
		{
			if (!(recipe instanceof LarvaMorphRecipe morph))
				return;
			Minecraft minecraft = RenderHelper.mc();
			Font font = minecraft.font;
			ItemStack highlighted = renderIngredients(graphics, font, morph.ingredients(), new Rect2i(x, y, 95, getHeight()),
					5, mouseX, mouseY);
			this.arrow.render(graphics, x + 102, y + 20, morph.duration(), partialTicks);
			Rect2i preview = new Rect2i(x + 140, y + 7, PREVIEW_WIDTH, PREVIEW_HEIGHT);
			if (this.previewType != morph.result() && minecraft.level != null)
			{
				this.entityPreview = new EntityPageComponent(morph.result(), minecraft.level);
				this.previewType = morph.result();
			}
			if (this.entityPreview != null)
				this.entityPreview.renderPreview(graphics, preview, mouseX, mouseY);

			Component name = morph.result().getDescription();
			int nameWidth = Math.min(PREVIEW_WIDTH, font.width(name));
			drawFitted(graphics, font, name, preview.getX() + (PREVIEW_WIDTH - nameWidth) / 2, preview.getY() + PREVIEW_HEIGHT + 2, PREVIEW_WIDTH);
			showItemIfPresent(graphics, font, highlighted, mouseX, mouseY);
		}

		@Override
		public int getWidth()
		{
			return 204;
		}

		@Override
		public int getHeight()
		{
			return 57;
		}
	}
}
