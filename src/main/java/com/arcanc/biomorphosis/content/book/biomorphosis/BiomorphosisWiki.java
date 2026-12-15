/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import com.arcanc.biomorphosis.content.book.api.navigation.BookSessionState;
import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookPresentation;
import com.arcanc.biomorphosis.content.book.implementation.navigation.BookSession;
import com.arcanc.biomorphosis.content.book.implementation.presentation.DocumentBookPresentation;
import com.arcanc.biomorphosis.content.book.implementation.search.BookSearch;
import com.arcanc.biomorphosis.content.book.integration.client.BookContentPresentation;
import com.arcanc.biomorphosis.content.book.integration.client.StandardBookComponents;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.client.gui.Font;
import net.minecraft.core.HolderLookup;

import java.util.List;
import java.util.Optional;

public final class BiomorphosisWiki
{
	private BiomorphosisWiki()
	{
	}

	public static IBookPresentation presentation(Font font, BookContentPresentation content)
	{
		return new DocumentBookPresentation(new WikiLayout(), new OrganicWikiTheme(),
				new WikiComponents(font, new StandardBookComponents(font, content)), content.parser(), new BookSearch(content.parser()));
	}

	public static IBookSession session(HolderLookup.Provider registries, Optional<BookPosition> bookmark)
	{
		IBook book = BiomorphosisBook.SOURCE.load(registries);
		IBookSession session = new BookSession(book, Optional.of(Database.GUI.GuideBook.Chapters.TITLE.location()));
		bookmark.ifPresent(saved -> session.restore(new BookSessionState(book.id(), Optional.of(saved), List.of(), List.of(), "")));
		return session;
	}
}
