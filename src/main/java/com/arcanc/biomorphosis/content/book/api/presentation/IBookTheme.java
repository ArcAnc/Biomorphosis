/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.presentation;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.Playback;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import org.jetbrains.annotations.Nullable;

public interface IBookTheme
{
	Palette palette();

	int padding();

	int gap();

	int rowHeight();

	default int titleInset()
	{
		return 4;
	}

	default int articleInset()
	{
		return 0;
	}

	default void opening(GuiDocument document, GuiElement content)
	{
	}

	default void navigationOpening(GuiDocument document, GuiElement chapters, @Nullable GuiElement search)
	{
	}

	default void closing(GuiDocument document, GuiElement content, Runnable complete)
	{
		complete.run();
	}

	default void articleChanged(GuiDocument document, GuiElement article)
	{
	}

	default @Nullable Playback articleRevealed(GuiDocument document, GuiElement reader)
	{
		return null;
	}

	default @Nullable Playback entriesRevealed(GuiDocument document, GuiElement entries)
	{
		return null;
	}

	default @Nullable Playback chapterChanged(GuiDocument document, GuiElement entries, Runnable replaceEntries)
	{
		replaceEntries.run();
		return null;
	}

	record Palette(int backdrop, int panel, int text, int button, int selected, int scrollTrack, int scrollThumb)
	{
	}
}
