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

import java.util.ArrayList;
import java.util.List;

public final class Geometries
{
	private static final double MISS = Double.POSITIVE_INFINITY;
	private static final double POINT_TOLERANCE = 1.0e-6;
	private static final int MAX_PARTS = 256;

	private Geometries()
	{
	}

	public record Point(Vec3 position) implements ObjectGeometry
	{
		public Point
		{
			validate(position);
		}

		@Override
		public AABB bounds()
		{
			return new AABB(this.position, this.position).inflate(POINT_TOLERANCE);
		}

		@Override
		public double clip(Vec3 start, Vec3 end)
		{
			return sphereHit(this.position, POINT_TOLERANCE, start, end.subtract(start));
		}

		@Override
		public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
		{
			return Geometries.overlaps(this.position, this.position, POINT_TOLERANCE, from, to, radius);
		}
	}

	public record Segment(Vec3 from, Vec3 to) implements ObjectGeometry
	{
		public Segment
		{
			validate(from);
			validate(to);
		}

		@Override
		public AABB bounds()
		{
			return new AABB(this.from, this.to).inflate(POINT_TOLERANCE);
		}

		@Override
		public double clip(Vec3 start, Vec3 end)
		{
			return capsuleHit(this.from, this.to, POINT_TOLERANCE, start, end);
		}

		@Override
		public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
		{
			return Geometries.overlaps(this.from, this.to, POINT_TOLERANCE, from, to, radius);
		}
	}

	public record Sphere(Vec3 center, double radius) implements ObjectGeometry
	{
		public Sphere
		{
			validate(center);
			validateRadius(radius);
		}

		@Override
		public AABB bounds()
		{
			return new AABB(this.center, this.center).inflate(this.radius);
		}

		@Override
		public double clip(Vec3 start, Vec3 end)
		{
			return sphereHit(this.center, this.radius, start, end.subtract(start));
		}

		@Override
		public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
		{
			return Geometries.overlaps(this.center, this.center, this.radius, from, to, radius);
		}
	}

	public record Capsule(Vec3 from, Vec3 to, double radius) implements ObjectGeometry
	{
		public Capsule
		{
			validate(from);
			validate(to);
			validateRadius(radius);
		}

		@Override
		public AABB bounds()
		{
			return new AABB(this.from, this.to).inflate(this.radius);
		}

		@Override
		public double clip(Vec3 start, Vec3 end)
		{
			return capsuleHit(this.from, this.to, this.radius, start, end);
		}

		@Override
		public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
		{
			return Geometries.overlaps(this.from, this.to, this.radius, from, to, radius);
		}
	}

	/** A polyline with a circular cross section and round joins. */
	public static Compound polyline(List<Vec3> points, double radius)
	{
		if (points.size() < 2 || points.size() > MAX_PARTS + 1)
			throw new IllegalArgumentException("Polyline vertex count out of range");
		List<ObjectGeometry> segments = new ArrayList<>(points.size() - 1);
		Vec3 previous = points.getFirst();
		for (Vec3 next : points.subList(1, points.size()))
		{
			segments.add(new Capsule(previous, next, radius));
			previous = next;
		}
		return new Compound(segments);
	}

	public static final class Compound implements ObjectGeometry
	{
		private final List<ObjectGeometry> parts;
		private final AABB bounds;

		public Compound(List<? extends ObjectGeometry> parts)
		{
			if (parts.isEmpty() || parts.size() > MAX_PARTS)
				throw new IllegalArgumentException("Compound geometry part count out of range");
			this.parts = List.copyOf(parts);
			AABB bounds = this.parts.getFirst().bounds();
			for (ObjectGeometry part : this.parts)
				bounds = bounds.minmax(part.bounds());
			this.bounds = bounds;
		}

		@Override
		public AABB bounds()
		{
			return this.bounds;
		}

		@Override
		public double clip(Vec3 start, Vec3 end)
		{
			double best = MISS;
			for (ObjectGeometry part : this.parts)
				best = Math.min(best, part.clip(start, end));
			return best;
		}
		@Override
		public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
		{
			if (!ObjectGeometry.super.overlapsCapsule(from, to, radius))
				return false;
			for (ObjectGeometry part : this.parts)
				if (part.overlapsCapsule(from, to, radius))
					return true;
			return false;
		}

	}

	private static boolean overlaps(Vec3 a, Vec3 b, double firstRadius, Vec3 c, Vec3 d, double secondRadius)
	{
		double clearance = firstRadius + secondRadius;
		return GeometryDistances.betweenSegmentsSquared(a, b, c, d) < clearance * clearance - 1.0e-10;
	}

	private static double capsuleHit(Vec3 a, Vec3 b, double radius, Vec3 start, Vec3 end)
	{
		Vec3 delta = end.subtract(start);
		Vec3 axis = b.subtract(a);
		double lengthSquared = axis.lengthSqr();
		if (lengthSquared == 0)
			return sphereHit(a, radius, start, delta);

		Vec3 offset = start.subtract(a);
		double alongStart = offset.dot(axis) / lengthSquared;
		if (offset.subtract(axis.scale(Mth.clamp(alongStart, 0, 1))).lengthSqr() <= radius * radius)
			return 0;
		double alongDelta = delta.dot(axis) / lengthSquared;
		Vec3 radialStart = offset.subtract(axis.scale(alongStart));
		Vec3 radialDelta = delta.subtract(axis.scale(alongDelta));
		double cylinderHit = boundaryHit(radialStart, radialDelta, radius);
		double alongHit = alongStart + cylinderHit * alongDelta;
		if (alongHit < 0 || alongHit > 1)
			cylinderHit = MISS;

		return Math.min(cylinderHit, Math.min(sphereHit(a, radius, start, delta), sphereHit(b, radius, start, delta)));
	}

	private static double sphereHit(Vec3 center, double radius, Vec3 start, Vec3 delta)
	{
		Vec3 offset = start.subtract(center);
		if (offset.lengthSqr() <= radius * radius)
			return 0;
		return boundaryHit(offset, delta, radius);
	}

	private static double boundaryHit(Vec3 offset, Vec3 delta, double radius)
	{
		double a = delta.lengthSqr();
		if (a == 0)
			return MISS;
		double b = offset.dot(delta);
		double c = offset.lengthSqr() - radius * radius;
		double discriminant = b * b - a * c;
		if (discriminant < 0)
			return MISS;
		double fraction = (-b - Math.sqrt(discriminant)) / a;
		return fraction >= 0 && fraction <= 1 ? fraction : MISS;
	}

	private static void validate(Vec3 position)
	{
		if (!Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z))
			throw new IllegalArgumentException("Geometry coordinates must be finite");
	}

	private static void validateRadius(double radius)
	{
		if (!Double.isFinite(radius) || radius <= 0)
			throw new IllegalArgumentException("Geometry radius must be finite and positive");
	}
}
