/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

/** Accounting identity, never a grant of permissions. */
public record TransportDomain(ResourceLocation type, UUID id)
{
	public static final TransportDomain NEUTRAL = new TransportDomain(Database.rl("neutral"), new UUID(0, 0));
	public static final Codec<TransportDomain> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("type").forGetter(TransportDomain :: type),
			UUIDUtil.CODEC.fieldOf("id").forGetter(TransportDomain :: id)).
			apply(instance, TransportDomain :: new));

	public static TransportDomain forOwner(Optional<UUID> owner)
	{
		return owner.map(id -> new TransportDomain(Database.rl("owner"), id)).orElse(NEUTRAL);
	}
}
