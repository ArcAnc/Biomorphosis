/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Predicate;

/** Codecs and default physical properties for a registered resource. */
public record TransportResourceType<R extends TransportResource>(
		MapCodec<R> codec, StreamCodec<RegistryFriendlyByteBuf, R> streamCodec,
		ResourceLocation unit, double defaultUnitVolume, Predicate<ResourceLocation> knownVariant)
{
	public TransportResourceType
	{
		if (!TransportDefinitions.validUnitVolume(defaultUnitVolume))
			throw new IllegalArgumentException("Invalid unit volume " + defaultUnitVolume);
	}
}
