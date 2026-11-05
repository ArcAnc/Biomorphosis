/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

import java.util.ArrayList;
import java.util.List;

public final class AnimationController implements AutoCloseable
{
	public static final double MAX_FRAME_SECONDS = 0.1;
	private final List<Playback> active = new ArrayList<>();
	private long previousNanos;
	private boolean hasPrevious;
	private boolean closed;

	public Playback play(Animation animation)
	{
		Playback playback = new Playback(this, animation);
		attach(playback);
		playback.begin();
		return playback;
	}

	void attach(Playback playback)
	{
		if (this.closed)
			throw new IllegalStateException("Animation controller is closed");
		if (! this.active.contains(playback))
			this.active.add(playback);
	}

	public double frame()
	{
		return frame(System.nanoTime());
	}

	/**
	 * Rebase a suspended or externally stepped host without changing playback state.
	 */
	public void resetClock()
	{
		this.hasPrevious = false;
	}

	public double frame(long nowNanos)
	{
		double delta = this.hasPrevious ? Math.clamp((nowNanos - this.previousNanos) * 1.0e-9, 0, MAX_FRAME_SECONDS) : 0;
		this.previousNanos = nowNanos;
		this.hasPrevious = true;
		update(delta);
		return delta;
	}

	public void update(double seconds)
	{
		if (this.closed)
			return;
		if (! Double.isFinite(seconds) || seconds < 0)
			throw new IllegalArgumentException("Invalid delta time");
		double delta = Math.min(seconds, MAX_FRAME_SECONDS);
		int count = this.active.size();
		for (int i = 0; i < count && ! this.closed; i++)
			this.active.get(i).
					advance(delta);
		this.active.removeIf(Playback :: isFinished);
	}

	public int activeCount()
	{
		return this.active.size();
	}

	public void cancel(AnimatedValue... properties)
	{
		for (Playback playback : this.active)
			for (AnimatedValue property : properties)
				playback.cancel(property);
	}

	@Override
	public void close()
	{
		for (Playback playback : this.active)
			playback.stop();
		this.active.clear();
		this.closed = true;
	}
}
