/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

import net.minecraft.world.entity.LivingEntity;

import java.util.UUID;

public record AbilityCastOrigin(UUID castId, UUID ownerId, boolean copy)
{
	public static AbilityCastOrigin original(LivingEntity caster)
	{
		return new AbilityCastOrigin(UUID.randomUUID(), caster.getUUID(), false);
	}

	public AbilityCastOrigin derivative()
	{
		if (this.copy)
			throw new IllegalStateException("A derived effect cannot propagate again");
		return new AbilityCastOrigin(this.castId, this.ownerId, true);
	}
}
