/**
 * @author ArcAnc
 * Created at: 27.09.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.sky;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record CubemapDefinition(ResourceLocation positiveX,
                                ResourceLocation negativeX,
                                ResourceLocation positiveY,
                                ResourceLocation negativeY,
                                ResourceLocation positiveZ,
                                ResourceLocation negativeZ)
{
	public List<ResourceLocation> faces()
	{
		return List.of(positiveX, negativeX, positiveY, negativeY, positiveZ, negativeZ);
	}
	
	public static CubemapDefinition fromDirectory(ResourceLocation directory)
	{
		return new CubemapDefinition(
				face(directory, "positive_x"),
				face(directory, "negative_x"),
				face(directory, "positive_y"),
				face(directory, "negative_y"),
				face(directory, "positive_z"),
				face(directory, "negative_z"));
	}

	private static ResourceLocation face(ResourceLocation directory, String face)
	{
		return directory.withSuffix("/" + face + ".png").withPrefix("textures/");
	}
}
