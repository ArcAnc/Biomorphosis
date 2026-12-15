/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.source;

import com.arcanc.biomorphosis.content.book.api.data.IBook;
import com.arcanc.biomorphosis.content.book.api.source.IBookDataSource;
import net.minecraft.core.HolderLookup;

/** Supplies a book defined in code, without reading any registries. */
public record InMemoryBookDataSource(IBook book) implements IBookDataSource
{
	@Override
	public IBook load(HolderLookup.Provider registries)
	{
		return this.book;
	}
}
