/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

import org.jetbrains.annotations.Nullable;

public final class AnimatedValue
{
	private double value;
	private @Nullable Playback owner;
	private final @Nullable Runnable changed;

	public AnimatedValue(double value)
	{
		this(value, null);
	}

	public AnimatedValue(double value, @Nullable Runnable changed)
	{
		this.changed = changed;
		set(value);
	}

	public double get()
	{
		return this.value;
	}

	public float floatValue()
	{
		return (float) this.value;
	}

	public void set(double value)
	{
		if (! Double.isFinite(value))
			throw new IllegalArgumentException("Property must be finite");
		if (this.value == value)
			return;
		this.value = value;
		if (this.changed != null)
			this.changed.run();
	}

	boolean claim(Playback next)
	{
		if (next.isDisowned(this))
			return false;
		if (this.owner != null && this.owner != next)
			this.owner.disown(this);
		this.owner = next;
		next.claimed(this);
		return true;
	}

	void release(Playback playback)
	{
		if (this.owner == playback)
			this.owner = null;
	}

	public void cancelAnimation()
	{
		if (this.owner != null)
		{
			Playback previous = this.owner;
			previous.disown(this);
			release(previous);
		}
	}
}
