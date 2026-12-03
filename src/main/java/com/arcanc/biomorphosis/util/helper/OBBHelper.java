/**
 * @author ArcAnc
 * Created at: 29.09.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.helper;


import com.arcanc.biomorphosis.content.entity.hitbox.IOrientedHitbox;
import com.arcanc.biomorphosis.content.entity.hitbox.IOrientedQueryBounds;
import com.arcanc.biomorphosis.content.entity.hitbox.OBB;
import com.arcanc.biomorphosis.content.entity.hitbox.OrientedHitboxes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class OBBHelper
{
	public static final double CONTACT_EPSILON = 1.0e-7;
	public static final double VELOCITY_EPSILON = 1.0e-12;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final double MAX_TURN_STEP = 1.0;
	private static final double MAX_CORNER_STEP = 0.02;
	
	private static Vec3[] axes(OBB a, OBB b)
	{
	    return new Vec3[]
			    {
							UP,
					    a.right(),
					    a.forward(),
					    b.right(),
					    b.forward()
					};
	}
	
	public static boolean intersects(OBB a, OBB b)
	{
	    Vec3 delta = b.center().subtract(a.center());
	    for (Vec3 axis : axes(a, b))
	        if (Math.abs(delta.dot(axis)) >= a.radius(axis) + b.radius(axis) - CONTACT_EPSILON)
	            return false;
	    return true;
	}

	public static float limitYaw(Entity entity, OBB current, float requested)
	{
		if (!Float.isFinite(requested))
			return current.yaw();
		float turn = Mth.wrapDegrees(requested - current.yaw());
		if (turn == 0 || entity.noPhysics)
			return requested;

		Vec3 center = current.center();
		double radius = Math.hypot(current.halfWidth(), current.halfLength());
		AABB clearance = new AABB(center.x - radius, center.y - current.halfHeight(), center.z - radius,
				center.x + radius, center.y + current.halfHeight(), center.z + radius);
		Level level = entity.level();
		List<OBB> obstacles = new ArrayList<>();
		for (VoxelShape shape : level.getBlockCollisions(entity, clearance))
			addShape(obstacles, shape, clearance);
		if (level.getWorldBorder().isInsideCloseToBorder(entity, clearance))
			addShape(obstacles, level.getWorldBorder().getCollisionShape(), clearance);
		if (obstacles.isEmpty())
			return requested;

		// Recover if a teleport or a newly placed block put the body in a wall.
		if (overlaps(current, obstacles))
			return overlaps(withYaw(current, requested), obstacles) ? current.yaw() : requested;

		int steps = (int) Math.ceil(Math.max(Math.abs(turn) / MAX_TURN_STEP,
				radius * Math.toRadians(Math.abs(turn)) / MAX_CORNER_STEP));
		float safe = current.yaw();
		for (int step = 1; step <= steps; step++)
		{
			float candidate = current.yaw() + turn * step / steps;
			if (overlaps(withYaw(current, candidate), obstacles))
			{
				for (int iteration = 0; iteration < 8; iteration++)
				{
					float middle = safe + (candidate - safe) * 0.5f;
					if (overlaps(withYaw(current, middle), obstacles))
						candidate = middle;
					else
						safe = middle;
				}
				return safe;
			}
			safe = candidate;
		}
		return requested;
	}

	private static OBB withYaw(OBB box, float yaw)
	{
		return new OBB(box.center(), box.halfWidth(), box.halfHeight(), box.halfLength(), yaw);
	}

	private static boolean overlaps(OBB box, List<OBB> obstacles)
	{
		for (OBB obstacle : obstacles)
			if (intersects(box, obstacle))
				return true;
		return false;
	}

	public static boolean isEyeInWall(Entity entity, OBB body)
	{
		if (entity.noPhysics)
			return false;
		OBB eye = new OBB(new Vec3(body.center().x, entity.getEyeY(), body.center().z),
				body.halfWidth(), 0.5E-6, body.halfLength(), body.yaw());
		Level level = entity.level();
		AABB bounds = eye.enclosingAABB();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
				BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
		{
			if (!BlockHelper.isBlockAvailable(level, pos))
				continue;
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || !state.isSuffocating(level, pos))
				continue;
			for (AABB shape : state.getCollisionShape(level, pos).toAabbs())
				if (eye.intersects(shape.move(pos)))
					return true;
		}
		return false;
	}
	
	public static double sweep(
			OBB moving,
			OBB obstacle,
			Vec3 movement)
	{
		Vec3 delta = obstacle.center().
				subtract(moving.center());
		
		double enter = Double.NEGATIVE_INFINITY;
		double exit = Double.POSITIVE_INFINITY;
		boolean initiallyOverlapping = true;
		
		for (Vec3 axis : axes(moving, obstacle))
		{
			double separation = delta.dot(axis);
			
			double radius =
					moving.radius(axis) +
							obstacle.radius(axis);
			double gap = Math.abs(separation) - radius;
			
			double speed = movement.dot(axis);
			
			if (Math.abs(speed) < VELOCITY_EPSILON)
			{
				if (gap >= -CONTACT_EPSILON)
					return 1.0;
				
				continue;
			}

			if (gap >= -CONTACT_EPSILON)
			{
				initiallyOverlapping = false;
				if (separation * speed <= 0.0)
					return 1.0;
			}
			
			double t0 = (separation - radius) / speed;
			double t1 = (separation + radius) / speed;
			
			double axisEnter = Math.min(t0, t1);
			double axisExit = Math.max(t0, t1);
			
			enter = Math.max(enter, axisEnter);
			exit = Math.min(exit, axisExit);
			
			if (enter >= exit)
				return 1.0;
		}
		
		if (exit <= 0.0)
			return 1.0;
		
		if (enter >= 1.0)
			return 1.0;
		
		if (enter < 0.0 && initiallyOverlapping)
			return 1.0;
		
		return Math.max(0.0, enter);
	}
	
	public static boolean hasOrientedCollider(Entity entity, Level level, AABB swept)
	{
	    return entity != null && level instanceof IOrientedQueryBounds bounds &&
			    bounds.biomorphosis$orientedReach() > 0 &&
			    !level.getEntities(entity, swept.inflate(CONTACT_EPSILON),
					    other -> other instanceof IOrientedHitbox &&
					EntitySelector.NO_SPECTATORS.test(other) && entity.canCollideWith(other)).isEmpty();
	}
	
	public static Vec3 collide(Entity entity,
	                       Vec3 movement,
	                       AABB collisionBox,
	                       Level level,
	                       List<VoxelShape> potentialEntityHits)
	{
	    OBB box = OrientedHitboxes.box(entity);
			
	    box = box.move(collisionBox.getCenter().subtract(box.enclosingAABB().getCenter()));
	    AABB swept = box.enclosingAABB().expandTowards(movement).inflate(CONTACT_EPSILON);
	    List<OBB> obstacles = new ArrayList<>();
	    List<Entity> candidates = level.getEntities(entity, swept,
	            EntitySelector.NO_SPECTATORS.and(entity::canCollideWith));
	    for (Entity candidate : candidates)
	        obstacles.add(OrientedHitboxes.box(candidate));
			
	    for (VoxelShape shape : potentialEntityHits)
	    {
	        if (!shape.isEmpty() && candidates.stream().noneMatch(e -> e.getBoundingBox().equals(shape.bounds())))
	            addShape(obstacles, shape, swept);
	    }
	    for (VoxelShape shape : level.getBlockCollisions(entity, swept))
	        addShape(obstacles, shape, swept);
	    if (level.getWorldBorder().isInsideCloseToBorder(entity, swept))
	        addShape(obstacles, level.getWorldBorder().getCollisionShape(), swept);
	    return resolve(box, movement, obstacles);
	}
	
	private static void addShape(List<OBB> obstacles, VoxelShape shape, AABB swept)
	{
	    for (AABB part : shape.toAabbs())
	    {
	        if (part.intersects(swept))
					obstacles.add(OBB.fromAABB(part.intersect(swept)));
	    }
	}
	
	public static Vec3 resolve(OBB box, Vec3 requested, List<OBB> obstacles)
	{
	    double y = limit(box, new Vec3(0, requested.y, 0), obstacles).y;
	    box = box.move(0, y, 0);
	    double x = requested.x, z = requested.z;
	    if (Math.abs(x) < Math.abs(z))
	    {
	        z = limit(box, new Vec3(0, 0, z), obstacles).z;
	        box = box.move(0, 0, z);
	        x = limit(box, new Vec3(x, 0, 0), obstacles).x;
	    }
	    else
	    {
	        x = limit(box, new Vec3(x, 0, 0), obstacles).x;
	        box = box.move(x, 0, 0);
	        z = limit(box, new Vec3(0, 0, z), obstacles).z;
	    }
	    return new Vec3(x, y, z);
	}
	
	private static Vec3 limit(OBB box, Vec3 movement, List<OBB> obstacles)
	{
	    if (movement.lengthSqr() == 0)
				return movement;
	    double fraction = 1;
	    for (OBB obstacle : obstacles)
	        fraction = Math.min(fraction, sweep(box, obstacle, movement));
	    return fraction == 1 ? movement : movement.scale(fraction);
	}
}
