/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.presentation;

@FunctionalInterface
public interface IBookLayout
{
	Regions arrange(int width, int height, IBookTheme theme, boolean search);

	default Area navigationViewport(Area panel)
	{
		return panel;
	}

	default boolean horizontalNavigation()
	{
		return false;
	}

	default boolean historyControls()
	{
		return true;
	}

	default boolean showChapterOverview()
	{
		return true;
	}

	record Area(int x, int y, int width, int height)
	{
		public Area
		{
			if (width < 0 || height < 0)
				throw new IllegalArgumentException("Book area dimensions cannot be negative");
		}
	}

	record Regions(Area title, Area tools, Area search, Area chapters, Area entries, Area article, Area accessory)
	{
		public Regions(Area title, Area tools, Area search, Area chapters, Area entries, Area article)
		{
			this(title, tools, search, chapters, entries, article, new Area(0, 0, 0, 0));
		}
	}
}
