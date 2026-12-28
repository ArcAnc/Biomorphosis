/**
 * @author ArcAnc
 * Created at: 10.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookComponentFactory.ArticleAccessory;
import com.arcanc.biomorphosis.content.book.implementation.content.BuiltInBookContent;
import com.arcanc.biomorphosis.content.book_data.page.component.EntityPageComponent;
import com.arcanc.biomorphosis.content.book_data.page.component.MultiblockPageComponent;
import com.arcanc.biomorphosis.content.book_data.page.component.recipes.AbstractRecipeComponent.RecipeCache;
import com.arcanc.biomorphosis.content.entity.renderer.LarvaRenderer;
import com.arcanc.biomorphosis.content.gui.component.icon.Icon;
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiItemPreview;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPulseModel;
import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

final class WikiShowcase extends GuiContainer implements ArticleAccessory
{
	private static final float TURN_SPEED = (float) (Math.TAU / 16);
	private static final Component CHOOSE_ARTICLE = Component.translatableWithFallback("biomorphosis.book.choose_article", "Choose an article");
	private final Font font;
	private final GuiContainer stage;
	private final GuiElement larva;
	private @Nullable GuiElement preview;
	private @Nullable BuiltInBookContent.Entity displayedEntity;
	private Optional<IBookEntry> displayed = Optional.empty();
	private List<IBookContent> displayedContents = List.of();
	private String displayedIcon = "";

	WikiShowcase(Font font)
	{
		super(0, 0);
		this.font = font;
		clip(true);
		this.stage = add(new GuiContainer(0, 0)
		{
			@Override
			protected boolean visits(GuiElement child)
			{
				return child.visible();
			}
		});
		this.stage.position(6, 0);
		GuiPulseModel larvaPreview = LarvaRenderer.createPreview();
		larvaPreview.turntable(TURN_SPEED);
		this.larva = this.stage.add(larvaPreview);
	}

	@Override
	public void showArticle(Optional<IBookEntry> entry, List<IBookContent> contents)
	{
		String icon = entry.map(article -> article.icon().orElseGet(article :: title).getString()).orElse("");
		if (this.displayed.equals(entry) && this.displayedContents.equals(contents) && this.displayedIcon.equals(icon))
			return;

		this.displayed = entry;
		this.displayedContents = contents;
		this.displayedIcon = icon;
		this.displayedEntity = null;
		if (this.preview != null)
			this.stage.remove(this.preview);
		GuiElement next = findPreview(icon, contents);
		this.preview = next == null ? null : this.stage.add(next);
		this.larva.visible(next == null);
		this.stage.y.cancelAnimation();
		this.stage.y.set(8);
		document().animations().play(Tween.to(this.stage.y, 0, 220, Easing.OUT_CUBIC));
	}

	@Override
	public boolean replacesContent(IBookContent content)
	{
		return content.equals(this.displayedEntity);
	}

	private @Nullable GuiElement findPreview(String articleIcon, List<IBookContent> contents)
	{
		for (IBookContent content : contents)
			switch (content)
			{
				case BuiltInBookContent.Multiblock multiblock ->
				{
					try
					{
						ItemStack result = MultiblockPageComponent.previewResult(multiblock.id());
						if (!result.isEmpty())
							return stackPreview(result);
					}
					catch (RuntimeException exception)
					{
						Database.LOGGER.warn("Cannot show multiblock {} in the Wiki showcase: {}", multiblock.id(), exception.getMessage());
					}
				}
				case BuiltInBookContent.Entity entity ->
				{
					Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entity.id());
					if (type.isPresent())
					{
						GuiElement model = entityPreview(type.get());
						if (model != null)
						{
							this.displayedEntity = entity;
							return model;
						}
					}
				}
				case BuiltInBookContent.Recipe recipe ->
				{
					if (!recipe.recipeType().equals(Database.rl("larva_morph")))
						continue;
					ClientPacketListener connection = RenderHelper.mc().getConnection();
					if (connection == null)
						continue;
					Optional<Recipe<?>> result = connection.getRecipeManager().byKey(recipe.id()).<Recipe<?>>map(RecipeHolder :: value).
							or(() -> RecipeCache.getRecipe(recipe.id()));
					if (result.orElse(null) instanceof LarvaMorphRecipe morph)
					{
						GuiElement model = entityPreview(morph.result());
						if (model != null)
							return model;
					}
				}
				default ->
				{
				}
			}
		try
		{
			for (Object part : Icon.IconParser.parse(articleIcon))
				if (part instanceof Icon icon)
				{
					ItemStack stack = icon.tooltipStack();
					if (!stack.isEmpty())
						return stackPreview(stack);
				}
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.warn("Cannot show the article icon in the Wiki showcase: {}", exception.getMessage());
		}
		for (IBookContent content : contents)
		{
			ItemStack stack = switch (content)
			{
				case BuiltInBookContent.Block block -> BuiltInRegistries.BLOCK.getOptional(block.id()).map(ItemStack :: new).orElse(ItemStack.EMPTY);
				case BuiltInBookContent.Item item -> BuiltInRegistries.ITEM.getOptional(item.id()).map(ItemStack :: new).orElse(ItemStack.EMPTY);
				default -> ItemStack.EMPTY;
			};
			if (!stack.isEmpty())
				return stackPreview(stack);
		}
		return null;
	}

	private static @Nullable GuiElement entityPreview(EntityType<?> type)
	{
		ClientLevel level = RenderHelper.mc().level;
		if (level == null)
			return null;
		EntityPageComponent model;
		try
		{
			model = new EntityPageComponent(type, level);
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.warn("Cannot show entity {} in the Wiki showcase: {}", BuiltInRegistries.ENTITY_TYPE.getKey(type), exception.getMessage());
			return null;
		}
		if (model.getWidth() <= 0)
			return null;
		return new GuiElement(0, 0)
		{
			private float angle;

			@Override
			public void update(double delta)
			{
				super.update(delta);
				this.angle = (float) ((this.angle + TURN_SPEED * delta) % Math.TAU);
				invalidate();
			}

			@Override
			protected void draw(GuiGraphics graphics, float opacity)
			{
				int size = (int) (Math.min(this.width.get(), this.height.get()) * 0.72);
				Rect2i bounds = new Rect2i((int) (this.width.get() - size) / 2, (int) (this.height.get() - size) / 2, size, size);
				if (size > 0)
					model.renderPreview(graphics, bounds, -1, -1, this.angle);
			}
		};
	}

	private static GuiElement stackPreview(ItemStack result)
	{
		return new GuiItemPreview(result, TURN_SPEED);
	}

	@Override
	public void update(double delta)
	{
		double width = Math.max(0, this.width.get() - 12), height = Math.max(0, this.height.get() - 12);
		this.stage.width.set(width);
		this.stage.height.set(height);
		this.larva.width.set(width);
		this.larva.height.set(height);
		if (this.preview != null)
		{
			this.preview.width.set(width);
			this.preview.height.set(height);
		}
		super.update(delta);
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		if (this.displayed.isPresent())
			return;
		int alpha = Math.round(opacity * 255);
		if (alpha >= 4)
			graphics.drawCenteredString(this.font, CHOOSE_ARTICLE, (int) this.width.get() / 2,
					(int) this.height.get() - this.font.lineHeight - 8, alpha << 24 | 0xffd9e3);
	}
}
