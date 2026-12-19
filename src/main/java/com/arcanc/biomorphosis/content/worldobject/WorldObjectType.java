/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.mojang.serialization.MapCodec;

/** Both codecs must preserve the object's UUID, type, bounds and raytrace geometry. */
public record WorldObjectType<T extends WorldObject>(MapCodec<T> storageCodec, MapCodec<T> viewCodec)
{
	public WorldObjectType(MapCodec<T> codec)
	{
		this(codec, codec);
	}
}
