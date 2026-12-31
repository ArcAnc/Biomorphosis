/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.ability.Ability;
import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.ability.IAbilityType;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class AstralAbility extends Ability
{
	private final int gestureTicks;

	public AstralAbility(Holder<? extends IAbilityType<?>> type, int cooldown, int releaseTick, int gestureTicks,
						 ResourceLocation animation)
	{
		super(type, cooldown, releaseTick, animation);
		if (gestureTicks <= releaseTick)
			throw new IllegalArgumentException("Gesture must extend beyond release");
		this.gestureTicks = gestureTicks;
	}

	@Nullable AbilityCastOrigin release(LivingEntity caster, @Nullable LivingEntity target)
	{
		if (!(caster.level() instanceof ServerLevel level))
			return null;

		AstralReleaseEvent event = NeoForge.EVENT_BUS.post(new AstralReleaseEvent(this, caster, target));
		if (event.isCanceled())
			return null;

		level.sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getEyeY(), caster.getZ(),
				5, 0.18d, 0.12d, 0.18d, 0.025d);
		return event.origin();
	}

	@Override
	public int getMobGestureTicks()
	{
		return this.gestureTicks;
	}

	@Override
	public Optional<SoundEvent> getCastSound()
	{
		return Optional.of(SoundEvents.AMETHYST_BLOCK_CHIME);
	}
}
