/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.entity.AbstractAreaSpellEntity;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class EscapePosition
{
	private static final int MIN_DISTANCE = 8;
	private static final int MAX_DISTANCE = 16;
	private static final int DIRECTIONS = 12;
	private static final int MAX_HEIGHT_CHANGE = 4;
	private static final int SEARCH_RANGE = 32;

	private EscapePosition()
	{
	}

	static @Nullable Vec3 find(ServerLevel level, LivingEntity caster, @Nullable Entity attacker)
	{
		if (caster.isVehicle())
			return null;

		List<LivingEntity> enemies = new ArrayList<>();
		List<LivingEntity> allies = new ArrayList<>();
		List<AABB> hazards = new ArrayList<>();
		for (Entity entity : level.getEntities(caster, caster.getBoundingBox().inflate(SEARCH_RANGE)))
		{
			if (entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator())
			{
				if (caster.isAlliedTo(living))
					allies.add(living);
				else if (living == attacker || AstralAbilityType.isEnemy(caster, living))
					enemies.add(living);
			}
			else if (entity instanceof AreaEffectCloud)
				hazards.add(entity.getBoundingBox());
			else if (entity instanceof AbstractAreaSpellEntity spell && !spell.ownedBy(caster))
				hazards.add(spell.dangerBounds());
		}

		@Nullable Vec3 best = null;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int radius = MIN_DISTANCE; radius <= MAX_DISTANCE; radius += 4)
			for (int i = 0; i < DIRECTIONS; i++)
			{
				double angle = (i + (radius == 12 ? 0.5d : 0)) * Math.TAU / DIRECTIONS;
				Vec3 point = caster.position().add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
				@Nullable Vec3 feet = landing(level, caster, point, hazards);
				if (feet == null)
					continue;
				double score = score(level, caster, feet, enemies, allies);
				if (score > bestScore)
				{
					bestScore = score;
					best = feet;
				}
			}
		return best;
	}

	private static @Nullable Vec3 landing(ServerLevel level, LivingEntity caster, Vec3 point, List<AABB> hazards)
	{
		BlockPos center = BlockPos.containing(point);
		AABB bounds = caster.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO).
				minmax(caster.getBoundingBox().move(caster.position().scale(-1)));
		int margin = 2 + (int)Math.ceil(Math.max(bounds.getXsize(), bounds.getZsize()) / 2);
		if (!level.hasChunksAt(center.offset(-margin, 0, -margin), center.offset(margin, 0, margin)))
			return null;

		for (int i = 0; i <= MAX_HEIGHT_CHANGE * 2; i++)
		{
			int y = center.getY() + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
			Vec3 feet = new Vec3(point.x, y, point.z);
			double distance = caster.distanceToSqr(feet);
			if (distance < MIN_DISTANCE * MIN_DISTANCE - 1.0E-6d || distance > MAX_DISTANCE * MAX_DISTANCE + 1.0E-6d)
				continue;

			AABB box = bounds.move(feet);
			if (box.minY <= level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight() ||
					!level.getWorldBorder().isWithinBounds(box.minX, box.minZ) ||
					!level.getWorldBorder().isWithinBounds(box.maxX, box.maxZ) ||
					!safeBlocks(level, box) || !level.noCollision(caster, box) ||
					hazards.stream().anyMatch(box :: intersects) ||
					!level.getEntities(caster, box, entity -> entity instanceof LivingEntity && entity.isAlive()).isEmpty())
				continue;
			return feet;
		}
		return null;
	}

	private static boolean safeBlocks(ServerLevel level, AABB box)
	{
		AABB blocks = box.deflate(1.0E-5d).expandTowards(0, -1, 0);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(blocks.minX, blocks.minY, blocks.minZ),
				BlockPos.containing(blocks.maxX, blocks.maxY, blocks.maxZ)))
		{
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK) ||
					state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) ||
					state.is(Blocks.POWDER_SNOW) || state.is(Blocks.POINTED_DRIPSTONE) || state.is(BlockTags.CAMPFIRES) ||
					state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY))
				return false;
			if (pos.getY() < box.minY - 1.0E-5d && !state.isFaceSturdy(level, pos, Direction.UP))
				return false;
		}
		return true;
	}

	private static double score(ServerLevel level, LivingEntity caster, Vec3 feet, List<LivingEntity> enemies, List<LivingEntity> allies)
	{
		double separation = SEARCH_RANGE;
		@Nullable LivingEntity closest = null;
		for (LivingEntity enemy : enemies)
		{
			double distance = enemy.position().distanceTo(feet);
			if (distance < 3)
				return Double.NEGATIVE_INFINITY;
			if (distance < separation)
			{
				separation = distance;
				closest = enemy;
			}
		}

		double support = 0;
		for (LivingEntity ally : allies)
			support = Math.max(support, 5 - 0.5d * ally.position().distanceTo(feet));

		Vec3 eyes = feet.add(0, caster.getEyeHeight(), 0);
		boolean cover = closest != null && LoadedBlockShapes.clip(level, new ClipContext(eyes, closest.getEyePosition(),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)).
				filter(hit -> hit.getType() == HitResult.Type.BLOCK).isPresent();
		return separation + support + (cover ? 6 : 0) - Math.abs(feet.y - caster.getY());
	}
}
