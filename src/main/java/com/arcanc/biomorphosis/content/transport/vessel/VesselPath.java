/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class VesselPath implements ObjectGeometry
{
	public static final int MAX_POINTS = 257;
	public static final double MAX_LENGTH = 16;
	public static final Codec<VesselPath> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Vec3.CODEC.sizeLimitedListOf(MAX_POINTS).fieldOf("points").forGetter(VesselPath :: points),
			Codec.doubleRange(0.025, 0.06).fieldOf("radius").forGetter(VesselPath :: radius)).
			apply(instance, VesselPath :: new));

	private final List<Vec3> points;
	private final double radius;
	private final double[] distances;
	private final SpatialAttachment.Frame[] frames;
	private final Geometries.Compound geometry;

	public VesselPath(List<Vec3> points, double radius)
	{
		if (points.size() < 2 || points.size() > MAX_POINTS || !(radius >= 0.025 && radius <= 0.06))
			throw new IllegalArgumentException("Invalid vessel dimensions");
		this.points = List.copyOf(points);
		this.radius = radius;
		this.distances = new double[this.points.size()];
		for (int index = 1; index < this.points.size(); index++)
		{
			double distance = this.points.get(index - 1).distanceTo(this.points.get(index));
			if (!(distance > 0) || !Double.isFinite(distance))
				throw new IllegalArgumentException("Invalid vessel segment");
			this.distances[index] = this.distances[index - 1] + distance;
		}
		if (length() > MAX_LENGTH)
			throw new IllegalArgumentException("Vessel length exceeds " + MAX_LENGTH);
		this.geometry = Geometries.polyline(this.points, this.radius);
		this.frames = new SpatialAttachment.Frame[this.points.size()];
		Vec3 incoming = segment(1);
		this.frames[0] = SpatialAttachment.Frame.oriented(this.points.getFirst(), incoming, 0);
		for (int index = 1; index < this.points.size(); index++)
		{
			Vec3 outgoing = index + 1 < this.points.size() ? segment(index + 1) : incoming;
			Vec3 joint = incoming.add(outgoing);
			this.frames[index] = this.frames[index - 1].transport(this.points.get(index),
					joint.lengthSqr() < 1e-8 ? outgoing : joint);
			incoming = outgoing;
		}
	}

	private Vec3 segment(int end)
	{
		Vec3 direction = this.points.get(end).subtract(this.points.get(end - 1));
		return direction.scale(1 / direction.length());
	}

	public SpatialAttachment.Frame frame(int vertex)
	{
		return this.frames[vertex];
	}

	public List<Vec3> points()
	{
		return this.points;
	}

	public double radius()
	{
		return this.radius;
	}

	public double length()
	{
		return this.distances[this.distances.length - 1];
	}

	public double distanceAt(Vec3 point)
	{
		double best = Double.POSITIVE_INFINITY;
		double distance = 0;
		for (int index = 1; index < this.points.size(); index++)
		{
			Vec3 from = this.points.get(index - 1);
			Vec3 delta = this.points.get(index).subtract(from);
			double t = Math.clamp(point.subtract(from).dot(delta) / delta.lengthSqr(), 0, 1);
			double error = from.add(delta.scale(t)).distanceToSqr(point);
			if (error < best)
			{
				best = error;
				distance = this.distances[index - 1] + (this.distances[index] - this.distances[index - 1]) * t;
			}
		}
		return distance;
	}

	/** Returns the distance of a path vertex from the start of the path. */
	public double distanceAt(int vertex)
	{
		return this.distances[vertex];
	}

	public Optional<SpatialAttachment.Frame> along(double distance, double roll)
	{
		if (!(distance >= 0 && distance <= length()) || !Double.isFinite(roll))
			return Optional.empty();
		int found = Arrays.binarySearch(this.distances, Math.max(0, distance));
		if (found >= 0)
			return Optional.of(this.frames[found].rolled(roll));
		int end = -found - 1;
		SpatialAttachment.Frame first = this.frames[end - 1];
		SpatialAttachment.Frame second = this.frames[end];
		double amount = fraction(distance, end);
		Vec3 tangent = first.forward().lerp(second.forward(), amount);
		if (first.forward().dot(second.forward()) < -0.99999999)
			tangent = first.forward().scale(Math.cos(Math.PI * amount)).
					add(first.up().cross(first.forward()).scale(Math.sin(Math.PI * amount)));
		return Optional.of(first.transport(first.position().lerp(second.position(), amount), tangent).rolled(roll));
	}

	private double fraction(double distance, int end)
	{
		return (distance - this.distances[end - 1]) / (this.distances[end] - this.distances[end - 1]);
	}

	public Vec3 position(double distance)
	{
		if (!(distance >= 0 && distance <= length()))
			throw new IllegalArgumentException("Position outside vessel");
		int found = Arrays.binarySearch(this.distances, Math.max(0, distance));
		if (found >= 0)
			return this.points.get(found);
		int end = -found - 1;
		return this.points.get(end - 1).lerp(this.points.get(end), fraction(distance, end));
	}

	/** Samples a swept interval, keeping every crossed corner within the point budget. */
	public Sweep sweep(double from, double to, int limit)
	{
		if (limit < 2 || !(from >= 0 && from <= length()) || !(to >= 0 && to <= length()))
			throw new IllegalArgumentException("Invalid sweep interval");
		List<Vec3> vertices = new ArrayList<>();
		vertices.add(position(from));
		if (from == to)
			return new Sweep(from, List.copyOf(vertices));
		int found = Arrays.binarySearch(this.distances, from);
		int direction = from < to ? 1 : -1;
		int index = found >= 0 ? found + direction : direction > 0 ? -found - 1 : -found - 2;
		while (index >= 0 && index < this.points.size() && direction * (to - this.distances[index]) > 0)
		{
			vertices.add(this.points.get(index));
			if (vertices.size() == limit)
				return new Sweep(this.distances[index], List.copyOf(vertices));
			index += direction;
		}
		vertices.add(position(to));
		return new Sweep(to, List.copyOf(vertices));
	}

	public record Sweep(double distance, List<Vec3> points)
	{
	}

	@Override
	public AABB bounds()
	{
		return this.geometry.bounds();
	}

	@Override
	public double clip(Vec3 start, Vec3 end)
	{
		return this.geometry.clip(start, end);
	}

	@Override
	public boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
	{
		return this.geometry.overlapsCapsule(from, to, radius);
	}
}
