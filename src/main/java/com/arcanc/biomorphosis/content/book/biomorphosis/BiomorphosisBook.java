/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.source.IBookDataSource;
import com.arcanc.biomorphosis.content.book.integration.RegistryBookDataSource;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class BiomorphosisBook
{
	public static final ResourceLocation ID = Database.rl("book");
	public static final IBookDataSource SOURCE = new RegistryBookDataSource(ID, Component.translatableWithFallback("biomorphosis.book.wiki", "Biomorphosis Wiki"),
			Registration.BookDataReg.CHAPTER_KEY, Registration.BookDataReg.PAGE_KEY);

	private BiomorphosisBook()
	{
	}
}
