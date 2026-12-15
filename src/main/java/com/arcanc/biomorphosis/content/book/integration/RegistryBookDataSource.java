/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.integration;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import com.arcanc.biomorphosis.content.book.api.source.IBookDataSource;
import com.arcanc.biomorphosis.content.book.implementation.content.BookTextContent;
import com.arcanc.biomorphosis.content.book.implementation.data.BookChapter;
import com.arcanc.biomorphosis.content.book.implementation.data.BookDefinition;
import com.arcanc.biomorphosis.content.book.implementation.data.BookEntry;
import com.arcanc.biomorphosis.content.book_data.BookChapterData;
import com.arcanc.biomorphosis.content.book_data.BookPageData;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record RegistryBookDataSource(ResourceLocation bookId, Component title,
									 ResourceKey<Registry<BookChapterData>> chapterRegistry,
									 ResourceKey<Registry<BookPageData>> pageRegistry) implements IBookDataSource
{
	@Override
	public IBook load(HolderLookup.Provider registries)
	{
		Map<ResourceLocation, BookChapterData> chapters = new LinkedHashMap<>();
		registries.lookup(this.chapterRegistry).ifPresent(registry -> registry.
				listElements().
				sorted(Comparator.comparing(holder -> holder.key().location())).
				forEach(holder ->
				{
					BookChapterData data = holder.value();
					if (chapters.putIfAbsent(data.id(), data) != null)
						Database.LOGGER.warn("Ignoring duplicate chapter {} from {} in book {}", data.id(), holder.key().location(), this.bookId);
				}));

		Map<ResourceLocation, List<IBookEntry>> entries = new LinkedHashMap<>();
		registries.lookup(this.pageRegistry).ifPresent(registry -> registry.listElements().forEach(holder ->
		{
			ResourceLocation chapterId = holder.value().chapter();
			if (chapters.containsKey(chapterId))
				entries.computeIfAbsent(chapterId, id -> new ArrayList<>()).add(toEntry(holder));
			else
				Database.LOGGER.warn("Ignoring article {} for missing chapter {} in book {}", holder.key().location(), chapterId, this.bookId);
		}));

		List<BookChapter> bookChapters = chapters.values().stream().
				sorted(Comparator.comparingInt(BookChapterData :: weight)).
				map(chapter ->
				{
					Component chapterTitle = Component.translatable(chapter.title());
					return new BookChapter(chapter.id(), chapterTitle, Optional.of(chapterTitle), chapter.weight(),
							chapter.author(), entries.getOrDefault(chapter.id(), List.of()));
				}).
				toList();
		return new BookDefinition(this.bookId, this.title, bookChapters);
	}

	private static IBookEntry toEntry(Holder.Reference<BookPageData> holder)
	{
		BookPageData page = holder.value();
		Component title = page.title().isBlank() ? Component.literal(holder.key().location().toString()) : Component.translatable(page.title());
		Optional<Component> icon = page.title().isBlank() ? Optional.empty() : Optional.of(title);
		List<IBookContent> content = page.text().isBlank() ? List.of() : List.of(new BookTextContent(Component.translatable(page.text()), true));
		return new BookEntry(holder.key().location(), page.chapter(), title, icon, content, page.tags(), page.author(), 0);
	}
}
