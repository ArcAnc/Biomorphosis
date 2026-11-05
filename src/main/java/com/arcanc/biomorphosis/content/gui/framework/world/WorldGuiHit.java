/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

public record WorldGuiHit(WorldGuiInstance instance, double distance, double u, double v)
{
	public double guiX()
	{
		double width = this.instance.document().
				root().width.get();
		return Math.min(Math.nextDown(width), this.u * width);
	}

	public double guiY()
	{
		double height = this.instance.document().
				root().height.get();
		return Math.min(Math.nextDown(height), this.v * height);
	}
}
