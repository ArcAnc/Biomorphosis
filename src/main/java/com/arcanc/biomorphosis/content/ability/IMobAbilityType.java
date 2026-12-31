/**
 * @author ArcAnc
 * Created at: 02.08.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

public interface IMobAbilityType<A extends IAbility> extends IAbilityType<A>
{
	default boolean canCast(MobAbilityCastContext context, A ability)
	{
		return true;
	}

	default boolean canCast(MobAbilityCastContext context)
	{
		return this.supports(context.ability()) && this.canCast(context, this.getAbilityClass().cast(context.ability()));
	}

	boolean cast(MobAbilityCastContext context, A ability);

	default boolean tryCast(MobAbilityCastContext context)
	{
		return this.canCast(context) && this.cast(context, this.getAbilityClass().cast(context.ability()));
	}
}
