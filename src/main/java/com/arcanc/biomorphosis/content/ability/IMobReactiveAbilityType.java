/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

import net.neoforged.neoforge.event.entity.living.LivingEvent;

public interface IMobReactiveAbilityType<A extends IAbility> extends IAbilityType<A>
{
	@Override
	default boolean canActivate(AbilityActivationContext context, A ability)
	{
		return false;
	}

	boolean react(LivingEvent trigger, A ability);

	default boolean tryReact(LivingEvent trigger, IAbility ability)
	{
		return this.supports(ability) && this.react(trigger, this.getAbilityClass().cast(ability));
	}
}
