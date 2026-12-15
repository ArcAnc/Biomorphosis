/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.navigation;

import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.data.IBookChapter;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;

import java.util.Optional;
import java.util.function.Consumer;

public interface IBookSession extends AutoCloseable
{
	IBook book();

	IBookNavigation navigation();

	Optional<BookPosition> position();

	Optional<IBookChapter> chapter();

	Optional<IBookEntry> entry();

	void setScrollOffset(double offset);

	String query();

	void setQuery(String query);

	BookSessionState snapshot();

	void restore(BookSessionState state);

	void replaceBook(IBook book);

	Subscription subscribe(Consumer<Change> listener);

	boolean closed();

	@Override
	void close();

	enum Change
	{
		POSITION, QUERY, BOOK, RESTORED, CLOSED
	}

	@FunctionalInterface
	interface Subscription extends AutoCloseable
	{
		@Override
		void close();
	}
}
