/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import java.util.Arrays;

/** Piecewise arc length map through the ordered control points retained by a repair. */
public final class VesselPathRemap
{
	private final double[] source;
	private final double[] target;
	private final int end;

	public VesselPathRemap(VesselPath before, VesselPath after)
	{
		this.source = new double[before.points().size()];
		this.target = new double[this.source.length];
		int count = 1;
		int next = 1;
		for (int i = 1; i < before.points().size() - 1; i++)
			for (int j = next; j < after.points().size() - 1; j++)
				if (before.points().get(i).equals(after.points().get(j)))
				{
					this.source[count] = before.distanceAt(i);
					this.target[count++] = after.distanceAt(j);
					next = j + 1;
					break;
				}
		this.end = count;
		this.source[count] = before.length();
		this.target[count] = after.length();
	}

	public double distance(double distance, boolean forward)
	{
		double physical = physical(distance, this.source[this.end], forward);
		int index = Arrays.binarySearch(this.source, 0, this.end + 1, physical);
		if (index >= 0)
			return physical(this.target[index], this.target[this.end], forward);
		int right = -index - 1;
		int left = right - 1;
		double fraction = (physical - this.source[left]) / (this.source[right] - this.source[left]);
		return physical(this.target[left] + fraction * (this.target[right] - this.target[left]), this.target[this.end], forward);
	}

	public static double physical(double distance, double length, boolean forward)
	{
		return Math.clamp(forward ? distance : length - distance, 0, length);
	}
}
