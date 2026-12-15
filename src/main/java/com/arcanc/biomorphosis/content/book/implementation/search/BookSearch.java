/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.search;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.content.IBookContentParser;
import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.data.IBookChapter;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import com.arcanc.biomorphosis.content.book.api.search.BookSearchResult;
import com.arcanc.biomorphosis.content.book.api.search.IBookSearch;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class BookSearch implements IBookSearch
{
	private static final Pattern TITLE_MARKUP = Pattern.compile("</[^<>]*?/>");
	private final IBookContentParser parser;

	public BookSearch(IBookContentParser parser)
	{
		this.parser = parser;
	}

	@Override
	public List<BookSearchResult> search(IBook book, String query)
	{
		return query.isBlank() ? List.of() : prepare(book, entry -> this.parser.parse(entry.content())).search(query);
	}

	@Override
	public Index prepare(IBook book, Function<IBookEntry, List<IBookContent>> content)
	{
		List<Searchable> index = new ArrayList<>();
		for (IBookChapter chapter : book.chapters())
		{
			Component title = displayTitle(chapter.title());
			index.add(new Searchable(new BookSearchResult(new BookPosition(chapter.id(), Optional.empty(), 0), title),
					normalize(title.getString())));
			for (IBookEntry entry : chapter.entries())
			{
				Component label = displayTitle(entry.title());
				StringBuilder text = new StringBuilder(normalize(label.getString() + " " + String.join(" ", entry.tags())));
				for (IBookContent part : content.apply(entry))
					for (Component fragment : part.searchableText())
						text.append(' ').append(normalize(fragment.getString()));
				index.add(new Searchable(new BookSearchResult(new BookPosition(chapter.id(), Optional.of(entry.id()), 0), label),
						text.toString()));
			}
		}
		return query ->
		{
			if (query.isBlank())
				return List.of();
			String[] terms = normalize(query).split("\\p{javaWhitespace}+");
			return index.stream().filter(entry -> matches(terms, entry.text())).map(Searchable :: result).toList();
		};
	}

	private record Searchable(BookSearchResult result, String text)
	{
	}

	private static Component displayTitle(Component title)
	{
		String localized = title.getString();
		String stripped = TITLE_MARKUP.matcher(localized).replaceAll("").strip();
		return stripped.equals(localized) ? title : Component.literal(stripped).withStyle(title.getStyle());
	}

	private static boolean matches(String[] terms, String text)
	{
		for (String term : terms)
			if (!text.contains(term))
				return false;
		return true;
	}

	private static String normalize(String input)
	{
		return input.strip().toLowerCase(Locale.ROOT);
	}
}
