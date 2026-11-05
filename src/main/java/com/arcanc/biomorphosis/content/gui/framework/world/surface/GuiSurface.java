/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world.surface;

import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public interface GuiSurface
{
	SurfaceMesh interactionGeometry();

	default SurfaceMesh visualGeometry()
	{
		return interactionGeometry();
	}

	default float width()
	{
		return interactionGeometry().width();
	}

	default float height()
	{
		return interactionGeometry().height();
	}

	default Vector3d sample(double u, double v, Vector3d destination)
	{
		return interactionGeometry().sample(u, v, destination);
	}

	@Nullable
	default SurfaceHit raycast(Vector3dc origin, Vector3dc direction, boolean twoSided)
	{
		return interactionGeometry().raycast(origin, direction, twoSided);
	}

	default AABB bounds()
	{
		return interactionGeometry().bounds();
	}
}
