/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.AnimationController;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiTransform;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.joml.Matrix4f;

import java.util.Objects;

/**
 * Existing screen-facing API. World hosts use GuiDocument and GuiRenderContext directly.
 */
public final class GuiScene implements Renderable, GuiEventListener, AutoCloseable
{
	private final GuiDocument document;
	private final GuiRenderContext presentation = new GuiRenderContext();
	private final GuiTransform host = new GuiTransform();
	private final boolean ownsDocument;
	private boolean focused, closed;

	public GuiScene(double width, double height)
	{
		this(new GuiDocument(width, height), true);
	}

	/**
	 * Borrow a logical tree; closing this adapter does not dispose that document.
	 */
	public GuiScene(GuiDocument document)
	{
		this(document, false);
	}

	private GuiScene(GuiDocument document, boolean ownsDocument)
	{
		this.document = Objects.requireNonNull(document);
		this.ownsDocument = ownsDocument;
	}

	public GuiDocument document()
	{
		return this.document;
	}

	public GuiContainer root()
	{
		return this.document.root();
	}

	public <T extends GuiElement> T add(T element)
	{
		return this.document.add(element);
	}

	public AnimationController animations()
	{
		return this.document.animations();
	}

	public GuiMeshRenderer renderer()
	{
		return this.presentation.renderer();
	}

	public long frameId()
	{
		return this.document.frameId();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		if (this.closed)
			return;
		this.document.update();
		Matrix4f pose = graphics.pose().
				last().
				pose();
		this.host.set(pose.m00(), pose.m01(), pose.m10(), pose.m11(), pose.m30(), pose.m31());
		mouseMoved(mouseX, mouseY);
		this.presentation.render(this.document, graphics);
	}

	private boolean acceptsInput()
	{
		return ! this.closed && this.document.enabled() && this.host.invertible();
	}

	@Override
	public void mouseMoved(double x, double y)
	{
		if (acceptsInput())
			this.document.mouseMoved(this.host.localX(x, y), this.host.localY(x, y));
		else if (! this.closed)
			this.document.pointerLeft();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		return acceptsInput() && this.document.mouseClicked(this.host.localX(x, y), this.host.localY(x, y), button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return acceptsInput() && this.document.mouseReleased(this.host.localX(x, y), this.host.localY(x, y), button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy)
	{
		if (! acceptsInput())
			return false;
		double lx = this.host.localX(x, y), ly = this.host.localY(x, y);
		return this.document.mouseDragged(lx, ly, button, lx - this.host.localX(x - dx, y - dy), ly - this.host.localY(x - dx, y - dy));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		return acceptsInput() && this.document.mouseScrolled(this.host.localX(x, y), this.host.localY(x, y), horizontal, vertical);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		return acceptsInput() && this.document.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char character, int modifiers)
	{
		return acceptsInput() && this.document.charTyped(character, modifiers);
	}

	@Override
	public boolean isMouseOver(double x, double y)
	{
		return acceptsInput() && this.document.isMouseOver(this.host.localX(x, y), this.host.localY(x, y));
	}

	@Override
	public void setFocused(boolean focused)
	{
		this.focused = focused;
	}

	@Override
	public boolean isFocused()
	{
		return this.focused;
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		this.document.cancelPointer();
		if (this.ownsDocument)
			this.document.close();
		this.presentation.close();
	}
}
