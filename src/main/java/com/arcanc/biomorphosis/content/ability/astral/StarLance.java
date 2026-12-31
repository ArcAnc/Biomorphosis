/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.entity.StarLanceProjectile;
import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public final class StarLance
{
	private static final float ARMOR_BYPASS = 0.4f;

	private StarLance()
	{
	}

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(StarLance :: incomingDamage);
	}

	private static void incomingDamage(LivingIncomingDamageEvent event)
	{
		if (event.getSource().is(DamageTypeReg.STAR_LANCE))
			event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * (1 - ARMOR_BYPASS));
	}

	public static boolean cast(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin)
	{
		return ConstellationState.spread(caster, target, origin, StarLanceProjectile :: launch);
	}
}
