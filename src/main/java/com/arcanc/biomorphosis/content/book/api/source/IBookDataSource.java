/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.source;

import com.arcanc.biomorphosis.content.book.api.data.IBook;
import net.minecraft.core.HolderLookup;

@FunctionalInterface
public interface IBookDataSource
{
	IBook load(HolderLookup.Provider registries);
}
