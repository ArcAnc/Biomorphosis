/**
 * @author ArcAnc
 * Created at: 18.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.geometry;

import com.arcanc.biomorphosis.util.geometry.SurfaceGraph.Cell;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Finds candidate paths along block collision shapes on a sub-block grid.
 */
public final class SurfacePathFinder
{
	private final SurfaceGraph graph;
	private final BiPredicate<Vec3, Vec3> clear;
	private int remainingVisits;

	private SurfacePathFinder(Function<BlockPos, Optional<VoxelShape>> collisionShapes, Predicate<BlockPos> supportAllowed,
	                          BiPredicate<Vec3, Vec3> clear, int maxVisitedNodes)
	{
		this.graph = new SurfaceGraph(collisionShapes, supportAllowed);
		this.clear = clear;
		this.remainingVisits = maxVisitedNodes;
	}

	/**
	 * Connects exact world-space waypoints to the surface grid and checks the clearance of every traversed edge.
	 * The visit limit is shared across all waypoint pairs.
	 *
	 * @param anchors at least two world-space points
	 * @param collisionShapes synchronous source of local block shapes. Use an empty optional for an
	 *                        unavailable block and {@code Optional.of(Shapes.empty())} for traversable air
	 * @param supportAllowed selects the blocks a surface route may use for support
	 * @param clear tests clearance between each pair of connected points
	 * @param maxVisitedNodes positive limit on queue entries examined across all segments
	 * @return immutable world-space points, or an empty list if no route is found within the budget
	 */
	public static List<Vec3> findAnchoredPath(List<Vec3> anchors, Function<BlockPos, Optional<VoxelShape>> collisionShapes,
	                                          Predicate<BlockPos> supportAllowed, BiPredicate<Vec3, Vec3> clear, int maxVisitedNodes)
	{
		if (anchors.size() < 2 || maxVisitedNodes <= 0)
			throw new IllegalArgumentException("A bounded surface search requires at least two anchors");
		SurfacePathFinder search = new SurfacePathFinder(collisionShapes, supportAllowed, clear, maxVisitedNodes);
		List<Vec3> path = new ArrayList<>();
		path.add(anchors.getFirst());
		for (int index = 1; index < anchors.size(); index++)
		{
			Vec3 from = anchors.get(index - 1);
			Vec3 to = anchors.get(index);
			if (search.remainingVisits == 0)
				return List.of();
			Set<Cell> starts = search.graph.cellsNear(from, point -> clear.test(from, point));
			Set<Cell> goals = search.graph.cellsNear(to, point -> clear.test(point, to));
			List<Cell> cells = search.findSegment(starts, goals, cell -> cell.center().distanceTo(from) * 8,
					cell -> cell.center().distanceTo(to) * 8);
			if (cells.isEmpty())
				return List.of();
			for (Cell cell : cells)
				if (!path.getLast().equals(cell.center()))
					path.add(cell.center());
			if (!path.getLast().equals(to))
				path.add(to);
		}
		return List.copyOf(path);
	}

	private List<Cell> findSegment(Set<Cell> starts, Set<Cell> goals,
	                               ToDoubleFunction<Cell> startCost, ToDoubleFunction<Cell> endCost)
	{
		if (starts.isEmpty() || goals.isEmpty())
			return List.of();

		PriorityQueue<QueueEntry> open = new PriorityQueue<>(Comparator.comparingDouble(QueueEntry::estimatedCost));
		Map<Cell, Double> costs = new HashMap<>();
		Map<Cell, Cell> parents = new HashMap<>();
		GoalBounds bounds = GoalBounds.of(goals);

		for (Cell start : starts)
		{
			double initialCost = startCost.applyAsDouble(start);
			costs.put(start, initialCost);
			open.add(new QueueEntry(start, initialCost + bounds.distanceTo(start)));
		}

		@Nullable Cell best = null;
		double bestCost = Double.POSITIVE_INFINITY;
		while (!open.isEmpty() && this.remainingVisits > 0)
		{
			this.remainingVisits--;
			QueueEntry entry = open.remove();
			Cell current = entry.cell();
			double cost = costs.get(current);
			if (entry.estimatedCost() > cost + bounds.distanceTo(current) + MathHelper.STANDARD_EPSILON)
				continue;
			if (entry.estimatedCost() >= bestCost)
				break;
			if (goals.contains(current))
			{
				double total = cost + endCost.applyAsDouble(current);
				if (total < bestCost)
				{
					best = current;
					bestCost = total;
				}
				if (total == cost)
					break;
			}

			for (Cell neighbor : this.graph.neighbors(current))
			{
				double newCost = cost + current.distanceTo(neighbor);
				if (newCost >= costs.getOrDefault(neighbor, Double.POSITIVE_INFINITY) ||
						!this.clear.test(current.center(), neighbor.center()))
					continue;
				costs.put(neighbor, newCost);
				parents.put(neighbor, current);
				open.add(new QueueEntry(neighbor, newCost + bounds.distanceTo(neighbor)));
			}
		}
		return best == null ? List.of() : reconstructPath(best, parents);
	}

	private static List<Cell> reconstructPath(Cell end, Map<Cell, Cell> parents)
	{
		List<Cell> path = new ArrayList<>();
		for (@Nullable Cell current = end; current != null; current = parents.get(current))
			path.add(current);
		Collections.reverse(path);
		return path;
	}

	private record QueueEntry(Cell cell, double estimatedCost)
	{
	}

	private record GoalBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ)
	{
		private static GoalBounds of(Set<Cell> goals)
		{
			int minX = Integer.MAX_VALUE;
			int minY = Integer.MAX_VALUE;
			int minZ = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE;
			int maxY = Integer.MIN_VALUE;
			int maxZ = Integer.MIN_VALUE;
			for (Cell goal : goals)
			{
				minX = Math.min(minX, goal.x());
				minY = Math.min(minY, goal.y());
				minZ = Math.min(minZ, goal.z());
				maxX = Math.max(maxX, goal.x());
				maxY = Math.max(maxY, goal.y());
				maxZ = Math.max(maxZ, goal.z());
			}
			return new GoalBounds(minX, minY, minZ, maxX, maxY, maxZ);
		}

		private double distanceTo(Cell cell)
		{
			double dx = Math.max(0, Math.max((double)this.minX - cell.x(), (double)cell.x() - this.maxX));
			double dy = Math.max(0, Math.max((double)this.minY - cell.y(), (double)cell.y() - this.maxY));
			double dz = Math.max(0, Math.max((double)this.minZ - cell.z(), (double)cell.z() - this.maxZ));
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
	}
}
