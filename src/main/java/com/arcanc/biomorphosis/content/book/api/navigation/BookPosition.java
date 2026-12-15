/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.navigation;

import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record BookPosition(ResourceLocation chapterId, Optional<ResourceLocation> entryId, double scrollOffset)
{
	public BookPosition
	{
		if (!Double.isFinite(scrollOffset) || scrollOffset < 0)
			throw new IllegalArgumentException("Invalid book scroll offset: " + scrollOffset);
	}

	public BookPosition withScrollOffset(double offset)
	{
		return new BookPosition(this.chapterId, this.entryId, offset);
	}
}
