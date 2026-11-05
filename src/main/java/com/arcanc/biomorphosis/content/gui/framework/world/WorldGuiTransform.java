/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;

public final class WorldGuiTransform
{
	private Vec3 position = Vec3.ZERO;
	private final Quaternionf orientation = new Quaternionf();
	private float scale = 1;
	private long revision;
	private final Quaternionf nextRotation = new Quaternionf();
	private final Quaterniond rotation = new Quaterniond();
	private final Matrix3d axes = new Matrix3d();
	private final Vector3d centre = new Vector3d();

	public long revision()
	{
		return this.revision;
	}

	public Vec3 position()
	{
		return this.position;
	}

	public Quaternionfc orientation()
	{
		return this.orientation;
	}

	public float scale()
	{
		return this.scale;
	}

	public WorldGuiTransform position(Vec3 position)
	{
		if (! Double.isFinite(position.x) || ! Double.isFinite(position.y) || ! Double.isFinite(position.z))
			throw new IllegalArgumentException("Invalid world position");
		if (! this.position.equals(position))
		{
			this.position = position;
			this.revision++;
		}
		return this;
	}

	public WorldGuiTransform orientation(Quaternionfc orientation)
	{
		if (! Float.isFinite(orientation.x()) || ! Float.isFinite(orientation.y()) || ! Float.isFinite(orientation.z()) || ! Float.isFinite(orientation.w()) || orientation.lengthSquared() < 1.0e-10f)
			throw new IllegalArgumentException("Invalid orientation");
		this.nextRotation.set(orientation).
				normalize();
		if (! this.orientation.equals(this.nextRotation))
		{
			this.orientation.set(this.nextRotation);
			this.revision++;
		}
		return this;
	}

	public WorldGuiTransform scale(float scale)
	{
		if (! Float.isFinite(scale) || scale <= 0)
			throw new IllegalArgumentException("Invalid world scale");
		if (this.scale != scale)
		{
			this.scale = scale;
			this.revision++;
		}
		return this;
	}

	public Matrix4f matrix(Vec3 camera, Matrix4f destination)
	{
		return destination.translation((float) (this.position.x - camera.x), (float) (this.position.y - camera.y), (float) (this.position.z - camera.z)).
				rotate(this.orientation).
				scale(this.scale);
	}

	/**
	 * Double precision world bounds; padding is in surface-local blocks.
	 */
	public AABB bounds(AABB local, double padding)
	{
		this.rotation.set(this.orientation).
				normalize();
		this.axes.rotation(this.rotation);
		this.centre.set((local.minX + local.maxX) * 0.5, (local.minY + local.maxY) * 0.5, (local.minZ + local.maxZ) * 0.5).
				rotate(this.rotation).
				mul(this.scale).
				add(this.position.x, this.position.y, this.position.z);
		double hx = ((local.maxX - local.minX) * 0.5 + padding) * this.scale;
		double hy = ((local.maxY - local.minY) * 0.5 + padding) * this.scale;
		double hz = ((local.maxZ - local.minZ) * 0.5 + padding) * this.scale;
		double ex = Math.abs(this.axes.m00()) * hx + Math.abs(this.axes.m10()) * hy + Math.abs(this.axes.m20()) * hz;
		double ey = Math.abs(this.axes.m01()) * hx + Math.abs(this.axes.m11()) * hy + Math.abs(this.axes.m21()) * hz;
		double ez = Math.abs(this.axes.m02()) * hx + Math.abs(this.axes.m12()) * hy + Math.abs(this.axes.m22()) * hz;
		return new AABB(this.centre.x - ex, this.centre.y - ey, this.centre.z - ez, this.centre.x + ex, this.centre.y + ey, this.centre.z + ez);
	}
}
