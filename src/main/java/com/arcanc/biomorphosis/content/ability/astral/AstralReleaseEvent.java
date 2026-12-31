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
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import org.jetbrains.annotations.Nullable;

public final class AstralReleaseEvent extends LivingEvent implements ICancellableEvent
{
	private final AstralAbility ability;
	private final AbilityCastOrigin origin;
	private final @Nullable LivingEntity target;

	AstralReleaseEvent(AstralAbility ability, LivingEntity caster, @Nullable LivingEntity target)
	{
		super(caster);
		this.ability = ability;
		this.origin = AbilityCastOrigin.original(caster);
		this.target = target;
	}

	public AstralAbility ability()
	{
		return this.ability;
	}

	public AbilityCastOrigin origin()
	{
		return this.origin;
	}

	public @Nullable LivingEntity target()
	{
		return this.target;
	}
}
