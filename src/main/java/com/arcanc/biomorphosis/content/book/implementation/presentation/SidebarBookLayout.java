/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.presentation;

import com.arcanc.biomorphosis.content.book.api.presentation.IBookLayout;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;

public final class SidebarBookLayout implements IBookLayout
{
	@Override
	public Regions arrange(int width, int height, IBookTheme theme, boolean search)
	{
		int margin = theme.padding(), gap = theme.gap(), row = theme.rowHeight();
		int bodyWidth = Math.max(0, width - 2 * margin);
		int sidebar = Math.min(160, bodyWidth / 3);
		int articleX = margin + sidebar + gap;
		int articleWidth = Math.max(0, bodyWidth - sidebar - gap);
		int headerTitleWidth = Math.max(0, bodyWidth - 3 * row);
		int bodyY = margin + row + gap;
		int bodyHeight = Math.max(0, height - bodyY - margin);
		int searchHeight = search ? row : 0;
		int chaptersY = bodyY + (search ? row + gap : 0);
		int navigationHeight = Math.max(0, height - margin - chaptersY);
		int chaptersHeight = Math.max(0, (navigationHeight - gap) / 3);
		int entriesY = chaptersY + chaptersHeight + gap;
		return new Regions(
				new Area(margin, margin, headerTitleWidth, row),
				new Area(width - margin - 3 * row, margin, 3 * row, row),
				new Area(margin, bodyY, sidebar, searchHeight),
				new Area(margin, chaptersY, sidebar, chaptersHeight),
				new Area(margin, entriesY, sidebar, Math.max(0, height - margin - entriesY)),
				new Area(articleX, bodyY, articleWidth, bodyHeight));
	}
}
