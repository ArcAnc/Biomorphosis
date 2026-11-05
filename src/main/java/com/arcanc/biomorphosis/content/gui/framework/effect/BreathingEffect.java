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

public final class BreathingEffect extends GuiEffect
{
	public final AnimatedValue amplitude = new AnimatedValue(0.015);
	private double phase;
	private float period = 3.5f;
	private float spatialPhase = 1.2f;

	public BreathingEffect period(float seconds)
	{
		this.period = EffectParameters.positive(seconds);
		return this;
	}

	public BreathingEffect amplitude(float fraction)
	{
		this.amplitude.set(EffectParameters.finite(fraction));
		return this;
	}

	public BreathingEffect phase(float radians)
	{
		this.phase = EffectParameters.finite(radians);
		return this;
	}

	public BreathingEffect spatialPhase(float value)
	{
		this.spatialPhase = EffectParameters.finite(value);
		return this;
	}

	@Override
	protected void update(double delta)
	{
		this.phase = (this.phase + delta * Math.PI * 2 / this.period) % (Math.PI * 2);
	}

	@Override
	public boolean animated()
	{
		return this.amplitude.get() != 0;
	}

	@Override
	public void apply(EffectParameters parameters)
	{
		if (this.amplitude.get() != 0)
			parameters.breathing(this.amplitude.floatValue(), (float) this.phase, this.spatialPhase);
	}
}
