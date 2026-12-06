/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.mojang.serialization.Codec;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public record SwarmUnit(int cost)
{
	public static final Codec<SwarmUnit> CODEC = Codec.intRange(1, 10000).fieldOf("cost").
			xmap(SwarmUnit :: new, SwarmUnit :: cost).codec();

	public static int cost(RegistryAccess registries, ResourceLocation type)
	{
		return registries.registryOrThrow(Registration.SwarmControlReg.UNIT_KEY).
				getOptional(type).map(SwarmUnit :: cost).orElse(0);
	}

	public static boolean allows(Level level, EntityType<?> type)
	{
		return cost(level.registryAccess(), EntityType.getKey(type)) > 0;
	}
}
