/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world.surface;

import com.arcanc.biomorphosis.content.gui.framework.animation.AnimatedValue;
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;

import java.util.Objects;


public final class CurvedSurface implements GuiSurface
{
	public enum Axis
	{
		HORIZONTAL, VERTICAL
	}

	public static final float MAX_CURVATURE = (float) Math.PI;
	private final SurfaceMesh geometry;
	private final AnimatedValue curvature = new AnimatedValue(0);

	public CurvedSurface(float width, float height, float curvature)
	{
		this(width, height, GuiMesh.Resolution.MEDIUM, curvature, Axis.HORIZONTAL);
	}

	public CurvedSurface(float width, float height, GuiMesh.Resolution resolution, float curvature, Axis axis)
	{
		this.geometry = new SurfaceMesh(width, height, Objects.requireNonNull(resolution));
		bend(curvature, axis);
	}

	public float curvature()
	{
		return (float) Math.clamp(this.curvature.get(), - MAX_CURVATURE, MAX_CURVATURE);
	}

	public AnimatedValue curvatureProperty()
	{
		return this.curvature;
	}

	public Tween curvatureTo(float radians, long milliseconds, Easing easing)
	{
		checkCurvature(radians);
		return Tween.to(this.curvature, radians, milliseconds, easing);
	}

	public void curvature(float radians)
	{
		bend(radians, axis());
	}

	public Axis axis()
	{
		return this.geometry.vertical() ? Axis.VERTICAL : Axis.HORIZONTAL;
	}

	public void axis(Axis axis)
	{
		this.geometry.bend(curvature(), Objects.requireNonNull(axis) == Axis.VERTICAL);
	}

	private void bend(float radians, Axis axis)
	{
		checkCurvature(radians);
		this.curvature.set(radians);
		this.geometry.bend(radians, Objects.requireNonNull(axis) == Axis.VERTICAL);
	}

	private static void checkCurvature(float radians)
	{
		if (! Float.isFinite(radians) || Math.abs(radians) > MAX_CURVATURE)
			throw new IllegalArgumentException("Curvature must be in [-pi, pi]");
	}

	@Override
	public SurfaceMesh interactionGeometry()
	{
		this.geometry.bend(curvature(), this.geometry.vertical());
		return this.geometry;
	}
}
