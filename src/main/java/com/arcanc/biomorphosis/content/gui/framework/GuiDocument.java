/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework;

import com.arcanc.biomorphosis.content.gui.framework.animation.AnimationController;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiKeyboardTarget;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiTransform;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class GuiDocument implements AutoCloseable
{
	private static long frames, resourceRevision;
	private final List<Runnable> closeActions = new ArrayList<>();
	private final AnimationController animations = new AnimationController();
	private final GuiTransform identity = new GuiTransform();
	private final GuiContainer root;
	private @Nullable GuiElement captured, hovered, focused;
	private int capturedButton;
	private double pointerX = Double.NaN, pointerY = Double.NaN;
	private boolean enabled = true, closed;
	private long frameId;
	private long revision = 1;
	private long hoverVersion;

	public static long resourceRevision()
	{
		return resourceRevision;
	}

	public static void resourcesChanged()
	{
		resourceRevision++;
	}

	public long revision()
	{
		return this.revision;
	}

	public void invalidate()
	{
		this.revision++;
	}

	public GuiDocument(double width, double height)
	{
		this.root = new GuiContainer(width, height);
		this.root.attach(this);
	}

	public GuiContainer root()
	{
		return this.root;
	}

	public AnimationController animations()
	{
		return this.animations;
	}

	public long frameId()
	{
		return this.frameId;
	}

	public boolean enabled()
	{
		return this.enabled && ! this.closed;
	}

	public boolean closed()
	{
		return this.closed;
	}

	public <T extends GuiElement> T add(T element)
	{
		if (this.closed)
			throw new IllegalStateException("GUI document is closed");
		return this.root.add(element);
	}

	public void enabled(boolean enabled)
	{
		if (this.closed)
			throw new IllegalStateException("GUI document is closed");
		if (this.enabled == enabled)
			return;
		this.enabled = enabled;
		invalidate();
		this.animations.resetClock();
		if (! enabled)
		{
			focus(null);
			cancelPointer();
		}
	}

	public double update()
	{
		return update(System.nanoTime());
	}

	public double update(long nowNanos)
	{
		return update(nowNanos, true);
	}

	public double update(long nowNanos, boolean updateVisuals)
	{
		if (! enabled())
			return 0;
		double delta = this.animations.frame(nowNanos);
		updateComponents(delta, updateVisuals);
		return delta;
	}

	public void update(double seconds)
	{
		if (! Double.isFinite(seconds) || seconds < 0)
			throw new IllegalArgumentException("Invalid delta time");
		if (! enabled())
			return;
		double delta = Math.min(seconds, AnimationController.MAX_FRAME_SECONDS);
		this.animations.resetClock();
		this.animations.update(delta);
		updateComponents(delta, true);
	}

	private void updateComponents(double delta, boolean updateVisuals)
	{
		if (! enabled())
			return;
		this.frameId = ++ frames;
		if (updateVisuals)
			updateVisuals(delta);
	}

	public void updateVisuals(double delta)
	{
		if (! Double.isFinite(delta) || delta < 0)
			throw new IllegalArgumentException("Invalid visual delta");
		if (! enabled())
			return;
		this.root.update(Math.min(delta, AnimationController.MAX_FRAME_SECONDS));
		updateTransforms();
	}

	public void updateTransforms()
	{
		if (! this.closed)
		{
			this.root.updateTransform(this.identity);
			validatePointerState();
		}
	}

	public void validatePointerState()
	{
		if (this.focused != null && ! pointerAvailable(this.focused))
			focus(null);
		GuiElement cancelled = this.captured != null && ! pointerAvailable(this.captured) ? this.captured : null;
		GuiElement exited = this.hovered != null && ! pointerAvailable(this.hovered) ? this.hovered : null;
		int button = this.capturedButton;
		if (cancelled != null)
			this.captured = null;
		if (exited != null)
		{
			this.hovered = null;
			this.hoverVersion++;
		}
		if (cancelled != null || exited != null)
			invalidate();
		if (cancelled != null)
			cancelled.pointerCancelled(button);
		if (exited != null)
			exited.hover(false);
	}

	private boolean pointerAvailable(GuiElement element)
	{
		return enabled() && element.attachedTo(this) && element.pointerAvailable();
	}

	@Nullable
	public GuiElement hit(double x, double y)
	{
		return findHit(x, y, false);
	}

	@Nullable
	public GuiElement hoverHit(double x, double y)
	{
		return findHit(x, y, true);
	}

	@Nullable
	private GuiElement findHit(double x, double y, boolean hover)
	{
		if (! enabled() || ! Double.isFinite(x) || ! Double.isFinite(y))
			return null;
		updateTransforms();
		return hover ? this.root.hoverHit(x, y) : this.root.hit(x, y);
	}

	public boolean isMouseOver(double x, double y)
	{
		return hit(x, y) != null;
	}

	public boolean hasPointerCapture(int button)
	{
		return this.captured != null && this.capturedButton == button;
	}

	public double pointerX()
	{
		return this.pointerX;
	}

	public double pointerY()
	{
		return this.pointerY;
	}

	public void mouseMoved(double x, double y)
	{
		this.pointerX = x;
		this.pointerY = y;
		long request = ++ this.hoverVersion;
		GuiElement next = hoverHit(x, y);
		if (request != this.hoverVersion || next == this.hovered)
			return;
		request = exitHover();
		if (request != this.hoverVersion || ! enabled())
			return;
		next = hoverHit(x, y);
		if (request != this.hoverVersion || next == null || ! pointerAvailable(next))
			return;
		this.hovered = next;
		invalidate();
		next.hover(true);
	}

	public void pointerLeft()
	{
		this.pointerX = Double.NaN;
		this.pointerY = Double.NaN;
		exitHover();
	}

	private long exitHover()
	{
		long request = ++ this.hoverVersion;
		GuiElement previous = this.hovered;
		this.hovered = null;
		if (previous != null)
		{
			invalidate();
			previous.hover(false);
		}
		return request;
	}

	public boolean mouseClicked(double x, double y, int button)
	{
		if (this.captured != null)
			updateTransforms();
		if (this.captured != null)
			return button == this.capturedButton;
		GuiElement target = hit(x, y);
		if (button == 0)
			focus(target instanceof GuiKeyboardTarget ? target : null);
		if (target == null || ! target.mousePressed(target.localX(x, y), target.localY(x, y), button))
			return false;
		invalidate();
		if (pointerAvailable(target))
		{
			this.captured = target;
			this.capturedButton = button;
		}
		else
			target.pointerCancelled(button);
		return true;
	}

	public boolean mouseReleased(double x, double y, int button)
	{
		if (button != this.capturedButton)
			return false;
		updateTransforms();
		GuiElement target = this.captured;
		this.captured = null;
		if (target == null || ! enabled() || ! target.attachedTo(this))
			return false;
		invalidate();
		return target.mouseReleased(target.transformInvertible() ? target.localX(x, y) : 0, target.transformInvertible() ? target.localY(x, y) : 0, button);
	}

	public boolean mouseDragged(double x, double y, int button, double dx, double dy)
	{
		updateTransforms();
		GuiElement target = this.captured;
		if (! enabled() || target == null || button != this.capturedButton || ! target.attachedTo(this))
			return false;
		if (! target.transformInvertible())
			return false;
		double lx = target.localX(x, y), ly = target.localY(x, y);
		invalidate();
		return target.mouseDragged(lx, ly, button, lx - target.localX(x - dx, y - dy), ly - target.localY(x - dx, y - dy));
	}

	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		for (GuiElement target = hit(x, y); target != null; target = target.parent())
			if (target.mouseScrolled(target.localX(x, y), target.localY(x, y), horizontal, vertical))
			{
				invalidate();
				mouseMoved(x, y);
				return true;
			}
		return false;
	}

	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		return this.focused instanceof GuiKeyboardTarget target && pointerAvailable(this.focused) &&
				target.keyPressed(key, scanCode, modifiers);
	}

	public boolean charTyped(char character, int modifiers)
	{
		return this.focused instanceof GuiKeyboardTarget target && pointerAvailable(this.focused) &&
				target.charTyped(character, modifiers);
	}

	private void focus(@Nullable GuiElement element)
	{
		if (this.focused == element)
			return;
		GuiElement previous = this.focused;
		this.focused = element;
		if (previous instanceof GuiKeyboardTarget target)
			target.focusChanged(false);
		if (element instanceof GuiKeyboardTarget target)
			target.focusChanged(true);
		invalidate();
	}

	public void cancelPointer()
	{
		GuiElement previous = this.captured;
		this.captured = null;
		if (previous != null)
			previous.pointerCancelled(this.capturedButton);
		pointerLeft();
	}

	public void forget(GuiElement element)
	{
		if (this.captured == element)
		{
			this.captured = null;
			element.pointerCancelled(this.capturedButton);
		}
		if (this.hovered == element)
			pointerLeft();
		if (this.focused == element)
			focus(null);
	}

	public void onClose(Runnable action)
	{
		if (this.closed)
			throw new IllegalStateException("GUI document is closed");
		this.closeActions.add(action);
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		try
		{
			focus(null);
			cancelPointer();
			this.animations.close();
			this.root.close();
		}
		finally
		{
			try
			{
				this.closeActions.forEach(Runnable :: run);
			}
			finally
			{
				this.closeActions.clear();
			}
		}
	}
}
