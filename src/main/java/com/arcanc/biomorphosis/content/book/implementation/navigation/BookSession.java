/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.navigation;

import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.data.IBookChapter;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import com.arcanc.biomorphosis.content.book.api.navigation.BookSessionState;
import com.arcanc.biomorphosis.content.book.api.navigation.IBookNavigation;
import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class BookSession implements IBookSession, IBookNavigation
{
	private static final int MAX_HISTORY = 128;

	private final Optional<ResourceLocation> startingChapter;
	private final Map<ResourceLocation, IBookChapter> chapters = new HashMap<>();
	private final Map<ResourceLocation, IBookEntry> entries = new HashMap<>();
	private final Deque<BookPosition> back = new ArrayDeque<>();
	private final Deque<BookPosition> forward = new ArrayDeque<>();
	private final List<Listener> listeners = new ArrayList<>();
	private IBook book;
	private @Nullable BookPosition position;
	private String query = "";
	private boolean closed;

	public BookSession(IBook book)
	{
		this(book, Optional.empty());
	}

	public BookSession(IBook book, Optional<ResourceLocation> startingChapter)
	{
		this.book = book;
		this.startingChapter = startingChapter;
		indexBook();
		this.position = start();
	}

	@Override
	public IBook book()
	{
		return this.book;
	}

	@Override
	public IBookNavigation navigation()
	{
		return this;
	}

	@Override
	public Optional<BookPosition> position()
	{
		return Optional.ofNullable(this.position);
	}

	@Override
	public Optional<IBookChapter> chapter()
	{
		return position().map(position -> this.chapters.get(position.chapterId()));
	}

	@Override
	public Optional<IBookEntry> entry()
	{
		return position().flatMap(BookPosition :: entryId).map(this.entries :: get);
	}

	@Override
	public boolean openChapter(ResourceLocation chapterId)
	{
		return visit(overview(chapterId));
	}

	@Override
	public boolean openEntry(ResourceLocation entryId)
	{
		requireOpen();
		IBookEntry entry = this.entries.get(entryId);
		return entry != null && visit(new BookPosition(entry.chapterId(), Optional.of(entry.id()), 0));
	}

	@Override
	public boolean visit(BookPosition position)
	{
		requireOpen();
		BookPosition target = resolve(position);
		if (target == null)
			return false;
		if (target.equals(this.position))
			return true;
		if (this.position != null)
			push(this.back, this.position);
		this.forward.clear();
		setPosition(target);
		return true;
	}

	@Override
	public boolean canGoBack()
	{
		return !this.closed && !this.back.isEmpty();
	}

	@Override
	public boolean canGoForward()
	{
		return !this.closed && !this.forward.isEmpty();
	}

	@Override
	public boolean back()
	{
		return move(this.back, this.forward);
	}

	@Override
	public boolean forward()
	{
		return move(this.forward, this.back);
	}

	@Override
	public void setScrollOffset(double offset)
	{
		requireOpen();
		if (this.position != null)
			setPosition(this.position.withScrollOffset(offset));
	}

	@Override
	public String query()
	{
		return this.query;
	}

	@Override
	public void setQuery(String query)
	{
		requireOpen();
		if (this.query.equals(query))
			return;
		this.query = query;
		publish(Change.QUERY);
	}

	@Override
	public BookSessionState snapshot()
	{
		return new BookSessionState(this.book.id(), position(), List.copyOf(this.back), List.copyOf(this.forward), this.query);
	}

	@Override
	public void restore(BookSessionState state)
	{
		requireOpen();
		requireSameBook(state.bookId());
		applyState(state);
		publish(Change.RESTORED);
	}

	@Override
	public void replaceBook(IBook book)
	{
		requireOpen();
		requireSameBook(book.id());
		BookSessionState state = snapshot();
		this.book = book;
		indexBook();
		applyState(state);
		publish(Change.BOOK);
	}

	@Override
	public Subscription subscribe(Consumer<Change> callback)
	{
		requireOpen();
		Listener listener = new Listener(callback);
		this.listeners.add(listener);
		return () -> this.listeners.remove(listener);
	}

	@Override
	public boolean closed()
	{
		return this.closed;
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		try
		{
			publish(Change.CLOSED);
		}
		finally
		{
			this.listeners.clear();
		}
	}

	private boolean move(Deque<BookPosition> source, Deque<BookPosition> destination)
	{
		requireOpen();
		BookPosition previous = source.pollLast();
		if (previous == null)
			return false;
		if (this.position != null)
			push(destination, this.position);
		setPosition(previous);
		return true;
	}

	private void setPosition(BookPosition position)
	{
		if (Objects.equals(this.position, position))
			return;
		this.position = position;
		publish(Change.POSITION);
	}

	private void indexBook()
	{
		this.chapters.clear();
		this.entries.clear();
		for (IBookChapter chapter : this.book.chapters())
		{
			this.chapters.put(chapter.id(), chapter);
			for (IBookEntry entry : chapter.entries())
				this.entries.put(entry.id(), entry);
		}
	}

	private void applyState(BookSessionState state)
	{
		BookPosition saved = state.position().orElse(null);
		this.position = saved == null ? null : resolve(saved);
		if (this.position == null && saved != null)
			this.position = resolve(overview(saved.chapterId()));
		if (this.position == null)
			this.position = start();
		restoreHistory(this.back, state.back());
		restoreHistory(this.forward, state.forward());
		this.query = state.query();
	}

	private void restoreHistory(Deque<BookPosition> destination, List<BookPosition> visits)
	{
		destination.clear();
		for (BookPosition position : visits)
		{
			BookPosition target = resolve(position);
			if (target != null && !target.equals(destination.peekLast()))
				push(destination, target);
		}
		while (!destination.isEmpty() && destination.peekLast().equals(this.position))
			destination.removeLast();
	}

	private @Nullable BookPosition resolve(BookPosition position)
	{
		if (position.entryId().isEmpty())
			return this.chapters.containsKey(position.chapterId()) ? position : null;
		IBookEntry entry = this.entries.get(position.entryId().orElseThrow());
		if (entry == null || !this.chapters.containsKey(entry.chapterId()))
			return null;
		return new BookPosition(entry.chapterId(), position.entryId(), position.scrollOffset());
	}

	private @Nullable BookPosition start()
	{
		ResourceLocation preferred = this.startingChapter.orElse(null);
		if (preferred != null && this.chapters.containsKey(preferred))
			return overview(preferred);
		return this.book.chapters().isEmpty() ? null : overview(this.book.chapters().getFirst().id());
	}

	private static BookPosition overview(ResourceLocation chapterId)
	{
		return new BookPosition(chapterId, Optional.empty(), 0);
	}

	private static void push(Deque<BookPosition> history, BookPosition position)
	{
		if (history.size() >= MAX_HISTORY)
			history.removeFirst();
		history.addLast(position);
	}

	private void requireOpen()
	{
		if (this.closed)
			throw new IllegalStateException("Book session is closed");
	}

	private void requireSameBook(ResourceLocation id)
	{
		if (!this.book.id().equals(id))
			throw new IllegalArgumentException("Session is for " + this.book.id() + ", received " + id);
	}

	private void publish(Change change)
	{
		for (Listener listener : List.copyOf(this.listeners))
			if (this.listeners.contains(listener))
				listener.callback.accept(change);
	}

	private static final class Listener
	{
		private final Consumer<Change> callback;

		private Listener(Consumer<Change> callback)
		{
			this.callback = callback;
		}
	}
}
