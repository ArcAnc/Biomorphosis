/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.effect;

import com.arcanc.biomorphosis.content.gui.framework.animation.AnimatedValue;

public final class RippleEffect extends GuiEffect
{
	public final AnimatedValue amplitude = new AnimatedValue(3);
	private final float[] x = new float[4], y = new float[4];
	private final double[] ages = { - 1, - 1, - 1, - 1 };
	private int next;
	private float speed = 110, radius = 160, wavelength = 24, decay = 2.5f;

	public RippleEffect amplitude(float pixels)
	{
		this.amplitude.set(EffectParameters.finite(pixels));
		return this;
	}

	public RippleEffect speed(float pixelsPerSecond)
	{
		this.speed = EffectParameters.positive(pixelsPerSecond);
		return this;
	}

	public RippleEffect radius(float pixels)
	{
		this.radius = EffectParameters.positive(pixels);
		return this;
	}

	public RippleEffect wavelength(float pixels)
	{
		this.wavelength = EffectParameters.positive(pixels);
		return this;
	}

	public RippleEffect decay(float value)
	{
		this.decay = EffectParameters.positive(value);
		return this;
	}

	public void trigger(double localX, double localY)
	{
		this.x[this.next] = EffectParameters.finite((float) localX);
		this.y[this.next] = EffectParameters.finite((float) localY);
		this.ages[this.next] = 0;
		this.next = (this.next + 1) % this.ages.length;
	}

	public int activeCount()
	{
		int count = 0;
		for (double age : this.ages)
			if (age >= 0)
				count++;
		return count;
	}

	@Override
	public boolean animated()
	{
		return activeCount() > 0;
	}

	@Override
	protected void update(double delta)
	{
		double lifetime = (this.radius + this.wavelength * 2) / this.speed;
		for (int i = 0; i < this.ages.length; i++)
			if (this.ages[i] >= 0)
			{
				this.ages[i] += delta;
				if (this.ages[i] > lifetime)
					this.ages[i] = - 1;
			}
	}

	@Override
	public void apply(EffectParameters parameters)
	{
		for (int i = 0; i < this.ages.length; i++)
			if (this.ages[i] >= 0)
				parameters.ripple(this.x[i], this.y[i], (float) this.ages[i], this.amplitude.floatValue(), this.speed, this.radius, this.wavelength, this.decay);
	}
}
