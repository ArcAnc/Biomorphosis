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
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class PlaneSurface implements GuiSurface
{
	private final SurfaceMesh geometry;

	public PlaneSurface(float width, float height)
	{
		this.geometry = new SurfaceMesh(width, height, GuiMesh.Resolution.SIMPLE);
	}

	@Override
	public SurfaceMesh interactionGeometry()
	{
		return this.geometry;
	}

	@Override
	public Vector3d sample(double u, double v, Vector3d destination)
	{
		return destination.set((u - 0.5) * width(), (0.5 - v) * height(), 0);
	}

	@Override
	@Nullable
	public SurfaceHit raycast(Vector3dc origin, Vector3dc direction, boolean twoSided)
	{
		double distance = rayDistance(origin, direction, twoSided);
		if (! Double.isFinite(distance))
			return null;
		double u = (origin.x() + direction.x() * distance) / width() + 0.5;
		double v = 0.5 - (origin.y() + direction.y() * distance) / height();
		return new SurfaceHit(distance, Math.clamp(u, 0, 1), Math.clamp(v, 0, 1));
	}

	public double rayDistance(Vector3dc origin, Vector3dc direction, boolean twoSided)
	{
		if (Math.abs(direction.z()) < 1.0e-10 || ! twoSided && direction.z() >= 0)
			return Double.POSITIVE_INFINITY;
		double distance = - origin.z() / direction.z();
		if (! Double.isFinite(distance) || distance < 0)
			return Double.POSITIVE_INFINITY;
		double x = origin.x() + direction.x() * distance;
		double y = origin.y() + direction.y() * distance;
		if (! Double.isFinite(x) || ! Double.isFinite(y) || Math.abs(x) > width() / 2.0 + 1.0e-8 || Math.abs(y) > height() / 2.0 + 1.0e-8)
			return Double.POSITIVE_INFINITY;
		return distance;
	}

	@Override
	public boolean equals(@Nullable Object other)
	{
		return other instanceof PlaneSurface plane && width() == plane.width() && height() == plane.height();
	}

	@Override
	public int hashCode()
	{
		return 31 * Float.hashCode(width()) + Float.hashCode(height());
	}

	@Override
	public String toString()
	{
		return "PlaneSurface[width=" + width() + ", height=" + height() + "]";
	}
}
