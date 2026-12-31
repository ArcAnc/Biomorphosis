/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity;

import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.ability.astral.AstralAbilityType;
import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class CollapseEntity extends AbstractAreaSpellEntity
{
	public static final int DURATION = 70;
	public static final double RADIUS = 6.0d;
	private static final double MAX_ACCELERATION = 0.075d;
	private static final double MAX_INWARD_SPEED = 0.24d;
	private static final int DAMAGE_INTERVAL = 20;

	public CollapseEntity(EntityType<? extends CollapseEntity> type, Level level)
	{
		super(type, level, DURATION);
	}

	public static boolean cast(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin)
	{
		return castNear(caster, target, origin, null);
	}

	public static boolean castNear(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin, @Nullable Vec3 point)
	{
		Vec3 center = target.getBoundingBox().getCenter();
		return castAt(caster, point != null && point.distanceToSqr(center) <= RADIUS * RADIUS ? point : center, origin);
	}

	public static boolean castAt(LivingEntity caster, Vec3 point, AbilityCastOrigin origin)
	{
		return new CollapseEntity(EntityReg.COLLAPSE.getEntityHolder().get(), caster.level()).place(caster, origin, point);
	}

	@Override
	public AABB dangerBounds()
	{
		return AABB.ofSize(this.position(), RADIUS * 2, RADIUS * 2, RADIUS * 2);
	}

	@Override
	protected void apply(ServerLevel level, LivingEntity caster, AbilityCastOrigin origin, int age)
	{
		AABB area = dangerBounds();
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, entity -> AstralAbilityType.isEnemy(caster, entity)))
		{
			Vec3 offset = this.position().subtract(target.getBoundingBox().getCenter());
			double distance = offset.length();
			if (distance > RADIUS)
				continue;

			if (distance > 1.0E-5d)
				pull(target, offset.scale(1.0d / distance), distance);
			if (age > 0 && age % DAMAGE_INTERVAL == 0)
				damage(DamageTypeReg.COLLAPSE, caster, target, 1.0f);
		}
	}

	private static void pull(LivingEntity target, Vec3 direction, double distance)
	{
		double resistance = Math.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
		double size = Math.max(1.0d, Math.sqrt(target.getBbWidth() * target.getBbHeight()));
		double strength = MAX_ACCELERATION * (1 - 0.85d * distance / RADIUS) * (1 - resistance) / size;
		double inward = target.getDeltaMovement().dot(direction);
		double acceleration = Math.min(strength, Math.min(distance, MAX_INWARD_SPEED) - inward);
		if (acceleration <= 0)
			return;
		target.push(direction.scale(acceleration));
		target.hurtMarked = true;
	}
}
