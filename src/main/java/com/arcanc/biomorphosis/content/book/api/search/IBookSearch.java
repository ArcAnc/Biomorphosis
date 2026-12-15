/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.search;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;

import java.util.List;
import java.util.function.Function;

@FunctionalInterface
public interface IBookSearch
{
	List<BookSearchResult> search(IBook book, String query);

	default Index prepare(IBook book, Function<IBookEntry, List<IBookContent>> content)
	{
		return query -> search(book, query);
	}

	@FunctionalInterface
	interface Index
	{
		List<BookSearchResult> search(String query);
	}
}
