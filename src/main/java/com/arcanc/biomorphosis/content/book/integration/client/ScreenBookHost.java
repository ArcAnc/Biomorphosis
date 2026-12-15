/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.integration.client;

import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.book.api.presentation.BookPresentationContext;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookHost;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookPresentation;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiScene;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

public class ScreenBookHost extends Screen implements IBookHost
{
	private static final int MIN_WIDTH = 280, MAX_WIDTH = 660;
	private static final int MIN_HEIGHT = 180, MAX_HEIGHT = 440;
	private static final int MARGIN = 12;

	private final GuiDocument document;
	private final GuiScene scene;
	private final IBookPresentation presentation;
	private boolean closing, readyToClose;
	private float scale = 1;

	public ScreenBookHost(IBookSession session, IBookPresentation presentation)
	{
		super(session.book().title());
		this.presentation = presentation;
		try
		{
			this.document = presentation.create(session, new BookPresentationContext(MIN_WIDTH, MIN_HEIGHT, true));
			this.document.onClose(session :: close);
			this.scene = new GuiScene(this.document);
		}
		catch (RuntimeException | Error failure)
		{
			session.close();
			throw failure;
		}
	}

	@Override
	public GuiDocument document()
	{
		return this.document;
	}

	@Override
	protected void init()
	{
		int availableWidth = Math.max(1, this.width - 2 * MARGIN);
		int availableHeight = Math.max(1, this.height - 2 * MARGIN);
		int logicalWidth = Math.clamp(availableWidth, MIN_WIDTH, MAX_WIDTH);
		int logicalHeight = Math.clamp(availableHeight, MIN_HEIGHT, MAX_HEIGHT);
		this.scale = Math.min((float) availableWidth / logicalWidth, (float) availableHeight / logicalHeight);
		this.document.root().width.set(logicalWidth);
		this.document.root().height.set(logicalHeight);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		int shade = (int) Math.round(110 * this.document.root().alpha.get());
		graphics.fillGradient(0, 0, this.width, this.height, shade << 24, (shade * 3 / 4) << 24);
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(
					(this.width - this.document.root().width.get() * this.scale) / 2,
					(this.height - this.document.root().height.get() * this.scale) / 2, 0);
			graphics.pose().scale(this.scale, this.scale, 1);
			this.scene.render(graphics, this.closing ? -10000 : mouseX, this.closing ? -10000 : mouseY, partialTick);
		}
		finally
		{
			graphics.pose().popPose();
		}
		if (this.readyToClose || this.closing && !this.document.enabled())
			close();
	}

	@Override
	public void mouseMoved(double x, double y)
	{
		if (!this.closing)
			this.scene.mouseMoved(x, y);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		return this.closing || this.scene.mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return this.closing || this.scene.mouseReleased(x, y, button) || super.mouseReleased(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy)
	{
		return this.closing || this.scene.mouseDragged(x, y, button, dx, dy) || super.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		return this.closing || this.scene.mouseScrolled(x, y, horizontal, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		return this.closing || this.scene.keyPressed(key, scanCode, modifiers) || super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char character, int modifiers)
	{
		return this.closing || this.scene.charTyped(character, modifiers) || super.charTyped(character, modifiers);
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}

	@Override
	public void onClose()
	{
		if (this.closing)
			return;
		if (this.document.closed() || !this.document.enabled())
		{
			close();
			return;
		}
		this.closing = true;
		this.document.cancelPointer();
		this.presentation.closing(this.document, () -> this.readyToClose = true);
		if (this.readyToClose)
			close();
	}

	@Override
	public void removed()
	{
		try
		{
			this.scene.close();
		}
		finally
		{
			this.document.close();
		}
	}

	@Override
	public void close()
	{
		if (this.minecraft != null && this.minecraft.screen == this)
			this.minecraft.setScreen(null);
		else
			removed();
	}
}
