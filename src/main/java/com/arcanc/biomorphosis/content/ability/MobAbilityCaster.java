/**
 * @author ArcAnc
 * Created at: 02.08.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

import com.arcanc.biomorphosis.content.entity.ai.targeting.SwarmTargeting;
import com.arcanc.biomorphosis.content.entity.squad.SwarmArmy;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class MobAbilityCaster
{
	public static final Codec<MobAbilityCaster> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).
			xmap(MobAbilityCaster :: new, caster -> Map.copyOf(caster.cooldownEnds));

	private static final double COMMAND_TARGET_RANGE = 40;

	private final Map<ResourceLocation, Long> cooldownEnds;

	public MobAbilityCaster()
	{
		this(Map.of());
	}

	private MobAbilityCaster(Map<ResourceLocation, Long> cooldownEnds)
	{
		this.cooldownEnds = new HashMap<>(cooldownEnds);
	}

	public static MobAbilityCaster of(LivingEntity caster)
	{
		return caster.getData(Registration.DataAttachmentsReg.MOB_ABILITY_CASTS);
	}

	public boolean tryCast(LivingEntity caster, LivingEntity target, ResourceLocation abilityId)
	{
		if (!(caster.level() instanceof ServerLevel level) || !caster.isAlive() || !target.isAlive() || caster == target ||
				target.level() != level || !this.isReady(level, abilityId))
			return false;

		IAbility ability = AbilityHelper.getInnateAbility(caster, abilityId, IAbility.class).orElse(null);
		if (ability == null || !(ability.getType().value() instanceof IMobAbilityType<?> abilityType))
			return false;
		return cast(level, abilityId, ability, abilityType, caster, target);
	}

	public static boolean tryCastCommanded(Mob caster)
	{
		if (!(caster.level() instanceof ServerLevel level) || !caster.isAlive() || caster.isNoAi())
			return false;

		Set<ResourceLocation> innateAbilities = AbilityHelper.getInnateAbilities(caster);
		if (innateAbilities.isEmpty())
			return false;

		MobAbilityCaster cooldowns = of(caster);
		@Nullable List<LivingEntity> targets = null;
		for (ResourceLocation id : innateAbilities.stream().sorted().toList())
		{
			if (!cooldowns.isReady(level, id))
				continue;
			IAbility ability = AbilityHelper.getAbility(id).orElse(null);
			if (ability == null || !(ability.getType().value() instanceof IMobAbilityType<?> type))
				continue;

			if (targets == null)
				targets = findCommandTargets(level, caster);
			for (LivingEntity target : targets)
				if (cooldowns.cast(level, id, ability, type, caster, target))
					return true;
		}
		return false;
	}

	private static List<LivingEntity> findCommandTargets(ServerLevel level, Mob caster)
	{
		LivingEntity current = caster.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET) ?
				caster.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : caster.getTarget();
		LivingEntity attacker = caster.getLastHurtByMob();
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(COMMAND_TARGET_RANGE),
				target -> (target == current || target == attacker || target instanceof Enemy) &&
						caster.distanceToSqr(target) <= COMMAND_TARGET_RANGE * COMMAND_TARGET_RANGE &&
						SwarmTargeting.isValidSwarmEnemy(caster, target) && caster.canAttack(target) &&
						level.hasChunksAt(caster.blockPosition(), target.blockPosition()) && caster.hasLineOfSight(target));
		targets.sort(Comparator.comparingInt((LivingEntity target) -> target == current ? 0 : 1).
				thenComparingDouble(caster :: distanceToSqr).
				thenComparing(LivingEntity :: getUUID));
		return targets;
	}

	private boolean isReady(ServerLevel level, ResourceLocation id)
	{
		return level.getGameTime() >= this.cooldownEnds.getOrDefault(id, 0L);
	}

	private boolean cast(ServerLevel level, ResourceLocation id, IAbility ability, IMobAbilityType<?> type,
						 LivingEntity caster, LivingEntity target)
	{
		if (!type.tryCast(new MobAbilityCastContext(caster, target, ability)))
			return false;

		this.cooldownEnds.put(id, level.getGameTime() + SwarmArmy.cooldownTicks(caster, ability.getCooldownTicks()));
		return true;
	}
}
