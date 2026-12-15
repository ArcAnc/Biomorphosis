/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Playback;
import com.arcanc.biomorphosis.content.gui.framework.animation.Timeline;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class OrganicWikiTheme implements IBookTheme
{
	static final ResourceLocation RIBBON = Database.GUI.getTexturePath("gui/book/wiki/ribbon");
	static final ResourceLocation MEMBRANE = Database.GUI.getTexturePath("gui/book/wiki/membrane");

	static int ribbonInset(int width)
	{
		return Math.min(Math.max(0, (width - 1) / 2), Math.max(12, (int) Math.ceil(width * 0.08) + 4));
	}
	private static final Palette COLORS = new Palette(
			0xff30131d, 0xffecd5cc, 0xff371921, 0xff571d30, 0xff98405a, 0xff522633, 0xffad5570);

	@Override
	public Palette palette()
	{
		return COLORS;
	}

	@Override
	public int padding()
	{
		return 10;
	}

	@Override
	public int gap()
	{
		return 5;
	}

	@Override
	public int rowHeight()
	{
		return 23;
	}

	@Override
	public int titleInset()
	{
		return 10;
	}

	@Override
	public int articleInset()
	{
		return 5;
	}

	@Override
	public void opening(GuiDocument document, GuiElement content)
	{
		content.alpha.set(0.04);
		content.scaleX.set(0.95);
		content.scaleY.set(0.88);
		document.animations().play(Timeline.parallel(
				Tween.to(content.alpha, 1, 340, Easing.OUT_CUBIC),
				Tween.to(content.scaleX, 1, 380, Easing.OUT_CUBIC),
				Tween.to(content.scaleY, 1, 410, Easing.OUT_CUBIC)));
	}

	@Override
	public void navigationOpening(GuiDocument document, GuiElement chapters, @Nullable GuiElement search)
	{
		reveal(document, chapters);
		if (search != null)
			reveal(document, search);
	}

	@Override
	public void closing(GuiDocument document, GuiElement content, Runnable complete)
	{
		document.animations().cancel(content.alpha, content.scaleX, content.scaleY);
		document.animations().play(Timeline.parallel(
				Tween.to(content.alpha, 0, 190, Easing.EASE_IN),
				Tween.to(content.scaleX, 0.95, 190, Easing.EASE_IN),
				Tween.to(content.scaleY, 0.88, 190, Easing.EASE_IN))).onComplete(complete);
	}

	@Override
	public void articleChanged(GuiDocument document, GuiElement article)
	{
		document.animations().cancel(article.alpha, article.scaleY);
		article.alpha.set(0.35);
		article.scaleY.set(0.982);
		document.animations().play(Timeline.parallel(
				Tween.to(article.alpha, 1, 210, Easing.OUT_CUBIC),
				Tween.to(article.scaleY, 1, 210, Easing.OUT_CUBIC)));
	}

	@Override
	public Playback articleRevealed(GuiDocument document, GuiElement reader)
	{
		return reveal(document, reader);
	}

	@Override
	public Playback entriesRevealed(GuiDocument document, GuiElement entries)
	{
		return reveal(document, entries);
	}

	private static Playback reveal(GuiDocument document, GuiElement panel)
	{
		panel.x.set(panel.width.get());
		return document.animations().play(slideIn(panel));
	}

	private static Tween slideIn(GuiElement panel)
	{
		return Tween.to(panel.x, 0, 350, Easing.OUT_CUBIC);
	}

	@Override
	public Playback chapterChanged(GuiDocument document, GuiElement entries, Runnable replaceEntries)
	{
		return document.animations().play(Timeline.sequence(
				Tween.to(entries.x, entries.width.get(), 120, Easing.EASE_IN),
				Timeline.callback(replaceEntries),
				slideIn(entries)));
	}
}
