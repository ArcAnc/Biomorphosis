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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Shares route nodes while leaving path ownership and obstacle recovery to each mob. */
final class SquadRoutes
{
	private static final int ROUTE_INTERVAL = 45;
	private static final int FAILED_ROUTE_INTERVAL = 80;
	private static final int LOOKAHEAD_NODES = 3;
	private static final float GROUND_ROUTE_RANGE = 48.0f;

	private final UUID owner;
	private final int slot;
	private final Map<ResourceKey<Level>, Routes> dimensions = new HashMap<>();

	SquadRoutes(UUID owner, int slot)
	{
		this.owner = owner;
		this.slot = slot;
	}

	SquadOrders.RouteHint hint(ServerLevel level, Mob member, BlockPos destination)
	{
		Route route = route(level, member, destination);

		if (route.leader != null && route.leader.equals(member.getUUID()) && route.path != null &&
				route.destination.equals(destination) && route.path.getNextNodeIndex() == 0 &&
				route.path.getNodePos(0).distSqr(member.blockPosition()) <= 4)
			return new SquadOrders.RouteHint(destination, route.path);
		return new SquadOrders.RouteHint(waypoint(member, destination, route.nodes), null);
	}

	BlockPos formationAnchor(ServerLevel level, Mob reference, BlockPos destination)
	{
		return waypoint(reference, destination, route(level, reference, destination).nodes);
	}

	private Route route(ServerLevel level, Mob member, BlockPos destination)
	{
		boolean flying = member instanceof Ziris;
		Routes routes = this.dimensions.computeIfAbsent(level.dimension(), dimension -> new Routes());
		Route route = flying ? routes.air : routes.ground;
		long now = level.getGameTime();
		if (now >= route.refreshAt || route.destination.distSqr(destination) >= 9 && now >= route.refreshAt - ROUTE_INTERVAL + 15)
			rebuild(level, destination, flying, now, route);

		return route;
	}

	private void rebuild(ServerLevel level, BlockPos destination, boolean flying, long now, Route route)
	{
		route.destination = destination.immutable();
		route.leader = null;
		route.path = null;
		route.nodes = List.of();
		Mob leader = null;
		double closest = Double.POSITIVE_INFINITY;
		Vec3 target = Vec3.atBottomCenterOf(destination);
		for (UUID id : SwarmSquads.get(level).members(this.owner, this.slot))
		{
			if (!(level.getEntity(id) instanceof Mob mob) || !mob.isAlive() || mob.isNoAi() ||
					(mob instanceof Ziris) != flying || !SwarmOwnership.isOwnedBy(mob, this.owner))
				continue;
			double distance = mob.distanceToSqr(target);
			if (distance > 2.25 && distance < closest)
			{
				leader = mob;
				closest = distance;
			}
		}

		// Planning must not change the leader's active navigation target.
		Path path = leader == null ? null : planPath(level, leader, destination, flying);
		if (path == null || path.getNodeCount() <= 1)
		{
			route.refreshAt = now + FAILED_ROUTE_INTERVAL;
			return;
		}

		List<BlockPos> nodes = new ArrayList<>(path.getNodeCount());
		for (int index = 0; index < path.getNodeCount(); index++)
		{
			BlockPos node = path.getNodePos(index);
			if (!BlockHelper.isBlockAvailable(level, node))
				break;
			nodes.add(node);
		}
		if (nodes.isEmpty())
		{
			route.refreshAt = now + FAILED_ROUTE_INTERVAL;
			return;
		}

		route.refreshAt = now + ROUTE_INTERVAL;
		route.nodes = List.copyOf(nodes);
		if (nodes.size() == path.getNodeCount())
		{
			route.leader = leader.getUUID();
			route.path = path;
		}
	}

	private static @Nullable Path planPath(ServerLevel level, Mob leader, BlockPos destination, boolean flying)
	{
		if (flying)
			return new FlyingPathNavigation(leader, level).createPath(destination, 0);

		GroundPathNavigation planner = new GroundRoutePlanner(leader, level);
		SquadPathCosts previous = SquadPathCosts.preferLand(leader);
		try
		{
			return planner.createPath(destination, 0);
		}
		finally
		{
			previous.restore(leader);
		}
	}

	private static final class GroundRoutePlanner extends GroundPathNavigation
	{
		private GroundRoutePlanner(Mob mob, ServerLevel level)
		{
			super(mob, level);
			setCanFloat(true);
			setMaxVisitedNodesMultiplier(2.0f);
		}

		@Override
		protected @Nullable Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy)
		{
			float range = (float) Math.max(GROUND_ROUTE_RANGE, this.mob.getAttributeValue(Attributes.FOLLOW_RANGE));
			return super.createPath(targets, regionOffset, offsetUpward, accuracy, range);
		}
	}

	private static BlockPos waypoint(Mob member, BlockPos destination, List<BlockPos> nodes)
	{
		if (nodes.size() <= LOOKAHEAD_NODES || member.distanceToSqr(Vec3.atBottomCenterOf(destination)) < 16)
			return destination;

		int nearby = -1;
		double closest = 25;
		for (int index = 0; index < nodes.size(); index++)
		{
			double distance = member.distanceToSqr(Vec3.atBottomCenterOf(nodes.get(index)));
			if (distance <= closest)
			{
				nearby = index;
				closest = distance;
			}
		}

		if (nearby < 0 || nearby + LOOKAHEAD_NODES >= nodes.size() - 1)
			return destination;
		return nodes.get(nearby + LOOKAHEAD_NODES);
	}

	private static final class Routes
	{
		private final Route ground = new Route();
		private final Route air = new Route();
	}

	private static final class Route
	{
		private BlockPos destination = BlockPos.ZERO;
		private long refreshAt;
		private @Nullable UUID leader;
		private @Nullable Path path;
		private List<BlockPos> nodes = List.of();
	}
}
