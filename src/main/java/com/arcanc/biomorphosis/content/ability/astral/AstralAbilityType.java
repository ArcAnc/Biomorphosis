/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.ability.AbilityActivationContext;
import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.ability.IMobAbilityType;
import com.arcanc.biomorphosis.content.ability.MobAbilityCastContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class AstralAbilityType implements IMobAbilityType<AstralAbility>
{
	private final double range;
	private final PositionedEffect effect;

	public AstralAbilityType(double range, TargetEffect effect)
	{
		this(range, (caster, target, origin, point) -> effect.apply(caster, target, origin));
	}

	public AstralAbilityType(double range, PositionedEffect effect)
	{
		this.range = range;
		this.effect = effect;
	}

	@Override
	public Class<AstralAbility> getAbilityClass()
	{
		return AstralAbility.class;
	}

	@Override
	public boolean canActivate(AbilityActivationContext context, AstralAbility ability)
	{
		return !context.player().isSpectator() && aimedTarget(context.player()) != null;
	}

	@Override
	public boolean activate(AbilityActivationContext context, AstralAbility ability)
	{
		ServerPlayer player = context.player();
		@Nullable LivingEntity target = aimedTarget(player);
		return target != null && release(ability, player, target, null);
	}

	private @Nullable LivingEntity aimedTarget(ServerPlayer player)
	{
		Vec3 start = player.getEyePosition();
		Vec3 end = start.add(player.getLookAngle().scale(this.range));
		if (!player.level().hasChunksAt(player.blockPosition(), BlockPos.containing(end)))
			return null;

		Vec3 limit = player.pick(this.range, 1.0f, false).getLocation();
		@Nullable EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, start, limit, new AABB(start, limit).inflate(1),
				entity -> entity instanceof LivingEntity && entity.isPickable(), start.distanceToSqr(limit));
		return hit != null && hit.getEntity() instanceof LivingEntity target && valid(player, target) ? target : null;
	}

	@Override
	public boolean canCast(MobAbilityCastContext context, AstralAbility ability)
	{
		LivingEntity caster = context.caster();
		@Nullable Vec3 point = context.point();
		return valid(caster, context.target()) && (point == null ||
				caster.distanceToSqr(point) <= this.range * this.range &&
				caster.level().hasChunksAt(caster.blockPosition(), BlockPos.containing(point)));
	}

	private boolean valid(LivingEntity caster, LivingEntity target)
	{
		return canAffect(caster, target) && caster.distanceToSqr(target) <= this.range * this.range &&
				visible(caster, target);
	}

	public static boolean visible(LivingEntity caster, LivingEntity target)
	{
		return caster.level().hasChunksAt(caster.blockPosition(), target.blockPosition()) && caster.hasLineOfSight(target);
	}

	public static List<LivingEntity> nearbyEnemies(LivingEntity caster, double range)
	{
		return caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
				entity -> caster.distanceToSqr(entity) <= range * range && isEnemy(caster, entity));
	}

	public static boolean isEnemy(LivingEntity caster, LivingEntity candidate)
	{
		return (candidate instanceof Enemy && !(candidate instanceof Creeper) || caster.getLastHurtByMob() == candidate ||
				candidate instanceof Mob attacker && attacker.getTarget() == caster ||
				caster instanceof Mob mob && mob.getTarget() == candidate) && canAffect(caster, candidate);
	}

	public static boolean canAffect(LivingEntity caster, LivingEntity target)
	{
		return caster.isAlive() && target.isAlive() && caster.level() == target.level() && target != caster &&
				!target.isSpectator() && caster.canAttack(target) && !caster.isAlliedTo(target);
	}

	@Override
	public boolean cast(MobAbilityCastContext context, AstralAbility ability)
	{
		return release(ability, context.caster(), context.target(), context.point());
	}

	private boolean release(AstralAbility ability, LivingEntity caster, LivingEntity target, @Nullable Vec3 point)
	{
		@Nullable AbilityCastOrigin origin = ability.release(caster, target);
		return origin != null && this.effect.apply(caster, target, origin, point);
	}

	@FunctionalInterface
	public interface PositionedEffect
	{
		boolean apply(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin, @Nullable Vec3 point);
	}

	@FunctionalInterface
	public interface TargetEffect
	{
		boolean apply(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin);
	}
}
