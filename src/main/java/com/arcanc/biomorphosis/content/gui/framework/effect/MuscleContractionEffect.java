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
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;

public final class MuscleContractionEffect extends GuiEffect
{
	public final AnimatedValue strength = new AnimatedValue(0.2);
	private float attack = 0.055f, hold = 0.015f, recovery = 0.23f, radius = 75;
	private float axisX = 1, axisY = 1;
	private float x, y, targetX, targetY, startX, startY, amount, startAmount;
	private double age;
	private boolean active;

	public MuscleContractionEffect strength(float value)
	{
		this.strength.set(EffectParameters.finite(value));
		return this;
	}

	public MuscleContractionEffect attack(float seconds)
	{
		this.attack = EffectParameters.positive(seconds);
		return this;
	}

	public MuscleContractionEffect recovery(float seconds)
	{
		this.recovery = EffectParameters.positive(seconds);
		return this;
	}

	public MuscleContractionEffect hold(float seconds)
	{
		if (! Float.isFinite(seconds) || seconds < 0)
			throw new IllegalArgumentException("Invalid hold");
		this.hold = seconds;
		return this;
	}

	public MuscleContractionEffect radius(float pixels)
	{
		this.radius = EffectParameters.positive(pixels);
		return this;
	}

	public MuscleContractionEffect axes(float x, float y)
	{
		this.axisX = EffectParameters.finite(x);
		this.axisY = EffectParameters.finite(y);
		return this;
	}

	public void trigger(double localX, double localY)
	{
		this.targetX = EffectParameters.finite((float) localX);
		this.targetY = EffectParameters.finite((float) localY);
		if (! this.active)
		{
			this.x = this.targetX;
			this.y = this.targetY;
		}
		this.startX = this.x;
		this.startY = this.y;
		this.startAmount = this.amount;
		this.age = 0;
		this.active = true;
	}

	public float amount()
	{
		return this.amount;
	}

	@Override
	public boolean animated()
	{
		return this.active;
	}

	@Override
	protected void update(double delta)
	{
		if (! this.active)
			return;
		this.age += delta;
		if (this.age < this.attack)
		{
			float t = (float) Easing.OUT_CUBIC.apply(this.age / this.attack);
			this.amount = this.startAmount + (this.strength.floatValue() - this.startAmount) * t;
			this.x = this.startX + (this.targetX - this.startX) * t;
			this.y = this.startY + (this.targetY - this.startY) * t;
		}
		else
		{
			this.x = this.targetX;
			this.y = this.targetY;
			if (this.age < this.attack + this.hold)
				this.amount = this.strength.floatValue();
			else if (this.age < this.attack + this.hold + this.recovery)
				this.amount = this.strength.floatValue() * (1 - (float) Easing.ELASTIC.apply((this.age - this.attack - this.hold) / this.recovery));
			else
			{
				this.amount = 0;
				this.active = false;
			}
		}
	}

	@Override
	public void apply(EffectParameters parameters)
	{
		if (this.amount != 0)
			parameters.muscle(this.x, this.y, this.amount, this.radius, this.axisX, this.axisY);
	}
}
