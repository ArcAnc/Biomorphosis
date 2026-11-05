/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Playback;
import com.arcanc.biomorphosis.content.gui.framework.animation.Timeline;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiElement;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.CurvedSurface;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;


public final class WorldGuiMembrane
{
	public enum State
	{
		CLOSED, OPENING, OPEN, CLOSING
	}

	private final WorldGuiInstance instance;
	private final CurvedSurface surface;
	private final GuiContainer content;
	private final float closedCurvature;
	private final double originalAlpha, openAlpha;
	private @Nullable Playback transition;
	private State state = State.CLOSED;
	private Easing easing = Easing.OUT_CUBIC;
	private long duration = 450, generation;
	private boolean disposed;
	private @Nullable GuiElement openControl;
	private boolean originalControlVisibility;

	public WorldGuiMembrane openControl(GuiElement control)
	{
		if (this.disposed || this.instance.closed() || ! control.attachedTo(this.instance.document()) || control.descendantOf(this.content) || this.content.descendantOf(control))
			throw new IllegalArgumentException("Opening control must belong to the live document in a subtree separate from membrane content");
		if (this.openControl != null)
			this.openControl.visible(this.originalControlVisibility);
		this.openControl = control;
		this.originalControlVisibility = control.visible();
		control.visible(this.state == State.CLOSED);
		this.instance.document().
				cancelPointer();
		return this;
	}

	WorldGuiMembrane(WorldGuiInstance instance, CurvedSurface surface, GuiContainer content)
	{
		this.instance = instance;
		this.surface = surface;
		this.content = content;
		this.closedCurvature = surface.curvature();
		this.originalAlpha = content.alpha.get();
		this.openAlpha = this.originalAlpha > 0 ? Math.min(1, this.originalAlpha) : 1;
		surface.curvatureProperty().
				cancelAnimation();
		content.alpha.cancelAnimation();
		content.alpha.set(0);
		instance.document().
				cancelPointer();
	}

	public State state()
	{
		return this.state;
	}

	public WorldGuiMembrane duration(long milliseconds)
	{
		if (milliseconds <= 0)
			throw new IllegalArgumentException("Positive membrane duration required");
		this.duration = milliseconds;
		return this;
	}

	public WorldGuiMembrane easing(Easing easing)
	{
		this.easing = Objects.requireNonNull(easing);
		return this;
	}

	public void open()
	{
		move(true);
	}

	public void close()
	{
		move(false);
	}

	public void toggle()
	{
		move(this.state == State.CLOSED || this.state == State.CLOSING);
	}

	boolean permitsInteraction()
	{
		return ! this.disposed && (this.state == State.OPEN && this.content.visible() && this.content.alpha.get() > 0 || this.state == State.CLOSED && this.openControl != null && this.openControl.attachedTo(this.instance.document()) && this.openControl.visible() && this.openControl.alpha.get() > 0);
	}

	private void move(boolean opening)
	{
		if (this.disposed || this.instance.closed())
			throw new IllegalStateException("Membrane is disposed");
		if (opening ? this.state == State.OPEN || this.state == State.OPENING : this.state == State.CLOSED || this.state == State.CLOSING)
			return;
		if (this.transition != null)
			this.transition.stop();
		long version = ++ this.generation;
		this.state = opening ? State.OPENING : State.CLOSING;
		if (this.openControl != null)
			this.openControl.visible(false);
		this.instance.document().
				cancelPointer();
		if (this.disposed || version != this.generation)
			return;
		long delay = opening ? this.duration / 4 : 0;
		long fade = opening ? Math.max(1, this.duration - delay) : Math.max(1, this.duration / 2);
		Easing selected = this.easing;
		Easing opacityEasing = t -> Math.clamp(selected.apply(t), 0, 1);
		this.transition = this.instance.document().
				animations().
				play(Timeline.parallel(this.surface.curvatureTo(opening ? 0 : this.closedCurvature, this.duration, this.easing), Timeline.sequence(Timeline.delay(delay), Tween.to(this.content.alpha, opening ? this.openAlpha : 0, fade, opacityEasing)))).
				onComplete(() ->
				{
					if (! this.disposed && version == this.generation)
					{
						this.state = opening ? State.OPEN : State.CLOSED;
						if (this.openControl != null)
							this.openControl.visible(! opening);
						this.transition = null;
					}
				});
	}

	void dispose()
	{
		if (this.disposed)
			return;
		this.disposed = true;
		this.generation++;
		if (this.transition != null)
			this.transition.stop();
		this.transition = null;
		if (! this.instance.closed())
		{
			this.content.alpha.set(this.originalAlpha);
			if (this.openControl != null)
				this.openControl.visible(this.originalControlVisibility);
		}
	}
}
