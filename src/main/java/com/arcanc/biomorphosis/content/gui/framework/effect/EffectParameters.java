/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.effect;

import java.util.Arrays;

public final class EffectParameters
{
	public static final int MAX_BREATHING = 4, MAX_MUSCLES = 4, MAX_RIPPLES = 8;
	private final float[] breathing = new float[MAX_BREATHING * 4];
	private final float[] muscles = new float[MAX_MUSCLES * 8];
	private final float[] ripples = new float[MAX_RIPPLES * 8];
	private final float[] custom = new float[8 * 4];
	private int breathingCount, muscleCount, rippleCount;
	private boolean customDeformation;

	public void clear()
	{
		this.breathingCount = this.muscleCount = this.rippleCount = 0;
		this.customDeformation = false;
		Arrays.fill(this.breathing, 0);
		Arrays.fill(this.muscles, 0);
		Arrays.fill(this.ripples, 0);
		Arrays.fill(this.custom, 0);
	}

	public boolean deformed()
	{
		return this.customDeformation || this.breathingCount + this.muscleCount + this.rippleCount > 0;
	}

	public void requireDeformation()
	{
		this.customDeformation = true;
	}

	public int breathingCount()
	{
		return this.breathingCount;
	}

	public int muscleCount()
	{
		return this.muscleCount;
	}

	public int rippleCount()
	{
		return this.rippleCount;
	}

	public float[] breathing()
	{
		return this.breathing;
	}

	public float[] muscles()
	{
		return this.muscles;
	}

	public float[] ripples()
	{
		return this.ripples;
	}

	public float[] custom()
	{
		return this.custom;
	}

	public void custom(int slot, float x, float y, float z, float w)
	{
		if (slot < 0 || slot >= 8)
			throw new IllegalArgumentException("Custom slot must be in [0, 7]");
		int i = slot * 4;
		this.custom[i] = finite(x);
		this.custom[i + 1] = finite(y);
		this.custom[i + 2] = finite(z);
		this.custom[i + 3] = finite(w);
	}

	public void breathing(float amplitude, float phase, float spatialPhase)
	{
		if (this.breathingCount == MAX_BREATHING)
			throw new IllegalStateException("At most 4 breathing effects per surface");
		int i = this.breathingCount++ * 4;
		this.breathing[i] = amplitude;
		this.breathing[i + 1] = phase;
		this.breathing[i + 2] = spatialPhase;
	}

	public void muscle(float x, float y, float amount, float radius, float axisX, float axisY)
	{
		if (this.muscleCount == MAX_MUSCLES)
			throw new IllegalStateException("At most 4 muscle effects per surface");
		int i = this.muscleCount++ * 8;
		this.muscles[i] = x;
		this.muscles[i + 1] = y;
		this.muscles[i + 2] = amount;
		this.muscles[i + 3] = radius;
		this.muscles[i + 4] = axisX;
		this.muscles[i + 5] = axisY;
	}

	public void ripple(float x, float y, float age, float amplitude, float speed, float radius, float wavelength, float decay)
	{
		if (this.rippleCount == MAX_RIPPLES)
			throw new IllegalStateException("At most 8 simultaneous ripples per surface");
		int i = this.rippleCount++ * 8;
		this.ripples[i] = x;
		this.ripples[i + 1] = y;
		this.ripples[i + 2] = age;
		this.ripples[i + 3] = amplitude;
		this.ripples[i + 4] = speed;
		this.ripples[i + 5] = radius;
		this.ripples[i + 6] = wavelength;
		this.ripples[i + 7] = decay;
	}

	static float positive(float value)
	{
		if (! Float.isFinite(value) || value <= 0)
			throw new IllegalArgumentException("Positive finite parameter required");
		return value;
	}

	static float finite(float value)
	{
		if (! Float.isFinite(value))
			throw new IllegalArgumentException("Finite parameter required");
		return value;
	}
}
