/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

import java.util.Objects;
import java.util.Set;

public record Tween(AnimatedValue property, double target, double duration, Easing easing) implements Animation
{
	public Tween
	{
		Objects.requireNonNull(property);
		Objects.requireNonNull(easing);
		if (! Double.isFinite(target) || ! Double.isFinite(duration) || duration <= 0)
			throw new IllegalArgumentException("Finite target and positive duration required");
	}

	public static Tween to(AnimatedValue property, double target, long milliseconds, Easing easing)
	{
		return new Tween(property, target, milliseconds / 1000.0, easing);
	}

	@Override
	public void collectProperties(Set<AnimatedValue> properties)
	{
		properties.add(property);
	}

	@Override
	public Track instantiate(Playback playback)
	{
		return new Track()
		{
			private boolean captured;
			private double start;

			@Override
			public void seek(double previous, double current)
			{
				if (! property().claim(playback))
					return;
				if (! this.captured)
				{
					this.start = property().get();
					this.captured = true;
				}
				double progress = Math.clamp(current / duration, 0, 1);
				property().set(this.start + (target() - this.start) * easing().apply(progress));
			}
		};
	}
}
