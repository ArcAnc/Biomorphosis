/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.Ziris;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class SquadFormationPlan
{
	private static final int REFRESH_INTERVAL = 16;
	private static final int[] HEIGHT_OFFSETS = {0, 1, -1, 2, -2};

	private final UUID owner;
	private final int slot;
	private final SquadOrders.Kind kind;
	private final SquadRoutes routes;
	private final Vec3 facing;
	private final Map<ResourceKey<Level>, Plan> dimensions = new HashMap<>();

	SquadFormationPlan(UUID owner, int slot, SquadOrders.Kind kind, SquadRoutes routes, Vec3 facing)
	{
		this.owner = owner;
		this.slot = slot;
		this.kind = kind;
		this.routes = routes;
		this.facing = facing;
	}

	@Nullable
	BlockPos target(ServerLevel level, Mob member, Vec3 destination)
	{
		if (this.kind == SquadOrders.Kind.FREE)
			return null;
		Plan plan = this.dimensions.computeIfAbsent(level.dimension(), dimension -> new Plan(this.facing));
		if (level.getGameTime() >= plan.refreshAt)
			refresh(level, destination, plan);
		BlockPos target = plan.targets.get(member.getUUID());
		return target != null && BlockHelper.isBlockAvailable(level, target) ? target : null;
	}

	private void refresh(ServerLevel level, Vec3 destination, Plan plan)
	{
		plan.refreshAt = level.getGameTime() + REFRESH_INTERVAL;
		plan.targets.clear();
		SwarmSquads squads = SwarmSquads.get(level);
		List<Mob> ground = new ArrayList<>();
		List<Mob> air = new ArrayList<>();
		double groundHeight = 0;
		for (UUID id : squads.members(this.owner, this.slot))
		{
			if (!(level.getEntity(id) instanceof Mob mob) || !mob.isAlive() || mob.isNoAi() || !SwarmOwnership.isOwnedBy(mob, this.owner))
				continue;
			if (mob instanceof Ziris)
				air.add(mob);
			else
			{
				ground.add(mob);
				groundHeight = Math.max(groundHeight, mob.getBbHeight());
			}
		}

		if (ground.size() + air.size() < 2)
			return;
		SquadFormation formation = squads.formation(this.owner, this.slot);
		layout(level, ground, destination, false, formation, plan.ground, plan.targets);
		layout(level, air, destination.add(0, Math.max(1.5, groundHeight + 1), 0), true, formation, plan.air, plan.targets);
	}

	private void layout(ServerLevel level, List<Mob> members, Vec3 destination, boolean flying, SquadFormation formation,
						Lane lane, Map<UUID, BlockPos> targets)
	{
		if (members.isEmpty())
			return;

		Vec3 centroid = Vec3.ZERO;
		double width = 0;
		for (Mob mob : members)
		{
			centroid = centroid.add(mob.position());
			AABB box = mob.getBoundingBox();
			width = Math.max(width, Math.max(box.getXsize(), box.getZsize()));
		}
		centroid = centroid.scale(1.0 / members.size());

		BlockPos center;
		if (this.kind == SquadOrders.Kind.HOLD)
		{
			if (lane.holdCenter == null)
				lane.holdCenter = BlockPos.containing(centroid);
			center = lane.holdCenter;
		}
		else
		{
			Vec3 toward = flatDirection(centroid, destination);
			if (toward.lengthSqr() > 0 && (!lane.hasHeading || centroid.distanceToSqr(destination) > 36))
			{
				lane.heading = toward;
				lane.hasHeading = true;
			}
			if (this.kind == SquadOrders.Kind.FOLLOW)
				destination = destination.subtract(lane.heading.scale(2.5));
			BlockPos goal = BlockPos.containing(destination);
			center = goal;
			if (centroid.distanceToSqr(destination) > 25)
			{
				Vec3 groupPosition = centroid;
				Mob reference = members.stream().min(Comparator.comparingDouble(mob -> mob.distanceToSqr(groupPosition))).orElseThrow();
				center = this.routes.formationAnchor(level, reference, goal);
				if (centroid.distanceToSqr(Vec3.atBottomCenterOf(center)) > 81)
					return;
			}
		}

		if (!BlockHelper.isBlockAvailable(level, center))
			return;
		members.sort(Comparator.comparing(Mob :: getUUID));
		Vec3 side = new Vec3(-lane.heading.z, 0, lane.heading.x);
		Vec3 centerPoint = Vec3.atBottomCenterOf(center);
		Set<BlockPos> reserved = new HashSet<>();
		for (int index = 0; index < members.size(); index++)
		{
			Vec3 offset = formation.offset(index, members.size(), width + 1.15);
			BlockPos column = BlockPos.containing(centerPoint.add(side.scale(offset.x)).add(lane.heading.scale(offset.z)));
			Mob mob = members.get(index);
			for (int height : HEIGHT_OFFSETS)
			{
				BlockPos candidate = column.above(height);
				if (!reserved.contains(candidate) && canStand(level, mob, candidate, flying))
				{
					reserved.add(candidate);
					targets.put(mob.getUUID(), candidate);
					break;
				}
			}
		}
	}

	private static boolean canStand(ServerLevel level, Mob mob, BlockPos pos, boolean flying)
	{
		if (!BlockHelper.isBlockAvailable(level, pos) || !level.getWorldBorder().isWithinBounds(pos))
			return false;
		if (!flying && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP))
			return false;

		AABB box = mob.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(mob.position()));
		return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight() &&
				level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)) &&
				level.getWorldBorder().isWithinBounds(box) && level.noBlockCollision(mob, box) && !level.containsAnyLiquid(box);
	}

	private static Vec3 flatDirection(Vec3 from, Vec3 to)
	{
		return new Vec3(to.x - from.x, 0, to.z - from.z).normalize();
	}

	private static final class Plan
	{
		private final Lane ground;
		private final Lane air;
		private final Map<UUID, BlockPos> targets = new HashMap<>();
		private long refreshAt;

		private Plan(Vec3 facing)
		{
			this.ground = new Lane(facing);
			this.air = new Lane(facing);
		}
	}

	private static final class Lane
	{
		private Vec3 heading;
		private boolean hasHeading;
		private @Nullable BlockPos holdCenter;

		private Lane(Vec3 heading)
		{
			this.heading = heading;
		}
	}
}
