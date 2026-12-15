/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.presentation;

import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;

public record BookTheme(Palette palette, int padding, int gap, int rowHeight) implements IBookTheme
{
	public static final BookTheme DEFAULT = new BookTheme(
			new Palette(0xff20262b, 0xfff1f1ec, 0xff18242b, 0xffe4e8e8, 0xffaecfdc, 0xffd6dedd, 0xff52707e), 10, 6, 20);

	public BookTheme
	{
		if (padding < 0 || gap < 0 || rowHeight < 1)
			throw new IllegalArgumentException("Invalid book theme spacing");
	}
}
