/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.presentation;

import com.arcanc.biomorphosis.content.book.api.content.BookContentContext;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiButton;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPanel;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiScrollPane;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public interface IBookComponentFactory
{
	GuiElement title(Component label, int width, IBookTheme theme);

	GuiElement button(Component label, boolean selected, int width, IBookTheme theme, Runnable action);

	GuiElement content(IBookContent content, BookContentContext context, int width, IBookTheme theme);

	GuiScrollPane scrollPane(IBookTheme theme);

	SearchField searchField(IBookTheme theme, Consumer<String> changed);

	default GuiElement navigation(Component label, Optional<Component> icon, BooleanSupplier selected, int width, IBookTheme theme, Runnable action)
	{
		GuiElement element = button(label, selected.getAsBoolean(), width, theme, action);
		if (element instanceof GuiButton button)
			button.selectedWhen(selected);
		return element;
	}

	default GuiElement panel(IBookTheme theme, Surface surface)
	{
		return new GuiPanel(0, 0, surface == Surface.BACKDROP ? theme.palette().backdrop() : theme.palette().panel());
	}

	enum Surface
	{
		BACKDROP, TITLE, CHAPTERS, ENTRIES, ARTICLE
	}

	default Optional<GuiElement> accessory(IBookTheme theme)
	{
		return Optional.empty();
	}

	interface ArticleAccessory
	{
		void showArticle(Optional<IBookEntry> entry, List<IBookContent> contents);

		default boolean replacesContent(IBookContent content)
		{
			return false;
		}
	}

	interface SearchField
	{
		GuiElement element();

		void resize(int width, int height);

		void query(String query);
	}
}
