/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import net.minecraft.util.Mth;

/** One reversible animation clock for the local player's manipulator, shared by all visible receptors. */
public final class ReceptorBloom
{
	private static final int DURATION = 7;
	private static final double FULL_DISTANCE = 5;
	private static final double FADE_DISTANCE = 9;
	private int previous;
	private int current;

	public void tick(boolean holdingTool)
	{
		this.previous = this.current;
		this.current = Math.clamp(this.current + (holdingTool ? 1 : -1), 0, DURATION);
	}

	public void clear()
	{
		this.previous = 0;
		this.current = 0;
	}

	public double openness(double distanceSquared, float partialTick)
	{
		if (distanceSquared >= FADE_DISTANCE * FADE_DISTANCE || this.previous == 0 && this.current == 0)
			return 0;
		double progress = Mth.lerp((double)partialTick, this.previous, this.current) / DURATION;
		double open = Mth.smoothstep(Math.clamp(progress, 0, 1));
		return open * rangeFactor(distanceSquared);
	}

	/** Targeting uses the full visible spread immediately, independent of client animation ticks. */
	public static double rangeFactor(double distanceSquared)
	{
		if (distanceSquared >= FADE_DISTANCE * FADE_DISTANCE)
			return 0;
		if (distanceSquared <= FULL_DISTANCE * FULL_DISTANCE)
			return 1;
		return Mth.smoothstep((FADE_DISTANCE - Math.sqrt(distanceSquared)) / (FADE_DISTANCE - FULL_DISTANCE));
	}
}
