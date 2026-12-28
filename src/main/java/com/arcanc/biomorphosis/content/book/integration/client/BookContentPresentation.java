/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.integration.client;

import com.arcanc.biomorphosis.content.book.api.content.*;
import com.arcanc.biomorphosis.content.book.implementation.content.BuiltInBookContent;
import com.arcanc.biomorphosis.content.book.parsing.BookMarkupParser;
import com.arcanc.biomorphosis.content.book.registry.BookContentRegistry;
import com.arcanc.biomorphosis.content.book.registry.BookContentRenderers;
import com.arcanc.biomorphosis.content.book_data.page.component.*;
import com.arcanc.biomorphosis.content.book_data.page.component.recipes.AbstractRecipeComponent;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiParagraph;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiWidgetElement;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

public final class BookContentPresentation
{
	private final BookContentRegistry types = new BookContentRegistry();
	private final IBookContentParser parser = new BookMarkupParser(this.types);
	private final BookContentRenderers<GuiElement> elements = new BookContentRenderers<>(
			text -> new GuiParagraph(RenderHelper.mc().font, text, 107, 0xff000000));

	public BookContentPresentation()
	{
		registerElement(BuiltInBookContent.TEXT,
				(data, context) -> new GuiParagraph(RenderHelper.mc().font, data.text(), 107, 0xff000000));
		register(BuiltInBookContent.ITEM, (data, context) ->
		{
			if (!BuiltInRegistries.ITEM.containsKey(data.id()))
				throw new IllegalArgumentException("Unknown item " + data.id());
			return new ItemPageComponent(data.id());
		});
		register(BuiltInBookContent.BLOCK, (data, context) ->
		{
			if (!BuiltInRegistries.BLOCK.containsKey(data.id()))
				throw new IllegalArgumentException("Unknown block " + data.id());
			return new BlockPageComponent(data.id());
		});
		register(BuiltInBookContent.ENTITY, (data, context) ->
		{
			EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(data.id()).orElseThrow();
			ClientLevel level = RenderHelper.mc().level;
			if (level == null)
				throw new IllegalStateException("Entity preview requires a client level");
			EntityPageComponent widget = new EntityPageComponent(type, level);
			if (widget.getWidth() <= 0)
				throw new IllegalArgumentException("Unsupported entity preview " + data.id());
			return widget;
		});
		register(BuiltInBookContent.TAG, (data, context) -> new TagPageComponent(data.registry(), data.id()));
		register(BuiltInBookContent.RECIPE, (data, context) -> AbstractRecipeComponent.createRecipeComponent(data.recipeType(), data.id()));
		register(BuiltInBookContent.MULTIBLOCK, (data, context) -> new MultiblockPageComponent(data.id()));
		register(BuiltInBookContent.LINK, (data, context) -> new LinkPageComponent(data, context.navigation()));
	}

	public <T extends IBookContent> void register(BookContentType<T> type, IBookContentRenderer<T, AbstractPageComponent> renderer)
	{
		registerElement(type, (data, context) -> embed(renderer.create(data, context)));
	}

	public <T extends IBookContent> void registerElement(BookContentType<T> type, IBookContentRenderer<T, GuiElement> renderer)
	{
		this.types.register(type);
		this.elements.register(type, renderer);
	}

	public IBookContentParser parser()
	{
		return this.parser;
	}

	public GuiElement createElement(IBookContent content, BookContentContext context)
	{
		return this.elements.create(content, context);
	}

	private static GuiElement embed(AbstractPageComponent widget)
	{
		return new GuiWidgetElement(widget, widget.acceptsInput(), widget :: updatesContinuously);
	}
}
