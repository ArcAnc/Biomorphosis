/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class Timeline implements Animation
{
	private final List<Animation> children;
	private final boolean parallel;
	private final double duration;

	private Timeline(boolean parallel, Animation... children)
	{
		this.children = List.of(children);
		this.parallel = parallel;
		double length = 0;
		for (Animation child : children)
			length = parallel ? Math.max(length, child.duration()) : length + child.duration();
		this.duration = length;
	}

	public static Timeline sequence(Animation... children)
	{
		return new Timeline(false, children);
	}

	public static Timeline parallel(Animation... children)
	{
		return new Timeline(true, children);
	}

	public Timeline then(Animation next)
	{
		return sequence(this, next);
	}

	public static Animation delay(long milliseconds)
	{
		if (milliseconds < 0)
			throw new IllegalArgumentException("Negative delay");
		return new Animation()
		{
			public double duration()
			{
				return milliseconds / 1000.0;
			}

			public Track instantiate(Playback playback)
			{
				return (previous, current) ->
				{
				};
			}
		};
	}

	public static Animation callback(Runnable callback)
	{
		Objects.requireNonNull(callback);
		return new Animation()
		{
			public double duration()
			{
				return 0;
			}

			public Track instantiate(Playback playback)
			{
				return (previous, current) ->
				{
					if (previous < 0 && current >= 0)
						callback.run();
				};
			}
		};
	}

	@Override
	public double duration()
	{
		return this.duration;
	}

	@Override
	public void collectProperties(Set<AnimatedValue> properties)
	{
		for (Animation child : this.children)
			child.collectProperties(properties);
	}

	@Override
	public Track instantiate(Playback playback)
	{
		Track[] tracks = new Track[this.children.size()];
		double[] offsets = new double[tracks.length];
		double[] lengths = new double[tracks.length];
		double offset = 0;
		for (int i = 0; i < tracks.length; i++)
		{
			Animation child = this.children.get(i);
			tracks[i] = child.instantiate(playback);
			offsets[i] = this.parallel ? 0 : offset;
			lengths[i] = child.duration();
			offset += lengths[i];
		}
		return (previous, current) ->
		{
			boolean forward = current >= previous;
			for (int n = 0; n < tracks.length; n++)
			{
				if (playback.isFinished())
					return;
				int i = forward ? n : tracks.length - 1 - n;
				double from = previous - offsets[i];
				double to = current - offsets[i];
				if (forward ? to >= 0 && from < lengths[i] : from > 0 && to <= lengths[i])
					tracks[i].seek(from < 0 ? - 1 : Math.min(from, lengths[i]), Math.clamp(to, 0, lengths[i]));
			}
		};
	}
}
