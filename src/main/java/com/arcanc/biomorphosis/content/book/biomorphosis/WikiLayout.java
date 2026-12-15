/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.presentation.IBookLayout;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;

public final class WikiLayout implements IBookLayout
{
	@Override
	public Area navigationViewport(Area panel)
	{
		int side = OrganicWikiTheme.ribbonInset(panel.width());
		int edge = Math.min(4, panel.height() / 2);
		return new Area(panel.x() + side, panel.y() + edge, panel.width() - 2 * side, panel.height() - 2 * edge);
	}

	@Override
	public boolean horizontalNavigation()
	{
		return true;
	}

	@Override
	public boolean historyControls()
	{
		return false;
	}

	@Override
	public boolean showChapterOverview()
	{
		return false;
	}

	@Override
	public Regions arrange(int width, int height, IBookTheme theme, boolean search)
	{
		int margin = theme.padding(), gap = theme.gap(), row = theme.rowHeight() + 22;
		int left = Math.max(0, (width - 2 * margin - gap) / 3);
		int rightX = margin + left + gap;
		int right = Math.max(0, width - rightX - margin);
		int firstRow = margin + 24 + gap;
		int secondRow = firstRow + row + gap;
		int articleY = secondRow + row + gap;
		return new Regions(new Area(margin, margin, left, 24), new Area(0, 0, 0, 0),
				new Area(rightX, margin, right, search ? 24 : 0),
				new Area(rightX, firstRow, right, row), new Area(rightX, secondRow, right, row),
				new Area(rightX, articleY, right, Math.max(0, height - articleY - margin)),
				new Area(margin, firstRow, left, Math.max(0, height - firstRow - margin)));
	}
}
