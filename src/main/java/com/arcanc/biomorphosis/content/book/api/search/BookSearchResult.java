/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.search;

import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import net.minecraft.network.chat.Component;

public record BookSearchResult(BookPosition target, Component title)
{
}
