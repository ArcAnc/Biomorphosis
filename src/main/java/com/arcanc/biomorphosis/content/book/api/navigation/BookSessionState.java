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

import java.util.List;
import java.util.Optional;

public record BookSessionState(ResourceLocation bookId, Optional<BookPosition> position, List<BookPosition> back,
								List<BookPosition> forward, String query)
{
	public BookSessionState
	{
		back = List.copyOf(back);
		forward = List.copyOf(forward);
	}
}
