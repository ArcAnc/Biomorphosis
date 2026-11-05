/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world.surface;

import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Intersectiond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class SurfaceMesh
{
	private final float width, height;
	private final GuiMesh.Resolution resolution;
	private final double[] positions;
	private final Vector3d a = new Vector3d(), b = new Vector3d(), c = new Vector3d();
	private final Vector3d ab = new Vector3d(), ac = new Vector3d(), cross = new Vector3d(), offset = new Vector3d();
	private AABB bounds = new AABB(0, 0, 0, 0, 0, 0);
	private float curvature;
	private boolean vertical;
	private long revision = 1, evaluatedRevision;

	SurfaceMesh(float width, float height, GuiMesh.Resolution resolution)
	{
		if (! Float.isFinite(width) || ! Float.isFinite(height) || width <= 0 || height <= 0)
			throw new IllegalArgumentException("Positive finite surface dimensions required");
		this.width = width;
		this.height = height;
		this.resolution = resolution;
		this.positions = new double[(resolution.horizontal() + 1) * (resolution.vertical() + 1) * 3];
	}

	void bend(float radians, boolean vertical)
	{
		if (this.curvature == radians && this.vertical == vertical)
			return;
		this.curvature = radians;
		this.vertical = vertical;
		this.revision++;
	}

	public float width()
	{
		return this.width;
	}

	public float height()
	{
		return this.height;
	}

	public GuiMesh.Resolution resolution()
	{
		return this.resolution;
	}

	public float curvature()
	{
		return this.curvature;
	}

	public boolean vertical()
	{
		return this.vertical;
	}

	public long revision()
	{
		return this.revision;
	}

	public int vertexCount()
	{
		return this.positions.length / 3;
	}

	public Vector3d vertex(int index, Vector3d destination)
	{
		evaluate();
		return read(index, destination);
	}

	public AABB bounds()
	{
		evaluate();
		return this.bounds;
	}

	public Vector3d sample(double u, double v, Vector3d destination)
	{
		if (! Double.isFinite(u) || ! Double.isFinite(v) || u < 0 || u > 1 || v < 0 || v > 1)
			throw new IllegalArgumentException("Surface UV must be in [0, 1]");
		evaluate();
		double sx = u * this.resolution.horizontal(), sy = v * this.resolution.vertical();
		int x = Math.min((int) sx, this.resolution.horizontal() - 1), y = Math.min((int) sy, this.resolution.vertical() - 1);
		double fx = sx - x, fy = sy - y;
		int topLeft = y * (this.resolution.horizontal() + 1) + x;
		if (fx + fy <= 1)
		{
			read(topLeft, this.a);
			read(topLeft + this.resolution.horizontal() + 1, this.b);
			read(topLeft + 1, this.c);
			return destination.set(this.a).
					mul(1 - fx - fy).
					fma(fy, this.b).
					fma(fx, this.c);
		}
		read(topLeft + 1, this.a);
		read(topLeft + this.resolution.horizontal() + 1, this.b);
		read(topLeft + this.resolution.horizontal() + 2, this.c);
		return destination.set(this.a).
				mul(1 - fy).
				fma(1 - fx, this.b).
				fma(fx + fy - 1, this.c);
	}

	@Nullable
	public SurfaceHit raycast(Vector3dc origin, Vector3dc direction, boolean twoSided)
	{
		if (! origin.isFinite() || ! direction.isFinite() || direction.lengthSquared() == 0)
			return null;
		evaluate();
		double padding = 1.0e-8 * Math.max(1, Math.max(this.width, this.height));
		if (! Intersectiond.testRayAab(origin.x(), origin.y(), origin.z(), direction.x(), direction.y(), direction.z(), this.bounds.minX - padding, this.bounds.minY - padding, this.bounds.minZ - padding, this.bounds.maxX + padding, this.bounds.maxY + padding, this.bounds.maxZ + padding))
			return null;
		double best = Double.POSITIVE_INFINITY, bestU = 0, bestV = 0;
		double directionLength = direction.length();
		double epsilon = 1.0e-12 * directionLength * this.width * this.height / (this.resolution.horizontal() * this.resolution.vertical());
		double uncertainty = padding * directionLength * Math.max(this.width / this.resolution.horizontal(), this.height / this.resolution.vertical());
		int columns = this.resolution.horizontal() + 1;
		for (int y = 0; y < this.resolution.vertical(); y++)
			for (int x = 0; x < this.resolution.horizontal(); x++)
				for (int triangle = 0; triangle < 2; triangle++)
				{
					int corner = y * columns + x;
					read(corner + triangle, this.a);
					read(corner + columns, this.b);
					read(corner + 1 + triangle * columns, this.c);
					this.b.sub(this.a, this.ab);
					this.c.sub(this.a, this.ac);
					this.cross.set(direction).
							cross(this.ac);
					double determinant = this.ab.dot(this.cross);
					if (twoSided ? Math.abs(determinant) <= epsilon : determinant <= epsilon)
						continue;
					this.offset.set(origin).
							sub(this.a);
					double weightB = this.offset.dot(this.cross) / determinant;
					this.offset.cross(this.ab, this.cross);
					double weightC = direction.dot(this.cross) / determinant;
					double tolerance = uncertainty / Math.abs(determinant);
					if (weightB < - tolerance || weightC < - tolerance || weightB + weightC > 1 + 2 * tolerance)
						continue;
					double distance = this.ac.dot(this.cross) / determinant;
					if (! Double.isFinite(distance) || distance < 0 || distance >= best)
						continue;
					best = distance;
					bestU = (x + (triangle == 0 ? weightC : 1 - weightB)) / this.resolution.horizontal();
					bestV = (y + (triangle == 0 ? weightB : weightB + weightC)) / this.resolution.vertical();
				}
		return Double.isFinite(best) ? new SurfaceHit(best, Math.clamp(bestU, 0, 1), Math.clamp(bestV, 0, 1)) : null;
	}

	private Vector3d read(int index, Vector3d destination)
	{
		return destination.set(this.positions[index * 3], this.positions[index * 3 + 1], this.positions[index * 3 + 2]);
	}

	private void evaluate()
	{
		if (this.evaluatedRevision == this.revision)
			return;
		double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
		double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
		for (int y = 0; y <= this.resolution.vertical(); y++)
			for (int x = 0; x <= this.resolution.horizontal(); x++)
			{
				double px = (x / (double) this.resolution.horizontal() - 0.5) * this.width;
				double py = (0.5 - y / (double) this.resolution.vertical()) * this.height;
				double coordinate = this.vertical ? py : px;
				double angle = coordinate / (this.vertical ? this.height : this.width) * this.curvature;
				double sinc = sinc(angle), halfSinc = sinc(angle * 0.5);
				double pz = coordinate * angle * 0.5 * halfSinc * halfSinc;
				if (this.vertical)
					py *= sinc;
				else
					px *= sinc;
				int index = (y * (this.resolution.horizontal() + 1) + x) * 3;
				this.positions[index] = px;
				this.positions[index + 1] = py;
				this.positions[index + 2] = pz;
				minX = Math.min(minX, px);
				minY = Math.min(minY, py);
				minZ = Math.min(minZ, pz);
				maxX = Math.max(maxX, px);
				maxY = Math.max(maxY, py);
				maxZ = Math.max(maxZ, pz);
			}
		this.bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
		this.evaluatedRevision = this.revision;
	}

	private static double sinc(double angle)
	{
		if (Math.abs(angle) < 1.0e-3)
		{
			double squared = angle * angle;
			return 1 - squared / 6 + squared * squared / 120;
		}
		return Math.sin(angle) / angle;
	}
}
