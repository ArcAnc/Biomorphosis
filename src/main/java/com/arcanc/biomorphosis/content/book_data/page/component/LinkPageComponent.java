/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component;

import com.arcanc.biomorphosis.content.book.api.navigation.IBookLinkNavigation;
import com.arcanc.biomorphosis.content.book.implementation.content.BuiltInBookContent;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class LinkPageComponent extends AbstractPageComponent
{
	private final BuiltInBookContent.Link link;
	private final IBookLinkNavigation navigation;
	private boolean unavailable;

	public LinkPageComponent(BuiltInBookContent.Link link, IBookLinkNavigation navigation)
	{
		super(0, 0, 107, 0, link.label().copy().withStyle(ChatFormatting.UNDERLINE));
		this.link = link;
		this.navigation = navigation;
		setHeight(Math.max(1, RenderHelper.mc().font.wordWrapHeight(getMessage(), getWidth())));
	}

	@Override
	public boolean acceptsInput()
	{
		return true;
	}

	@Override
	public void onClick(double mouseX, double mouseY)
	{
		boolean opened = this.link.chapter() ? this.navigation.openChapter(this.link.target()) : this.navigation.openEntry(this.link.target());
		if (!opened && !this.unavailable)
			Database.LOGGER.warn("Book link destination does not exist: {}", this.link.target());
		this.unavailable = !opened;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		Font font = RenderHelper.mc().font;
		graphics.drawWordWrap(font, getMessage(), getX(), getY(), getWidth(), this.unavailable ? 0xff942b36 : 0xff174f83);
		if (isHovered())
			GuiTooltips.show(graphics, font, Component.literal(this.unavailable ? "Unavailable: " + this.link.target() : this.link.target().toString()),
					mouseX, mouseY);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narration)
	{
		defaultButtonNarrationText(narration);
	}
}
