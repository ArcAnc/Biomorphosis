/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.geometry;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

public final class GeometryDistances
{
	private static final double EPSILON = 1.0e-12;

	private GeometryDistances()
	{
	}

	public static double betweenSegmentsSquared(Vec3 a, Vec3 b, Vec3 c, Vec3 d)
	{
		Vec3 first = b.subtract(a);
		Vec3 second = d.subtract(c);
		Vec3 separation = a.subtract(c);
		double aa = first.lengthSqr();
		double bb = first.dot(second);
		double cc = second.lengthSqr();
		double dd = first.dot(separation);
		double ee = second.dot(separation);

		if (aa <= EPSILON && cc <= EPSILON)
			return separation.lengthSqr();
		if (aa <= EPSILON)
			return a.distanceToSqr(c.lerp(d, Mth.clamp(ee / cc, 0, 1)));
		if (cc <= EPSILON)
			return c.distanceToSqr(a.lerp(b, Mth.clamp(-dd / aa, 0, 1)));

		double determinant = aa * cc - bb * bb;
		double s = determinant > EPSILON * aa * cc ? Mth.clamp((bb * ee - cc * dd) / determinant, 0, 1) : 0;
		double t = (bb * s + ee) / cc;
		if (t < 0 || t > 1)
		{
			t = Mth.clamp(t, 0, 1);
			s = Mth.clamp((bb * t - dd) / aa, 0, 1);
		}
		return a.lerp(b, s).distanceToSqr(c.lerp(d, t));
	}

	/** Distance to the closed box over the entire segment, including diagonal corner clearance. */
	public static double segmentToBoxSquared(Vec3 start, Vec3 end, AABB box)
	{
		Vec3 delta = end.subtract(start);
		double[] stops = new double[8];
		stops[1] = 1;
		int size = addStops(stops, 2, start.x, delta.x, box.minX, box.maxX);
		size = addStops(stops, size, start.y, delta.y, box.minY, box.maxY);
		size = addStops(stops, size, start.z, delta.z, box.minZ, box.maxZ);
		Arrays.sort(stops, 0, size);

		double best = Double.POSITIVE_INFINITY;
		for (int index = 1; index < size; index++)
		{
			double lo = stops[index - 1];
			double hi = stops[index];
			Vec3 middle = start.lerp(end, (lo + hi) * 0.5);
			double dx = outside(middle.x, box.minX, box.maxX) ? delta.x : 0;
			double dy = outside(middle.y, box.minY, box.maxY) ? delta.y : 0;
			double dz = outside(middle.z, box.minZ, box.maxZ) ? delta.z : 0;
			double derivative = dx * excess(middle.x, box.minX, box.maxX) +
					dy * excess(middle.y, box.minY, box.maxY) + dz * excess(middle.z, box.minZ, box.maxZ);
			double curvature = dx * dx + dy * dy + dz * dz;
			double t = curvature > 0 ? Mth.clamp((lo + hi) * 0.5 - derivative / curvature, lo, hi) : lo;
			best = Math.min(best, box.distanceToSqr(start.lerp(end, t)));
		}
		return best;
	}

	private static int addStops(double[] stops, int size, double start, double delta, double min, double max)
	{
		if (delta == 0)
			return size;
		double first = (min - start) / delta;
		double second = (max - start) / delta;
		if (first > 0 && first < 1)
			stops[size++] = first;
		if (second > 0 && second < 1)
			stops[size++] = second;
		return size;
	}

	private static boolean outside(double position, double min, double max)
	{
		return position < min || position > max;
	}

	private static double excess(double position, double min, double max)
	{
		return position - Mth.clamp(position, min, max);
	}
}
