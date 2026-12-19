/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.geometry;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public interface ObjectGeometry
{
	AABB bounds();

	/**
	 * Returns the earliest intersection as a fraction of the segment from start to end, or positive infinity.
	 * Starting inside the geometry returns zero.
	 */
	double clip(Vec3 start, Vec3 end);

	/** Conservative by default. Override when the object's exact volume differs from its bounds. */
	default boolean overlapsCapsule(Vec3 from, Vec3 to, double radius)
	{
		return GeometryDistances.segmentToBoxSquared(from, to, bounds()) < radius * radius;
	}
}
