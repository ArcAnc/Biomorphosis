/**
 * @author ArcAnc
 * Created at: 03.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathType;

public record SquadPathCosts(float water, float waterBorder)
{
	private static final float WATER_COST = 16.0f;
	private static final float WATER_BORDER_COST = 1.0f;

	public static SquadPathCosts preferLand(Mob mob)
	{
		float water = mob.getPathfindingMalus(PathType.WATER);
		float waterBorder = mob.getPathfindingMalus(PathType.WATER_BORDER);
		if (water >= 0)
			mob.setPathfindingMalus(PathType.WATER, Math.max(water, WATER_COST));
		if (waterBorder >= 0)
			mob.setPathfindingMalus(PathType.WATER_BORDER, Math.min(waterBorder, WATER_BORDER_COST));
		return new SquadPathCosts(water, waterBorder);
	}

	public void restore(Mob mob)
	{
		mob.setPathfindingMalus(PathType.WATER, this.water);
		mob.setPathfindingMalus(PathType.WATER_BORDER, this.waterBorder);
	}
}
