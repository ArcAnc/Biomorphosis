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
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MobAbilityCaster
{
	public static final Codec<MobAbilityCaster> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).
			xmap(MobAbilityCaster :: new, caster -> Map.copyOf(caster.cooldownEnds));

	private static final double COMMAND_TARGET_RANGE = 40;

	private final Map<ResourceLocation, Long> cooldownEnds;

	// Only cooldowns survive unloading. A gesture cannot resume without its original target and level.
	private @Nullable PendingCast pending;
	private long busyUntil;
	private boolean releasing;
	private boolean reacting;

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
		return caster.getData(DataAttachmentsReg.MOB_ABILITY_CASTS);
	}

	public boolean tryCast(LivingEntity caster, LivingEntity target, ResourceLocation abilityId)
	{
		return tryCast(caster, target, abilityId, null);
	}

	public boolean tryCast(LivingEntity caster, LivingEntity target, ResourceLocation abilityId, @Nullable Vec3 point)
	{
		if (!(caster.level() instanceof ServerLevel level) || !caster.isAlive() || this.isBusy() || this != of(caster))
			return false;

		@Nullable IAbility ability = available(level, caster, abilityId);
		return ability != null && ability.getType().value() instanceof IMobAbilityType<?> type &&
				beginCast(level, caster, target, abilityId, ability, type, point);
	}

	private boolean beginCast(ServerLevel level, LivingEntity caster, LivingEntity target, ResourceLocation abilityId,
							  IAbility ability, IMobAbilityType<?> type, @Nullable Vec3 point)
	{
		if (!validTarget(level, caster, target))
			return false;

		MobAbilityCastContext context = new MobAbilityCastContext(caster, target, ability, point);
		if (ability.getMobGestureTicks() == 0)
			return release(level, abilityId, type, context);
		if ((caster instanceof Mob mob && mob.isNoAi()) || !type.canCast(context))
			return false;

		long now = level.getGameTime();
		this.pending = new PendingCast(abilityId, target.getUUID(), level.dimension(), now + ability.getCastTimeTicks(), point);
		beginGesture(caster, ability, now);
		return true;
	}

	/** Reactions may interrupt preparation. The event itself supplies the caster, never a combat target. */
	public boolean tryCast(ResourceLocation abilityId, LivingEvent trigger)
	{
		LivingEntity caster = trigger.getEntity();
		if (!(caster.level() instanceof ServerLevel level) || caster.isRemoved() || this.reacting || this != of(caster))
			return false;

		// Post is delivered after health reaches zero, before vanilla decides whether to call die().
		if (!caster.isAlive() && !(trigger instanceof LivingDamageEvent.Post damage && damage.getNewDamage() > 0))
			return false;

		this.reacting = true;
		try
		{
			if (caster instanceof ServerPlayer player)
				return AbilityHelper.tryReact(player, abilityId, trigger);

			@Nullable IAbility ability = available(level, caster, abilityId);
			if (ability == null || !(ability.getType().value() instanceof IMobReactiveAbilityType<?> type))
				return false;
			if (!type.tryReact(trigger, ability))
				return false;

			startCooldown(level, caster, abilityId, ability);
			cancel(caster);
			beginGesture(caster, ability, level.getGameTime());
			return true;
		}
		finally
		{
			this.reacting = false;
		}
	}

	private @Nullable IAbility available(ServerLevel level, LivingEntity caster, ResourceLocation id)
	{
		if (caster.level() != level || !isReady(level, id))
			return null;
		return AbilityHelper.getInnateAbility(caster, id, IAbility.class).orElse(null);
	}

	private static boolean validTarget(ServerLevel level, LivingEntity caster, LivingEntity target)
	{
		return target != caster && target.isAlive() && target.level() == level;
	}

	public boolean isBusy()
	{
		return this.pending != null || this.busyUntil != 0 || this.releasing || this.reacting;
	}

	private void beginGesture(LivingEntity caster, IAbility ability, long now)
	{
		this.busyUntil = now + ability.getMobGestureTicks();
		if (caster instanceof IMobCastVisuals visuals)
			visuals.setCastAnimation(ability.getCastAnimationId(), now);
		ability.getCastSound().ifPresent(sound -> caster.playSound(sound, 1.0f, 1.0f));
	}

	public void cancel(LivingEntity caster)
	{
		this.pending = null;
		this.busyUntil = 0;
		if (caster instanceof IMobCastVisuals visuals)
			visuals.setCastAnimation(AbilityCastAnimations.NONE, 0);
	}

	void tick(ServerLevel level, LivingEntity caster)
	{
		if (!isBusy())
			return;

		long now = level.getGameTime();
		@Nullable PendingCast cast = this.pending;
		if (!caster.isAlive() || now >= this.busyUntil || (cast != null && caster instanceof Mob mob && mob.isNoAi()))
		{
			cancel(caster);
			return;
		}
		if (cast == null)
			return;
		if (!cast.dimension().equals(level.dimension()) || !(level.getEntity(cast.target()) instanceof LivingEntity target) ||
				!validTarget(level, caster, target))
		{
			cancel(caster);
			return;
		}
		if (now < cast.releaseAt())
			return;

		// Detach before invoking effects. Nested events must never release this cast again.
		this.pending = null;
		@Nullable IAbility ability = available(level, caster, cast.id());
		if (ability == null || !(ability.getType().value() instanceof IMobAbilityType<?> type) ||
				!release(level, cast.id(), type, new MobAbilityCastContext(caster, target, ability, cast.point())))
			cancel(caster);
	}

	public static boolean tryCastCommanded(Mob caster)
	{
		if (!(caster.level() instanceof ServerLevel level) || !caster.isAlive() || caster.isNoAi())
			return false;

		Set<ResourceLocation> innateAbilities = AbilityHelper.getInnateAbilities(caster);
		if (innateAbilities.isEmpty())
			return false;

		MobAbilityCaster cooldowns = of(caster);
		if (cooldowns.isBusy())
			return false;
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
				if (cooldowns.beginCast(level, caster, target, id, ability, type, null))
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

	private boolean release(ServerLevel level, ResourceLocation id, IMobAbilityType<?> type, MobAbilityCastContext context)
	{
		this.releasing = true;
		try
		{
			if (!type.tryCast(context))
				return false;
			startCooldown(level, context.caster(), id, context.ability());
			return true;
		}
		finally
		{
			this.releasing = false;
		}
	}

	private void startCooldown(ServerLevel level, LivingEntity caster, ResourceLocation id, IAbility ability)
	{
		this.cooldownEnds.put(id, level.getGameTime() + SwarmArmy.cooldownTicks(caster, ability.getCooldownTicks()));
	}

	private record PendingCast(ResourceLocation id, UUID target, ResourceKey<Level> dimension, long releaseAt, @Nullable Vec3 point)
	{
	}
}
