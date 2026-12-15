/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.parsing;

import com.arcanc.biomorphosis.content.book.api.content.BookContentType;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.content.IBookContentParser;
import com.arcanc.biomorphosis.content.book.implementation.content.BookTextContent;
import com.arcanc.biomorphosis.content.book.registry.BookContentRegistry;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class BookMarkupParser implements IBookContentParser
{
	private final BookContentRegistry registry;

	public BookMarkupParser(BookContentRegistry registry)
	{
		this.registry = registry;
	}

	@Override
	public List<IBookContent> parse(List<? extends IBookContent> content)
	{
		List<IBookContent> result = new ArrayList<>();
		for (IBookContent part : content)
		{
			if (part instanceof BookTextContent text && text.markup())
				parseText(text.text(), result);
			else
				result.add(part);
		}
		return List.copyOf(result);
	}

	private void parseText(Component text, List<IBookContent> result)
	{
		String localized = text.getString();
		int cursor = 0;
		int start = localized.indexOf("</");
		int close = start < 0 ? -1 : localized.indexOf("/>", start + 2);
		while (start >= 0)
		{
			addText(text, cursor, start, result);
			int next = localized.indexOf("</", start + 2);
			int end;
			if (close >= 0 && (next < 0 || close < next))
			{
				end = close + 2;
				close = next < 0 ? -1 : localized.indexOf("/>", next + 2);
			}
			else
				end = next < 0 ? localized.length() : next;
			String token = localized.substring(start, end);
			try
			{
				result.add(decode(token));
			}
			catch (RuntimeException exception)
			{
				Database.LOGGER.warn("Invalid book markup {}: {}", token, exception.toString());
				addText(text, start, end, result);
			}
			cursor = end;
			start = next;
		}
		addText(text, cursor, localized.length(), result);
	}

	private IBookContent decode(String token)
	{
		if (!token.endsWith("/>"))
			throw new IllegalArgumentException("Missing closing delimiter");
		String[] fields = token.substring(2, token.length() - 2).split(";", -1);
		ResourceLocation id = fields[0].contains(":") ? ResourceLocation.parse(fields[0]) : Database.rl(fields[0]);
		BookContentType<?> type = this.registry.find(id);
		if (type == null)
			throw new IllegalArgumentException("Unknown type " + id);
		return type.decode(List.copyOf(Arrays.asList(fields).subList(1, fields.length)));
	}

	private static void addText(Component text, int start, int end, List<IBookContent> result)
	{
		if (start == end)
			return;
		MutableComponent piece = Component.empty();
		int[] offset = {0};
		text.visit((style, segment) ->
		{
			int from = Math.max(0, start - offset[0]);
			int to = Math.min(segment.length(), end - offset[0]);
			if (from < to)
				piece.append(Component.literal(segment.substring(from, to)).withStyle(style));
			offset[0] += segment.length();
			return offset[0] >= end ? Optional.of(Boolean.TRUE) : Optional.empty();
		}, Style.EMPTY);
		result.add(new BookTextContent(piece));
	}
}
