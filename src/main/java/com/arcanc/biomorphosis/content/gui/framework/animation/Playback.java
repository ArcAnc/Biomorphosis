/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;

public final class Playback
{
	public enum Repeat
	{
		NONE, LOOP, PING_PONG
	}

	private final AnimationController controller;
	private final Animation animation;
	private final Set<AnimatedValue> claimed = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Set<AnimatedValue> disowned = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Set<AnimatedValue> properties = Collections.newSetFromMap(new IdentityHashMap<>());
	private Animation.Track track;
	private double position;
	private int direction = 1;
	private boolean playing = true;
	private boolean finished;
	private Repeat repeat = Repeat.NONE;
	private Runnable completion = () ->
	{
	};

	Playback(AnimationController controller, Animation animation)
	{
		this.controller = controller;
		this.animation = animation;
		animation.collectProperties(properties);
		this.track = animation.instantiate(this);
	}

	void begin()
	{
		this.track.seek(- 1, 0);
	}

	public boolean isPlaying()
	{
		return this.playing && ! this.finished;
	}

	public boolean isFinished()
	{
		return this.finished;
	}

	public double position()
	{
		return this.position;
	}

	public Playback onComplete(Runnable callback)
	{
		this.completion = Objects.requireNonNull(callback);
		return this;
	}

	public Playback repeat(Repeat repeat)
	{
		this.repeat = Objects.requireNonNull(repeat);
		return this;
	}

	public Playback pause()
	{
		this.playing = false;
		return this;
	}

	public Playback resume()
	{
		if (! this.finished)
			this.playing = true;
		return this;
	}

	public Playback stop()
	{
		this.finished = true;
		this.playing = false;
		release();
		return this;
	}

	public Playback reverse()
	{
		this.direction = - this.direction;
		this.finished = false;
		this.playing = true;
		this.controller.attach(this);
		return this;
	}

	public Playback restart()
	{
		release();
		this.disowned.clear();
		this.track = this.animation.instantiate(this);
		this.position = 0;
		this.direction = 1;
		this.finished = false;
		this.playing = true;
		this.controller.attach(this);
		begin();
		return this;
	}

	void advance(double delta)
	{
		if (! isPlaying())
			return;
		double duration = this.animation.duration();
		if (duration == 0)
		{
			finish();
			return;
		}
		int boundaries = 0;
		while (delta > 0 && isPlaying() && boundaries++ < 1024)
		{
			double distance = this.direction > 0 ? duration - this.position : this.position;
			double step = Math.min(distance, delta);
			double next = Math.clamp(this.position + this.direction * step, 0, duration);
			this.track.seek(this.position, next);
			if (! isPlaying())
				return;
			this.position = next;
			delta -= step;
			if (step >= distance)
				if (this.repeat == Repeat.NONE)
					finish();
				else if (this.repeat == Repeat.PING_PONG)
					this.direction = - this.direction;
				else
				{
					this.track.seek(this.position, this.direction > 0 ? 0 : duration);
					this.position = this.direction > 0 ? 0 : duration;
					if (this.direction > 0)
						this.track.seek(- 1, 0);
				}
		}
	}

	private void finish()
	{
		stop();
		this.completion.run();
	}

	boolean isDisowned(AnimatedValue value)
	{
		return this.disowned.contains(value);
	}

	void cancel(AnimatedValue value)
	{
		if (this.properties.contains(value))
			disown(value);
	}

	void disown(AnimatedValue value)
	{
		this.disowned.add(value);
		if (! this.properties.isEmpty() && this.disowned.containsAll(this.properties))
			stop();
	}

	void claimed(AnimatedValue value)
	{
		this.claimed.add(value);
	}

	private void release()
	{
		for (AnimatedValue value : this.claimed)
			value.release(this);
		this.claimed.clear();
	}
}
