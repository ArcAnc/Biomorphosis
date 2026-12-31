/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.ability.IMobReactiveAbilityType;
import com.arcanc.biomorphosis.content.ability.MobAbilityCaster;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CElusiveStar;
import com.arcanc.biomorphosis.content.registration.AbilityReg;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import org.jetbrains.annotations.Nullable;

public final class ElusiveStarAbilityType implements IMobReactiveAbilityType<AstralAbility>
{
	private static final float HEALTH_FRACTION = 0.3f;
	private static final int PROTECTION_TICKS = 40;

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ElusiveStarAbilityType :: onDamage);
	}

	private static void onDamage(LivingDamageEvent.Post damage)
	{
		LivingEntity caster = damage.getEntity();
		if (!(caster.level() instanceof ServerLevel) || !lethal(damage))
			return;

		ResourceLocation id = AbilityReg.ELUSIVE_STAR.getId();
		if (caster instanceof ServerPlayer player ? AbilityHelper.getLoadout(player).hasAbility(id) :
				AbilityHelper.getInnateAbility(caster, id, AstralAbility.class).isPresent())
			MobAbilityCaster.of(caster).tryCast(id, damage);
	}

	private static boolean lethal(LivingDamageEvent.Post damage)
	{
		LivingEntity caster = damage.getEntity();
		return damage.getNewDamage() > 0 && caster.getHealth() <= 0 && !caster.isRemoved() && caster.deathTime == 0;
	}

	@Override
	public Class<AstralAbility> getAbilityClass()
	{
		return AstralAbility.class;
	}

	@Override
	public boolean react(LivingEvent trigger, AstralAbility ability)
	{
		if (!(trigger instanceof LivingDamageEvent.Post damage) || !lethal(damage))
			return false;

		LivingEntity caster = damage.getEntity();
		if (!(caster.level() instanceof ServerLevel level) || ability.release(caster, null) == null)
			return false;

		caster.setHealth(caster.getMaxHealth() * HEALTH_FRACTION);
		Vec3 start = caster.getBoundingBox().getCenter();
		@Nullable Vec3 destination = EscapePosition.find(level, caster, damage.getSource().getEntity());
		if (destination == null)
			caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, PROTECTION_TICKS, 3, false, false));
		else
		{
			if (caster instanceof Mob mob)
				mob.getNavigation().stop();
			caster.stopRiding();
			caster.teleportTo(destination.x, destination.y, destination.z);
			caster.setDeltaMovement(Vec3.ZERO);
			caster.resetFallDistance();
			caster.hurtMarked = true;
		}

		NetworkEngine.sendToPlayerNear(level, null, start, 80, new S2CElusiveStar(start, caster.getBoundingBox().getCenter()));
		return true;
	}
}
