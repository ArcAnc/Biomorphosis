/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.morpher;

import com.arcanc.biomorphosis.content.gui.framework.world.surface.PlaneSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public final class MorpherGuiGeometry
{
	public static final int LOGICAL_WIDTH = 104;
	public static final int LOGICAL_HEIGHT = 40;
	public static final double VIEW_DISTANCE = 64;
	public static final float WIDTH = 1.125f;
	public static final float HEIGHT = WIDTH * LOGICAL_HEIGHT / LOGICAL_WIDTH;
	private static final double BOTTOM_HEIGHT = 0.925;
	private static final double MAX_TILT = Math.toRadians(50);
	private final PlaneSurface plane = new PlaneSurface(WIDTH, HEIGHT);
	private final Quaternionf orientation = new Quaternionf();
	private final Quaterniond inverse = new Quaterniond();
	private final Vector3d origin = new Vector3d();
	private final Vector3d direction = new Vector3d();

	public static Vec3 centre(BlockPos position)
	{
		return Vec3.atLowerCornerOf(position).
				add(0.5, BOTTOM_HEIGHT + HEIGHT / 2.0, 0.5);
	}

	public static boolean inRange(Vec3 playerPosition, BlockPos position)
	{
		return playerPosition.distanceToSqr(centre(position)) <= VIEW_DISTANCE * VIEW_DISTANCE;
	}

	public static boolean canReceive(ResourceKey<Level> viewerDimension, Vec3 playerPosition, ResourceKey<Level> guiDimension, BlockPos position)
	{
		return viewerDimension.equals(guiDimension) && inRange(playerPosition, position);
	}

	public static Quaternionf facing(BlockPos position, Vec3 viewer, Quaternionf destination)
	{
		return facing(centre(position), viewer, destination);
	}

	private static Quaternionf facing(Vec3 centre, Vec3 viewer, Quaternionf destination)
	{
		double dx = viewer.x - centre.x, dy = viewer.y - centre.y, dz = viewer.z - centre.z;
		double pitch = Math.clamp(- Math.atan2(dy, Math.hypot(dx, dz)), - MAX_TILT, MAX_TILT);
		return destination.rotationY((float) Math.atan2(dx, dz)).
				rotateX((float) pitch);
	}

	public double rayDistance(BlockPos position, Vec3 eye, Vec3 look)
	{
		Vec3 centre = centre(position);
		this.inverse.set(facing(centre, eye, this.orientation).normalize()).
				conjugate();
		this.origin.set(eye.x - centre.x, eye.y - centre.y, eye.z - centre.z).
				rotate(this.inverse);
		this.direction.set(look.x, look.y, look.z).
				rotate(this.inverse);
		return this.plane.rayDistance(this.origin, this.direction, true);
	}
}
