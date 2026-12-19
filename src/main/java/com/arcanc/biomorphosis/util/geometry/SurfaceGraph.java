/**
 * @author ArcAnc
 * Created at: 18.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.geometry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

final class SurfaceGraph
{
	private static final int CELLS_PER_BLOCK = 8;
	private static final double CELL_SIZE = 1.0 / CELLS_PER_BLOCK;
	private static final Direction[] SUPPORT_DIRECTIONS = Direction.values();

	private final Function<BlockPos, Optional<VoxelShape>> collisionShapes;
	private final Predicate<BlockPos> supportAllowed;
	private final Map<BlockPos, Optional<VoxelShape>> shapes = new HashMap<>();
	private final Map<Cell, Boolean> occupied = new HashMap<>();
	private final Map<Cell, Boolean> surface = new HashMap<>();

	SurfaceGraph(Function<BlockPos, Optional<VoxelShape>> collisionShapes, Predicate<BlockPos> supportAllowed)
	{
		this.collisionShapes = collisionShapes;
		this.supportAllowed = supportAllowed;
	}

	Set<Cell> cellsNear(Vec3 point, Predicate<Vec3> connectable)
	{
		Set<Cell> result = new LinkedHashSet<>();
		int x0 = Mth.floor(point.x * CELLS_PER_BLOCK);
		int y0 = Mth.floor(point.y * CELLS_PER_BLOCK);
		int z0 = Mth.floor(point.z * CELLS_PER_BLOCK);
		for (int x = x0 - 4; x <= x0 + 4; x++)
			for (int y = y0 - 4; y <= y0 + 4; y++)
				for (int z = z0 - 4; z <= z0 + 4; z++)
				{
					Cell cell = new Cell(x, y, z);
					Vec3 center = cell.center();
					if (center.distanceToSqr(point) <= 0.25 && isSurface(cell) && connectable.test(center))
						result.add(cell);
				}
		return result;
	}

	List<Cell> neighbors(Cell cell)
	{
		List<Cell> result = new ArrayList<>(26);
		for (int dx = -1; dx <= 1; dx++)
			for (int dy = -1; dy <= 1; dy++)
				for (int dz = -1; dz <= 1; dz++)
				{
					if (dx == 0 && dy == 0 && dz == 0)
						continue;
					Cell neighbor = new Cell(cell.x + dx, cell.y + dy, cell.z + dz);
					if (isSurface(neighbor))
						result.add(neighbor);
				}
		return result;
	}

	private boolean isSurface(Cell cell)
	{
		return this.surface.computeIfAbsent(cell, key ->
		{
			if (shapeAt(key.block()).isEmpty() || isOccupied(key))
				return false;
			for (Direction direction : SUPPORT_DIRECTIONS)
			{
				Cell support = key.relative(direction);
				if (isSupport(support))
					return true;
			}
			for (int dx = -1; dx <= 1; dx++)
				for (int dy = -1; dy <= 1; dy++)
					for (int dz = -1; dz <= 1; dz++)
						if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 1 &&
								isSupport(new Cell(key.x + dx, key.y + dy, key.z + dz)))
							return true;
			return false;
		});
	}

	private boolean isSupport(Cell cell)
	{
		return isOccupied(cell) && this.supportAllowed.test(cell.block());
	}

	private boolean isOccupied(Cell cell)
	{
		return this.occupied.computeIfAbsent(cell, key ->
		{
			BlockPos block = key.block();
			return shapeAt(block).
					filter(shape -> !shape.isEmpty()).
					map(shape -> intersectsCell(shape, key, block)).
					orElse(false);
		});
	}

	private Optional<VoxelShape> shapeAt(BlockPos block)
	{
		return this.shapes.computeIfAbsent(block, this.collisionShapes);
	}

	private static boolean intersectsCell(VoxelShape shape, Cell cell, BlockPos block)
	{
		double minX = cell.x * CELL_SIZE - block.getX();
		double minY = cell.y * CELL_SIZE - block.getY();
		double minZ = cell.z * CELL_SIZE - block.getZ();
		VoxelShape cellShape = Shapes.box(minX, minY, minZ, minX + CELL_SIZE, minY + CELL_SIZE, minZ + CELL_SIZE);
		return Shapes.joinIsNotEmpty(shape, cellShape, BooleanOp.AND);
	}

	record Cell(int x, int y, int z)
	{
		private Cell relative(Direction direction)
		{
			return new Cell(this.x + direction.getStepX(), this.y + direction.getStepY(), this.z + direction.getStepZ());
		}

		BlockPos block()
		{
			return new BlockPos(
					Math.floorDiv(this.x, CELLS_PER_BLOCK),
					Math.floorDiv(this.y, CELLS_PER_BLOCK),
					Math.floorDiv(this.z, CELLS_PER_BLOCK));
		}

		Vec3 center()
		{
			return new Vec3((this.x + 0.5) * CELL_SIZE, (this.y + 0.5) * CELL_SIZE, (this.z + 0.5) * CELL_SIZE);
		}

		double distanceTo(Cell other)
		{
			int dx = this.x - other.x;
			int dy = this.y - other.y;
			int dz = this.z - other.z;
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
	}
}
