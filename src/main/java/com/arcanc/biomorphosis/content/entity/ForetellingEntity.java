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
import com.arcanc.biomorphosis.content.ability.astral.ConstellationState;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CAstralColumn;
import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ForetellingEntity extends AbstractAreaSpellEntity
{
	public static final int RANGE = 24;
	public static final int DURATION = 600;
	public static final double COLUMN_HEIGHT = 5.0d;
	private static final double COLUMN_RADIUS = 1.2d;
	private static final double LEAD_TICKS = 10.0d;
	private static final double MAX_LEAD = 4.0d;

	public ForetellingEntity(EntityType<? extends ForetellingEntity> type, Level level)
	{
		super(type, level, DURATION);
	}

	public static boolean cast(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin)
	{
		if (!(caster.level() instanceof ServerLevel level))
			return false;

		List<LivingEntity> enemies = AstralAbilityType.nearbyEnemies(caster, RANGE);
		Util.shuffle(enemies, caster.getRandom());
		for (LivingEntity enemy : enemies)
		{
			if (!AstralAbilityType.visible(caster, enemy))
				continue;

			Vec3 motion = enemy.getDeltaMovement().multiply(LEAD_TICKS, 0, LEAD_TICKS);
			Vec3 predicted = enemy.position().add(motion.lengthSqr() > MAX_LEAD * MAX_LEAD ? motion.normalize().scale(MAX_LEAD) : motion);
			@Nullable Vec3 point = surface(level, enemy, predicted.add(0, 1.1d, 0), predicted.add(0, -3, 0));
			if (point != null && level.hasChunksAt(BlockPos.containing(point.add(-2, 0, -2)),
					BlockPos.containing(point.add(2, 0, 2))) &&
					level.noCollision(AABB.ofSize(point.add(0, 0.9d, 0), 0.8d, 1.79d, 0.8d)))
				return new ForetellingEntity(EntityReg.FORETELLING.getEntityHolder().get(), level).place(caster, origin, point);
		}
		return false;
	}

	private static @Nullable Vec3 surface(ServerLevel level, Entity context, Vec3 from, Vec3 to)
	{
		@Nullable BlockHitResult hit = LoadedBlockShapes.clip(level, new ClipContext(from, to,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, context)).orElse(null);
		if (hit == null || hit.getType() != HitResult.Type.BLOCK || hit.isInside() || hit.getDirection() != Direction.UP ||
				!level.getFluidState(hit.getBlockPos()).isEmpty())
			return null;
		Vec3 point = hit.getLocation();
		BlockPos feet = BlockPos.containing(point.add(0, 0.01d, 0));
		return LoadedBlockShapes.loaded(level, feet) && level.getFluidState(feet).isEmpty() ? point : null;
	}

	@Override
	protected boolean validPosition(ServerLevel level)
	{
		Vec3 point = this.position();
		@Nullable Vec3 support = surface(level, this, point.add(0, 0.1d, 0), point.add(0, -0.1d, 0));
		return support != null && support.distanceToSqr(point) < 1.0E-6d;
	}

	private static boolean vulnerable(LivingEntity caster, LivingEntity entity)
	{
		return entity != caster && entity.isAlive() && !entity.isSpectator() && !caster.isAlliedTo(entity);
	}

	@Override
	public AABB dangerBounds()
	{
		return this.getBoundingBox().inflate(COLUMN_RADIUS, 0, COLUMN_RADIUS).expandTowards(0, COLUMN_HEIGHT, 0);
	}

	@Override
	protected void apply(ServerLevel level, LivingEntity caster, AbilityCastOrigin origin, int age)
	{
		for (LivingEntity activator : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0, 0.02d, 0)))
		{
			if (Math.abs(activator.getY() - this.getY()) > 0.12d || !vulnerable(caster, activator))
				continue;

			this.discard();
			List<Vec3> centers = new ArrayList<>();
			ConstellationState.spread(caster, activator, origin, (owner, member, cast) -> centers.add(member.position()));
			for (Vec3 center : centers)
				column(level, caster, center);
			return;
		}
	}

	private void column(ServerLevel level, LivingEntity caster, Vec3 center)
	{
		NetworkEngine.sendToPlayerNear(level, null, center, 64, new S2CAstralColumn(center));
		AABB area = AABB.ofSize(center.add(0, COLUMN_HEIGHT / 2, 0), COLUMN_RADIUS * 2, COLUMN_HEIGHT, COLUMN_RADIUS * 2);
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area))
			if (vulnerable(caster, entity))
				damage(DamageTypeReg.FORETELLING, caster, entity, 10.0f);
	}
}
