/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.ai.brain;

import com.arcanc.biomorphosis.content.ability.MobAbilityCaster;
import com.arcanc.biomorphosis.content.ability.astral.AstralAbilityType;
import com.arcanc.biomorphosis.content.ability.astral.ConstellationState;
import com.arcanc.biomorphosis.content.entity.CollapseEntity;
import com.arcanc.biomorphosis.content.entity.ForetellingEntity;
import com.arcanc.biomorphosis.content.entity.srf.Seer;
import com.arcanc.biomorphosis.content.registration.AbilityReg;
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SeerBrain extends Behavior<Seer>
{
	private static final int DECISION_INTERVAL = 8;
	private static final int MIN_RANGE = 12;
	private static final int MAX_RANGE = 24;
	private static final int MAX_TARGETS = 8;
	private static final int PREFERRED_RANGE = (MIN_RANGE + MAX_RANGE) / 2;
	private static final int GUARD_LIMIT = Seer.MAX_AGGRO_RADIUS - 1;

	private long nextDecision;
	private long nextMove;
	private long searchUntil;

	private SeerBrain()
	{
		super(Map.of());
	}

	public static Brain<Seer> create(Dynamic<?> data)
	{
		Brain.Provider<Seer> provider = Brain.provider(List.of(MemoryModuleType.ATTACK_TARGET), List.of());
		Brain<Seer> brain = provider.makeBrain(data);
		brain.addActivity(Activity.CORE, 0, ImmutableList.of(new SeerBrain()));
		brain.setCoreActivities(Set.of(Activity.CORE));
		brain.setDefaultActivity(Activity.IDLE);
		brain.addActivity(Activity.IDLE, 1, ImmutableList.of());
		brain.useDefaultActivity();
		return brain;
	}

	@Override
	protected boolean canStillUse(ServerLevel level, Seer seer, long time)
	{
		return true;
	}

	@Override
	protected boolean timedOut(long time)
	{
		return false;
	}

	@Override
	protected void tick(ServerLevel level, Seer seer, long time)
	{
		@Nullable LivingEntity target = seer.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
		if (target != null && target.isAlive() && target.level() == level)
			seer.getLookControl().setLookAt(target, 45, 60);
		if (time < this.nextDecision)
			return;
		this.nextDecision = time + DECISION_INTERVAL;

		MobAbilityCaster casts = MobAbilityCaster.of(seer);
		if (seer.isOutAggroRadius())
		{
			guard(level, seer, time);
			return;
		}
		if (casts.isBusy())
			return;

		double range = seer.getAttributeValue(Attributes.FOLLOW_RANGE);
		List<LivingEntity> enemies = AstralAbilityType.nearbyEnemies(seer, range);
		enemies.sort(Comparator.comparingDouble(seer :: distanceToSqr));
		List<LivingEntity> visible = enemies.stream().limit(MAX_TARGETS * 2).
				filter(enemy -> AstralAbilityType.visible(seer, enemy)).limit(MAX_TARGETS).toList();
		if (visible.isEmpty())
		{
			if (target != null && time < this.searchUntil && AstralAbilityType.isEnemy(seer, target) &&
					seer.distanceToSqr(target) <= range * range)
			{
				if (time >= this.nextMove)
				{
					this.nextMove = time + 16;
					position(level, seer, target, false, true);
				}
			}
			else
				guard(level, seer, time);
			return;
		}

		this.searchUntil = time + 40;
		LivingEntity nearest = visible.getFirst();
		if (seer.getTarget() != nearest)
			seer.setTarget(nearest);
		if (seer.getTarget() != nearest)
			return;

		boolean closing = nearest.getDeltaMovement().dot(seer.position().subtract(nearest.position()).normalize()) > 0.08d;
		boolean retreat = seer.distanceToSqr(nearest) < MIN_RANGE * MIN_RANGE || closing;
		@Nullable LivingEntity aim = choose(level, seer, casts, visible, retreat);
		LivingEntity focus = aim != null ? aim : nearest;
		seer.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, focus);
		seer.getLookControl().setLookAt(focus, 45, 60);
		if (time >= this.nextMove || retreat && seer.getNavigation().isDone())
		{
			this.nextMove = time + 16;
			position(level, seer, nearest, retreat, aim != null);
		}
	}

	private void guard(ServerLevel level, Seer seer, long time)
	{
		if (seer.getTarget() != null)
		{
			seer.setTarget(null);
			seer.getNavigation().stop();
			this.nextMove = 0;
		}
		seer.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		if (!seer.isNotOnGuardPos() || time < this.nextMove)
			return;

		this.nextMove = time + 20;
		BlockPos home = seer.getGuardPos();
		if (LoadedBlockShapes.loaded(level, home))
			seer.getNavigation().moveTo(home.getX() + 0.5d, home.getY(), home.getZ() + 0.5d, 1.2d);
	}

	private static @Nullable LivingEntity choose(ServerLevel level, Seer seer, MobAbilityCaster casts, List<LivingEntity> enemies, boolean retreat)
	{
		LivingEntity nearest = enemies.getFirst();
		List<Action> actions = new ArrayList<>();
		ConstellationState links = seer.hasData(DataAttachmentsReg.CONSTELLATION) ?
				seer.getData(DataAttachmentsReg.CONSTELLATION) : ConstellationState.EMPTY;
		@Nullable LivingEntity linked = null;
		int group = 0;
		int cluster = 0;
		LivingEntity center = nearest;
		for (LivingEntity enemy : enemies)
		{
			if (linked == null && links.members().size() > 1 && links.contains(enemy))
				linked = enemy;
			if (seer.distanceToSqr(enemy) > MAX_RANGE * MAX_RANGE)
				continue;
			group++;
			int count = 0;
			for (LivingEntity other : enemies)
				if (other.distanceToSqr(enemy) < CollapseEntity.RADIUS * CollapseEntity.RADIUS)
					count++;
			if (count > cluster)
			{
				center = enemy;
				cluster = count;
			}
		}

		actions.add(new Action(AbilityReg.STAR_LANCE.getId(), linked != null ? linked : nearest, null, linked != null ? 85 : 50));
		if (group >= 2 && links.members().size() < 2)
			actions.add(new Action(AbilityReg.CONSTELLATION.getId(), nearest, null, 55 + 8 * group));
		if (retreat && group > 0)
			actions.add(new Action(AbilityReg.FORETELLING.getId(), nearest, null, 110));
		if (cluster >= 2 || retreat)
			actions.add(new Action(AbilityReg.COLLAPSE.getId(), center, null, 35 + 11 * cluster + (retreat ? 40 : 0)));

		if (group > 0)
			for (ForetellingEntity seal : level.getEntitiesOfClass(ForetellingEntity.class, seer.getBoundingBox().inflate(MAX_RANGE),
					entity -> entity.ownedBy(seer) && entity.age() + AbilityReg.COLLAPSE.get().getCastTimeTicks() < ForetellingEntity.DURATION))
			{
				Vec3 point = seal.position().add(0, 0.85d, 0);
				for (LivingEntity enemy : enemies)
					if (enemy.distanceToSqr(point) < CollapseEntity.RADIUS * CollapseEntity.RADIUS)
					{
						actions.add(new Action(AbilityReg.COLLAPSE.getId(), enemy, point, 120));
						break;
					}
			}

		actions.sort(Comparator.comparingInt(Action :: score).reversed());
		for (Action action : actions)
			if (casts.tryCast(seer, action.target, action.id, action.point))
				return action.target;
		return null;
	}

	private static void position(ServerLevel level, Seer seer, LivingEntity target, boolean retreat, boolean casting)
	{
		Vec3 away = seer.position().subtract(target.position()).multiply(1, 0, 1).normalize();
		if (away.lengthSqr() == 0)
			away = new Vec3(1, 0, 0);
		double distance = seer.distanceTo(target);
		double desired = retreat ? Math.clamp(distance + 5, PREFERRED_RANGE, MAX_RANGE) : PREFERRED_RANGE;
		double step = Math.abs(distance - desired) > 4 ? 6 : 3;
		List<LivingEntity> allies = level.getEntitiesOfClass(LivingEntity.class, seer.getBoundingBox().inflate(14),
				ally -> ally != seer && ally.isAlive() && seer.isAlliedTo(ally));
		Vec3 best = seer.position();
		double score = preference(level, seer, best, target, allies, casting, desired);
		for (int i = 0; i < 8; i++)
		{
			Vec3 offset = away.yRot(i * (float)Math.PI / 4).scale(step);
			Vec3 point = seer.position().add(offset);
			if (point.distanceToSqr(Vec3.atCenterOf(seer.getGuardPos())) > GUARD_LIMIT * GUARD_LIMIT)
				continue;

			@Nullable BlockHitResult floor = LoadedBlockShapes.clip(level, new ClipContext(point.add(0, 1.25d, 0),
					point.add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, seer)).orElse(null);
			if (floor == null || floor.getType() != HitResult.Type.BLOCK || floor.getDirection() != Direction.UP || floor.isInside())
				continue;
			point = floor.getLocation();
			BlockPos pos = BlockPos.containing(point);
			if (!level.hasChunksAt(pos.offset(-2, 0, -2), pos.offset(2, 0, 2)) ||
					!level.getFluidState(floor.getBlockPos()).isEmpty() || !level.noCollision(seer, seer.getBoundingBox().move(point.subtract(seer.position()))))
				continue;
			double candidate = preference(level, seer, point, target, allies, casting, desired);
			if (candidate > score + 0.5d)
			{
				score = candidate;
				best = point;
			}
		}
		if (best.distanceToSqr(seer.position()) > 1)
			seer.getNavigation().moveTo(best.x, best.y, best.z, retreat ? 1.3d : 1.0d);
		else
			seer.getNavigation().stop();
	}

	private static double preference(ServerLevel level, Seer seer, Vec3 point, LivingEntity enemy, List<LivingEntity> allies,
									 boolean casting, double desired)
	{
		double range = point.distanceTo(enemy.position());
		double score = -Math.abs(range - desired) - Math.max(0, MIN_RANGE - range) * 2;
		if (casting && range > MAX_RANGE)
			score -= 2 * (range - MAX_RANGE);
		double support = 0;
		for (LivingEntity ally : allies)
			support = Math.max(support, 3 - Math.abs(ally.position().distanceTo(point) - 4) * 0.5d);

		Vec3 eyes = point.add(0, seer.getEyeHeight(), 0);
		boolean hidden = LoadedBlockShapes.clip(level, new ClipContext(eyes, enemy.getEyePosition(),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, seer)).
				map(hit -> hit.getType() == HitResult.Type.BLOCK).orElse(true);
		if (hidden)
			score += casting ? -10 : 4;
		return score + support;
	}

	private record Action(ResourceLocation id, LivingEntity target, @Nullable Vec3 point, int score)
	{
	}
}
