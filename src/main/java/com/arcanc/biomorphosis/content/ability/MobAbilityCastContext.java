/**
 * @author ArcAnc
 * Created at: 02.08.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record MobAbilityCastContext(LivingEntity caster, LivingEntity target, IAbility ability, @Nullable Vec3 point)
{
	public MobAbilityCastContext(LivingEntity caster, LivingEntity target, IAbility ability)
	{
		this(caster, target, ability, null);
	}
}
