/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.presentation;

public record BookPresentationContext(int width, int height, boolean textInput)
{
	public BookPresentationContext
	{
		if (width < 1 || height < 1)
			throw new IllegalArgumentException("Book dimensions must be positive");
	}
}
