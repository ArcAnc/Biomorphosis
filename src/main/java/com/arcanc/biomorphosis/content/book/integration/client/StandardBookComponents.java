/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.integration.client;

import com.arcanc.biomorphosis.content.book.api.content.BookContentContext;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookComponentFactory;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;
import com.arcanc.biomorphosis.content.gui.framework.component.*;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class StandardBookComponents implements IBookComponentFactory
{
	private final Font font;
	private final BookContentPresentation content;

	public StandardBookComponents(Font font, BookContentPresentation content)
	{
		this.font = font;
		this.content = content;
	}

	@Override
	public GuiElement title(Component label, int width, IBookTheme theme)
	{
		return new GuiParagraph(this.font, label, width, theme.palette().text());
	}

	@Override
	public GuiElement button(Component label, boolean selected, int width, IBookTheme theme, Runnable action)
	{
		IBookTheme.Palette colors = theme.palette();
		GuiButton button = new GuiButton(this.font, label, width, theme.rowHeight(), colors.button(), colors.selected(), colors.text(), action);
		button.selected(selected);
		return button;
	}

	@Override
	public GuiElement content(IBookContent content, BookContentContext context, int width, IBookTheme theme)
	{
		GuiElement element = this.content.createElement(content, context);
		if (element instanceof GuiParagraph paragraph)
		{
			paragraph.wrapWidth(width);
			paragraph.color(theme.palette().text());
		}
		else if (!(element instanceof GuiText))
			element.horizontalAlignment(GuiElement.HorizontalAlignment.CENTER);
		return element;
	}

	@Override
	public GuiScrollPane scrollPane(IBookTheme theme)
	{
		return new GuiScrollPane(0, 0, theme.palette().scrollTrack(), theme.palette().scrollThumb());
	}

	@Override
	public SearchField searchField(IBookTheme theme, Consumer<String> changed)
	{
		GuiTextField field = new GuiTextField(this.font, 1, theme.rowHeight(), Component.literal("Search"), changed);
		return new SearchField()
		{
			@Override
			public GuiElement element()
			{
				return field;
			}

			@Override
			public void resize(int width, int height)
			{
				field.resize(width, height);
			}

			@Override
			public void query(String query)
			{
				field.value(query);
			}
		};
	}
}
