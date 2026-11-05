/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.world.surface.SurfaceHit;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class WorldGuiRaycast
{
	private final Quaterniond inverse = new Quaterniond();
	private final Vector3d origin = new Vector3d();
	private final Vector3d direction = new Vector3d();

	@Nullable
	public WorldGuiHit pick(Iterable<WorldGuiInstance> instances, ResourceKey<Level> dimension, Vec3 rayOrigin, Vec3 rayDirection, Vec3 playerEye, double obstacleDistance)
	{
		double length = rayDirection.length();
		if (! Double.isFinite(length) || length < 1.0e-10 || Double.isNaN(obstacleDistance) || obstacleDistance < 0)
			return null;
		double dx = rayDirection.x / length;
		double dy = rayDirection.y / length;
		double dz = rayDirection.z / length;
		WorldGuiInstance nearest = null;
		double bestDistance = obstacleDistance;
		double bestU = 0, bestV = 0;
		for (WorldGuiInstance instance : instances)
		{
			if (! instance.dimension().
					equals(dimension) || ! instance.visible() || ! instance.raycastEnabled())
				continue;
			if (instance.document().
					root().width.get() <= 0 || instance.document().
					root().height.get() <= 0)
				continue;
			WorldGuiTransform pose = instance.transform();
			if (! instance.withinRenderDistance(rayOrigin))
				continue;
			this.inverse.set(pose.orientation()).
					conjugate();
			this.origin.set(rayOrigin.x - pose.position().x, rayOrigin.y - pose.position().y, rayOrigin.z - pose.position().z).
					rotate(this.inverse).
					div(pose.scale());
			this.direction.set(dx, dy, dz).
					rotate(this.inverse).
					div(pose.scale());
			SurfaceHit hit = instance.surface().
					raycast(this.origin, this.direction, instance.twoSidedInteraction());
			if (hit == null || hit.distance() >= bestDistance - 1.0e-7)
				continue;
			double distance = hit.distance();
			double ex = rayOrigin.x + dx * distance - playerEye.x;
			double ey = rayOrigin.y + dy * distance - playerEye.y;
			double ez = rayOrigin.z + dz * distance - playerEye.z;
			if (ex * ex + ey * ey + ez * ez > instance.interactionDistance() * instance.interactionDistance())
				continue;
			nearest = instance;
			bestDistance = distance;
			bestU = hit.u();
			bestV = hit.v();
		}
		return nearest == null ? null : new WorldGuiHit(nearest, bestDistance, bestU, bestV);
	}
}
