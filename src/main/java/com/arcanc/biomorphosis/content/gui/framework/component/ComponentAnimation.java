/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.animation.*;

import java.util.ArrayList;
import java.util.List;

public final class ComponentAnimation
{
	private final GuiElement element;
	private final List<AnimatedValue> properties = new ArrayList<>();
	private final List<Double> targets = new ArrayList<>();
	private long milliseconds = 350;
	private Easing easing = Easing.OUT_CUBIC;

	ComponentAnimation(GuiElement element)
	{
		this.element = element;
	}

	public ComponentAnimation value(AnimatedValue property, double target)
	{
		int existing = this.properties.indexOf(property);
		if (existing >= 0)
			this.targets.set(existing, target);
		else
		{
			this.properties.add(property);
			this.targets.add(target);
		}
		return this;
	}

	public ComponentAnimation moveTo(double x, double y)
	{
		return value(this.element.x, x).value(this.element.y, y);
	}

	public ComponentAnimation sizeTo(double w, double h)
	{
		return value(this.element.width, w).value(this.element.height, h);
	}

	public ComponentAnimation scaleTo(double scale)
	{
		return scaleTo(scale, scale);
	}

	public ComponentAnimation scaleTo(double x, double y)
	{
		return value(this.element.scaleX, x).value(this.element.scaleY, y);
	}

	public ComponentAnimation rotateTo(double radians)
	{
		return value(this.element.rotation, radians);
	}

	public ComponentAnimation fadeTo(double alpha)
	{
		return value(this.element.alpha, alpha);
	}

	public ComponentAnimation duration(long milliseconds)
	{
		this.milliseconds = milliseconds;
		return this;
	}

	public ComponentAnimation easing(Easing easing)
	{
		this.easing = easing;
		return this;
	}

	public Animation build()
	{
		Animation[] tweens = new Animation[this.properties.size()];
		for (int i = 0; i < tweens.length; i++)
			tweens[i] = Tween.to(this.properties.get(i), this.targets.get(i), this.milliseconds, this.easing);
		return Timeline.parallel(tweens);
	}

	public Playback play()
	{
		return this.element.document().
				animations().
				play(build());
	}
}
