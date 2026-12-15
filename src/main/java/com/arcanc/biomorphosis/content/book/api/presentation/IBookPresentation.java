/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.presentation;

import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;

@FunctionalInterface
public interface IBookPresentation
{
	GuiDocument create(IBookSession session, BookPresentationContext context);

	default void closing(GuiDocument document, Runnable complete)
	{
		complete.run();
	}
}
