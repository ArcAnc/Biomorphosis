/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.presentation;

import com.arcanc.biomorphosis.content.book.api.content.BookContentContext;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.content.IBookContentParser;
import com.arcanc.biomorphosis.content.book.api.data.IBookChapter;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.book.api.presentation.*;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookComponentFactory.SearchField;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookComponentFactory.Surface;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookLayout.Area;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookLayout.Regions;
import com.arcanc.biomorphosis.content.book.api.search.BookSearchResult;
import com.arcanc.biomorphosis.content.book.api.search.IBookSearch;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.Playback;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiScrollPane;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

public final class DocumentBookPresentation implements IBookPresentation
{
	private static final Pattern ICON_MARKUP = Pattern.compile("</(?:item|block|image);[^<>]*?/>");
	private final IBookLayout layout;
	private final IBookTheme theme;
	private final IBookComponentFactory components;
	private final IBookContentParser parser;
	private final IBookSearch search;

	public DocumentBookPresentation(IBookLayout layout, IBookTheme theme, IBookComponentFactory components,
									IBookContentParser parser, IBookSearch search)
	{
		this.layout = layout;
		this.theme = theme;
		this.components = components;
		this.parser = parser;
		this.search = search;
	}

	@Override
	public GuiDocument create(IBookSession session, BookPresentationContext context)
	{
		GuiDocument document = new GuiDocument(context.width(), context.height());
		try
		{
			BookView view = document.add(new BookView(document, session, context));
			view.reflow(true);
			this.theme.opening(document, view);
			view.openNavigation();
			return document;
		}
		catch (RuntimeException | Error failure)
		{
			document.close();
			throw failure;
		}
	}

	@Override
	public void closing(GuiDocument document, Runnable complete)
	{
		this.theme.closing(document, document.root(), complete);
	}

	private class BookView extends GuiContainer
	{
		private final GuiDocument owner;
		private final IBookSession session;
		private final IBookSession.Subscription subscription;
		private final BookContentContext contentContext;
		private static final int MAX_PARSED_ARTICLES = 128;
		private final Map<ResourceLocation, List<IBookContent>> parsed = new LinkedHashMap<>(16, 0.75f, true);
		private @Nullable IBookSearch.Index searchIndex;
		private long resourceRevision = GuiDocument.resourceRevision();
		private final GuiElement backdrop, titlePanel, chapterPanel, entryPanel, articlePanel;
		private final @Nullable GuiElement accessory;
		private final GuiContainer title, tools, chapterBounds, chapterStrip, entriesBounds, entryStrip, articleBounds, reader;
		private final @Nullable GuiContainer searchBounds;
		private final GuiScrollPane chapters, entries, article;
		private final @Nullable SearchField searchField;
		private Language language = Language.getInstance();
		private int lastWidth = -1, lastHeight = -1;
		private @Nullable BookPosition displayed;
		private boolean firstUpdate = true;
		private boolean showedBack, showedForward;
		private @Nullable Playback chapterTransition;
		private @Nullable Playback readerReveal;

		private BookView(GuiDocument document, IBookSession session, BookPresentationContext context)
		{
			super(context.width(), context.height());
			this.owner = document;
			this.session = session;
			this.contentContext = new BookContentContext(session.navigation());
			this.backdrop = panel(Surface.BACKDROP);
			this.titlePanel = panel(Surface.TITLE);
			this.accessory = components.accessory(theme).map(this :: add).orElse(null);
			this.title = add(new GuiContainer(0, 0).clip(true));
			this.tools = add(new GuiContainer(0, 0));
			this.chapterBounds = add(new GuiContainer(0, 0).clip(true));
			this.chapterStrip = this.chapterBounds.add(new GuiContainer(0, 0));
			this.chapterPanel = this.chapterStrip.add(components.panel(theme, Surface.CHAPTERS));
			this.chapters = this.chapterStrip.add(components.scrollPane(theme));
			this.entriesBounds = add(new GuiContainer(0, 0).clip(true));
			this.entryStrip = this.entriesBounds.add(new GuiContainer(0, 0));
			this.entryStrip.visible(false);
			this.entryPanel = this.entryStrip.add(components.panel(theme, Surface.ENTRIES));
			this.entries = this.entryStrip.add(components.scrollPane(theme));
			this.chapters.horizontal(layout.horizontalNavigation());
			this.entries.horizontal(layout.horizontalNavigation());
			this.articleBounds = add(new GuiContainer(0, 0).clip(true));
			this.reader = this.articleBounds.add(new GuiContainer(0, 0));
			this.reader.visible(false);
			this.articlePanel = this.reader.add(components.panel(theme, Surface.ARTICLE));
			this.article = this.reader.add(components.scrollPane(theme));
			this.article.onScroll(session :: setScrollOffset);
			this.searchField = context.textInput() ? components.searchField(theme, session :: setQuery) : null;
			this.searchBounds = this.searchField != null ? add(new GuiContainer(0, 0).clip(true)) : null;
			if (this.searchField != null)
				Objects.requireNonNull(this.searchBounds).add(this.searchField.element());
			this.subscription = session.subscribe(this :: changed);
		}

		private GuiElement panel(Surface surface)
		{
			return add(components.panel(theme, surface));
		}

		private void openNavigation()
		{
			theme.navigationOpening(this.owner, this.chapterStrip, this.searchField == null ? null : this.searchField.element());
		}

		@Override
		public void update(double delta)
		{
			boolean resourcesChanged = this.language != Language.getInstance() || this.resourceRevision != GuiDocument.resourceRevision();
			if (resourcesChanged)
			{
				this.language = Language.getInstance();
				this.resourceRevision = GuiDocument.resourceRevision();
				invalidateContent();
			}
			boolean widthChanged = this.lastWidth != (int) this.owner.root().width.get();
			if (resourcesChanged || widthChanged || this.lastHeight != (int) this.owner.root().height.get())
				reflow(resourcesChanged);
			if (this.firstUpdate)
			{
				this.firstUpdate = false;
				if (widthChanged)
					openNavigation();
			}
			super.update(delta);
		}

		private void reflow(boolean rebuild)
		{
			double oldTitleWidth = this.title.width.get(), oldToolsWidth = this.tools.width.get();
			int oldChapterWidth = this.chapters.contentWidth(), oldEntryWidth = this.entries.contentWidth();
			int oldArticleWidth = this.article.contentWidth();
			this.lastWidth = (int) this.owner.root().width.get();
			this.lastHeight = (int) this.owner.root().height.get();
			place(this, new Area(0, 0, this.lastWidth, this.lastHeight));
			place(this.backdrop, new Area(0, 0, this.lastWidth, this.lastHeight));
			Regions regions = layout.arrange(this.lastWidth, this.lastHeight, theme, this.searchField != null);
			place(this.title, regions.title());
			place(this.titlePanel, regions.title());
			place(this.tools, regions.tools());
			if (this.accessory != null)
				place(this.accessory, regions.accessory());
			placeClippedPane(this.chapterBounds, this.chapterStrip, this.chapterPanel, this.chapters, regions.chapters(), layout.navigationViewport(regions.chapters()));
			placeClippedPane(this.entriesBounds, this.entryStrip, this.entryPanel, this.entries, regions.entries(), layout.navigationViewport(regions.entries()));
			Area articleArea = regions.article();
			int inset = Math.clamp(theme.articleInset(), 0, Math.min(articleArea.width(), articleArea.height()) / 2);
			Area articleViewport = new Area(articleArea.x() + inset, articleArea.y() + inset, articleArea.width() - 2 * inset, articleArea.height() - 2 * inset);
			placeClippedPane(this.articleBounds, this.reader, this.articlePanel, this.article, articleArea, articleViewport);
			if (this.searchBounds != null && this.searchField != null)
			{
				Area searchArea = regions.search();
				place(this.searchBounds, searchArea);
				this.searchField.element().visible(searchArea.width() > 0 && searchArea.height() > 0);
				this.searchField.resize(Math.max(1, searchArea.width()), Math.max(1, searchArea.height()));
				this.searchField.query(this.session.query());
			}
			this.displayed = this.session.position().orElse(null);
			if (rebuild || oldTitleWidth != this.title.width.get() || oldToolsWidth != this.tools.width.get())
				refreshTitle();
			if (rebuild || oldChapterWidth != this.chapters.contentWidth())
				refreshChapters();
			if (rebuild || oldEntryWidth != this.entries.contentWidth())
				refreshEntries();
			if (rebuild || oldArticleWidth != this.article.contentWidth())
				refreshArticle();
			else
				restoreArticleOffset();
		}

		private void changed(IBookSession.Change change)
		{
			switch (change)
			{
				case BOOK ->
				{
					stopChapterTransition();
					invalidateContent();
					reflow(true);
				}
				case POSITION, RESTORED ->
				{
					BookPosition current = this.session.position().orElse(null);
					BookPosition previous = this.displayed;
					this.displayed = current;
					if (!sameTarget(previous, current))
					{
						if (!Objects.equals(chapterId(previous), chapterId(current)))
							if (this.entryStrip.visible() && current != null)
							{
								if (this.chapterTransition != null)
									this.chapterTransition.stop();
								this.chapterTransition = theme.chapterChanged(this.owner, this.entryStrip, () ->
								{
									this.entries.scrollTo(0);
									refreshEntries();
								});
							}
							else
								refreshEntries();
						boolean wasVisible = this.reader.visible();
						refreshArticle();
						if (wasVisible && this.reader.visible())
							theme.articleChanged(this.owner, this.article);
					}
					else
						this.article.scrollTo(current == null ? 0 : current.scrollOffset());
					if (this.showedBack != this.session.navigation().canGoBack() ||
							this.showedForward != this.session.navigation().canGoForward())
						refreshTools();
					if (change == IBookSession.Change.RESTORED)
						refreshQuery();
				}
				case QUERY -> refreshQuery();
				case CLOSED -> this.owner.enabled(false);
			}
		}

		private void refreshQuery()
		{
			if (this.searchField != null)
				this.searchField.query(this.session.query());
			stopChapterTransition();
			this.entries.scrollTo(0);
			refreshEntries();
		}

		private void stopChapterTransition()
		{
			if (this.chapterTransition != null)
			{
				this.chapterTransition.stop();
				this.chapterTransition = null;
				this.entryStrip.x.set(0);
				this.entryStrip.alpha.set(1);
				this.entryStrip.scaleY.set(1);
			}
		}

		private void refreshTitle()
		{
			this.title.clear();
			int width = (int) this.title.width.get();
			int inset = Math.clamp(theme.titleInset(), 0, Math.max(0, (width - 1) / 2));
			this.title.add(components.title(this.session.book().title(), Math.max(1, width - 2 * inset), theme)).position(inset, 4);
			refreshTools();
		}

		private void refreshTools()
		{
			this.tools.clear();
			if (!layout.historyControls())
				return;
			int width = (int) this.tools.width.get() / 2;
			this.showedBack = this.session.navigation().canGoBack();
			this.showedForward = this.session.navigation().canGoForward();
			if (this.showedBack)
				this.tools.add(components.button(Component.literal("‹"), false, width, theme, this.session.navigation() :: back));
			if (this.showedForward)
				this.tools.add(components.button(Component.literal("›"), false, width, theme, this.session.navigation() :: forward)).position(width, 0);
		}

		private void refreshChapters()
		{
			Rows rows = new Rows(this.chapters, layout.horizontalNavigation());
			for (IBookChapter chapter : this.session.book().chapters())
				rows.button(label(chapter.title()), chapter.icon(), () -> chapter.id().equals(chapterId(this.displayed)),
						() -> this.session.navigation().openChapter(chapter.id()));
			this.chapters.setContent(rows.finish());
		}

		private void refreshEntries()
		{
			Rows rows = new Rows(this.entries, layout.horizontalNavigation());
			boolean searching = this.searchField != null && !this.session.query().isBlank();
			boolean showEntries = searching || this.session.chapter().isPresent();
			boolean revealing = showEntries && !this.entryStrip.visible();
			this.entryStrip.visible(showEntries);
			if (searching)
			{
				if (this.searchIndex == null)
					this.searchIndex = search.prepare(this.session.book(), this :: parsedContent);
				List<BookSearchResult> results = this.searchIndex.search(this.session.query());
				for (BookSearchResult result : results)
					rows.button(result.title(), Optional.empty(), () -> sameTarget(this.displayed, result.target()), () -> this.session.navigation().visit(result.target()));
				if (results.isEmpty())
					rows.line(Component.literal("No results"));
			}
			else
				this.session.chapter().ifPresent(chapter ->
				{
					for (IBookEntry entry : chapter.entries())
						rows.button(label(entry.title()), entry.icon(), () ->
							this.displayed != null && this.displayed.entryId().filter(entry.id() :: equals).isPresent(), () ->
						{
							if (this.session.chapter().map(IBookChapter :: id).filter(chapter.id() :: equals).isPresent())
								this.session.navigation().openEntry(entry.id());
						});
				});
			this.entries.setContent(rows.finish());
			if (revealing)
				this.chapterTransition = theme.entriesRevealed(this.owner, this.entryStrip);
			else if (!showEntries)
				stopChapterTransition();
		}

		private void refreshArticle()
		{
			Rows rows = new Rows(this.article, false);
			IBookEntry entry = this.session.entry().orElse(null);
			List<IBookContent> contents = entry == null ? List.of() : parsedContent(entry);
			IBookComponentFactory.ArticleAccessory articleAccessory = this.accessory instanceof IBookComponentFactory.ArticleAccessory accessory ? accessory : null;
			if (articleAccessory != null)
				articleAccessory.showArticle(Optional.ofNullable(entry), contents);
			boolean showReader = entry != null || layout.showChapterOverview();
			boolean revealing = showReader && !this.reader.visible();
			this.reader.visible(showReader);
			if (entry != null)
			{
				rows.line(label(entry.title()));
				for (IBookContent content : contents)
					if (articleAccessory == null || !articleAccessory.replacesContent(content))
						rows.add(components.content(content, this.contentContext, rows.innerWidth, theme));
			}
			else if (showReader)
				this.session.chapter().ifPresent(chapter -> rows.line(label(chapter.title())));
			this.article.setContent(rows.finish());
			restoreArticleOffset();
			if (revealing)
				this.readerReveal = theme.articleRevealed(this.owner, this.reader);
			else if (!showReader && this.readerReveal != null)
			{
				this.readerReveal.stop();
				this.readerReveal = null;
			}
		}

		private void restoreArticleOffset()
		{
			this.article.scrollTo(this.session.position().map(BookPosition :: scrollOffset).orElse(0.0));
		}

		private List<IBookContent> parsedContent(IBookEntry entry)
		{
			List<IBookContent> cached = this.parsed.get(entry.id());
			if (cached != null)
				return cached;
			List<IBookContent> content = List.copyOf(parser.parse(entry.content()));
			this.parsed.put(entry.id(), content);
			if (this.parsed.size() > MAX_PARSED_ARTICLES)
				this.parsed.remove(this.parsed.keySet().iterator().next());
			return content;
		}

		private void invalidateContent()
		{
			this.parsed.clear();
			this.searchIndex = null;
		}

		@Override
		protected void onClose()
		{
			this.subscription.close();
			invalidateContent();
			super.onClose();
		}

		private class Rows
		{
			private final GuiContainer content;
			private final int innerWidth;
			private final boolean horizontal;
			private int cursor = 4, crossSize;

			private Rows(GuiScrollPane pane, boolean horizontal)
			{
				int width = pane.contentWidth();
				this.content = pane.flowContent(width);
				this.innerWidth = Math.max(1, width - 8);
				this.horizontal = horizontal;
			}

			private void button(Component label, Optional<Component> icon, BooleanSupplier selected, Runnable action)
			{
				int width = this.horizontal ? theme.rowHeight() : this.innerWidth;
				add(components.navigation(label, icon, selected, width, theme, action));
			}

			private void line(Component label)
			{
				add(components.title(label, this.innerWidth, theme));
			}

			private void add(GuiElement element)
			{
				double width = element.width.get();
				double scale = width > this.innerWidth ? this.innerWidth / width : 1;
				double left = element.horizontalAlignment() == GuiElement.HorizontalAlignment.CENTER ? 4 + (this.innerWidth - width * scale) / 2 : 4;
				element.pivot(0, 0).position(this.horizontal ? this.cursor : left, this.horizontal ? 4 : this.cursor);
				element.scaleX.set(scale);
				element.scaleY.set(scale);
				this.content.add(element);
				this.cursor += (int) Math.ceil((this.horizontal ? width : element.height.get()) * scale) + 4;
				this.crossSize = Math.max(this.crossSize, (int) Math.ceil(element.height.get() * scale) + 8);
			}

			private GuiContainer finish()
			{
				if (this.horizontal)
					this.content.width.set(this.cursor);
				this.content.height.set(this.horizontal ? this.crossSize : this.cursor);
				return this.content;
			}
		}
	}

	private static void placeClippedPane(GuiContainer bounds, GuiContainer group, GuiElement panel, GuiScrollPane pane, Area area, Area viewport)
	{
		place(bounds, area);
		group.width.set(area.width());
		group.height.set(area.height());
		panel.width.set(area.width());
		panel.height.set(area.height());
		pane.position(viewport.x() - area.x(), viewport.y() - area.y());
		pane.resize(viewport.width(), viewport.height());
	}

	private static void place(GuiElement element, Area area)
	{
		element.position(area.x(), area.y());
		element.width.set(area.width());
		element.height.set(area.height());
	}

	private static @Nullable ResourceLocation chapterId(@Nullable BookPosition position)
	{
		return position == null ? null : position.chapterId();
	}

	private static boolean sameTarget(@Nullable BookPosition previous, @Nullable BookPosition next)
	{
		if (previous == null || next == null)
			return previous == next;
		return previous.chapterId().equals(next.chapterId()) && previous.entryId().equals(next.entryId());
	}

	private static Component label(Component title)
	{
		String text = title.getString();
		String clean = ICON_MARKUP.matcher(text).replaceAll("").strip();
		return clean.equals(text) ? title : Component.literal(clean).withStyle(title.getStyle());
	}
}
