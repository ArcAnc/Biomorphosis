/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class BallisticSweep
{
	static final double RADIUS = 0.14;
	private static final double CAPTURE_RADIUS = 0.34;
	private static final double EPSILON = 1e-6;

	private final ServerLevel level;
	private final Vec3 from;
	private final Vec3 to;
	private final Vec3 delta;
	private final AABB bounds;
	private final List<Touch> touches = new ArrayList<>();
	private Optional<Hit> hit = Optional.empty();
	private Optional<Capture> capture = Optional.empty();

	private BallisticSweep(ServerLevel level, Vec3 from, Vec3 to)
	{
		this.level = level;
		this.from = from;
		this.to = to;
		this.delta = to.subtract(from);
		this.bounds = new AABB(from, to).inflate(RADIUS);
	}

	static Optional<BallisticSweep> scan(ServerLevel level, Vec3 from, Vec3 to, boolean flight, @Nullable BlockPos launcher)
	{
		var sweep = new BallisticSweep(level, from, to);
		if (!sweep.blocks(flight, launcher))
			return Optional.empty();
		sweep.objects();
		if (flight)
			sweep.entities();
		return Optional.of(sweep);
	}

	// Model coordinates in sixteenths of a block, measured from the base.
	static final double BARREL_LENGTH = (14.35 - 7.6) / 16;

	static Vec3 pivot(BlockPos pos)
	{
		return Vec3.atBottomCenterOf(pos).add(0, 7.6 / 16, 0);
	}

	static Vec3 muzzle(Vec3 pivot, Vec3 velocity)
	{
		return pivot.add(velocity.normalize().scale(BARREL_LENGTH));
	}

	static Vec3 receiverRim(BlockPos pos)
	{
		return Vec3.atBottomCenterOf(pos).add(0, 11.125 / 16, 0);
	}

	static Vec3 membrane(BlockPos pos)
	{
		return Vec3.atBottomCenterOf(pos).add(0, 5.0 / 16, 0);
	}

	private boolean blocks(boolean flight, @Nullable BlockPos launcher)
	{
		if (!this.level.isInWorldBounds(BlockPos.containing(this.to)) ||
				!this.level.getWorldBorder().isWithinBounds(BlockPos.containing(this.to)))
		{
			this.hit = Optional.of(new Hit(0, this.delta.normalize().reverse(), 0, Optional.empty()));
			return true;
		}
		for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.containing(this.bounds.minX - 0.25, this.bounds.minY - 1,
				this.bounds.minZ - 0.25), BlockPos.containing(this.bounds.maxX + 0.25, this.bounds.maxY, this.bounds.maxZ + 0.25)))
		{
			var chunk = this.level.getChunkSource().getChunkNow(cursor.getX() >> 4, cursor.getZ() >> 4);
			if (chunk == null)
				return false;
			var state = chunk.getBlockState(cursor);
			if (state.isAir() || cursor.equals(launcher) && state.getBlock() instanceof BioBallisticLauncherBlock)
				continue;
			BlockPos pos = cursor.immutable();
			if (flight && BioBallisticOrganBlock.isReceiver(state))
			{
				double time = new Geometries.Sphere(receiverRim(pos), CAPTURE_RADIUS).clip(this.from, this.to);
				if (time < this.capture.map(Capture :: time).orElse(Double.POSITIVE_INFINITY))
					this.capture = Optional.of(new Capture(time, pos));
			}
			for (var shape : state.getCollisionShape(this.level, pos).toAabbs())
			{
				var box = shape.move(pos).inflate(RADIUS);
				double time = fraction(box, this.from, this.to);
				if (Double.isFinite(time))
					hit(time, normal(box, time), 0, new InteractionParticipant.BlockView(pos, state));
			}
			if (!flight || state.getFluidState().isEmpty())
				continue;
			var fluid = state.getFluidState();
			double height = fluid.getOwnHeight();
			var box = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height, pos.getZ() + 1);
			double time = fraction(box.inflate(RADIUS), this.from, this.to);
			if (Double.isFinite(time))
				this.touches.add(new Touch(time, new InteractionParticipant.FluidView(pos, fluid)));
		}
		return true;
	}

	private void objects()
	{
		var objects = WorldObjectManager.get(this.level);
		for (var snapshot : objects.query(this.bounds))
		{
			if (!objects.isActive(snapshot.id()) || !(snapshot.object() instanceof WorldObject.Raytraceable object))
				continue;
			var geometry = object.geometry();
			double time = firstOverlap(geometry);
			if (!Double.isFinite(time))
				continue;
			var view = new InteractionParticipant.ObjectView(snapshot.id(), snapshot.revision(), object.type(),
					object instanceof VesselObject vessel ? Optional.of(vessel.profile()) : Optional.empty(),
					object instanceof VesselObject vessel ? Set.copyOf(vessel.tissue().tags()) : Set.of(), object instanceof WorldObject.Damageable);
			hit(time, normal(geometry.bounds().inflate(RADIUS), time), 0, view);
		}
	}

	private double firstOverlap(ObjectGeometry geometry)
	{
		if (!geometry.overlapsCapsule(this.from, this.to, RADIUS))
			return Double.POSITIVE_INFINITY;
		double lower = 0;
		double upper = 1;
		for (int iteration = 0; iteration < 10; iteration++)
		{
			double middle = (lower + upper) * 0.5;
			if (geometry.overlapsCapsule(this.from, this.from.lerp(this.to, middle), RADIUS))
				upper = middle;
			else
				lower = middle;
		}
		return upper;
	}

	private void entities()
	{
		for (Entity entity : this.level.getEntities((Entity)null, this.bounds.inflate(4), e -> e.isAlive() && !e.isSpectator() &&
				(e.isPickable() || e instanceof Projectile)))
		{
			var box = entity.getBoundingBox().inflate(RADIUS);
			var motion = entity.position().subtract(entity.xo, entity.yo, entity.zo);
			if (motion.lengthSqr() > 16)
				motion = Vec3.ZERO;
			double time = fraction(box, this.from.add(motion), this.to);
			if (!Double.isFinite(time))
				continue;
			var velocity = entity.getDeltaMovement();
			hit(time, normal(box, this.from.add(motion).lerp(this.to, time), this.delta.subtract(motion)),
					Math.min(3, velocity.length()), new InteractionParticipant.EntityView(
					entity.getUUID(), entity.getType().builtInRegistryHolder(), velocity));
		}
	}

	private void hit(double time, Vec3 normal, double speed, InteractionParticipant participant)
	{
		if (time < this.hit.map(Hit :: time).orElse(Double.POSITIVE_INFINITY))
			this.hit = Optional.of(new Hit(time, normal, speed, Optional.of(participant)));
	}

	private Vec3 normal(AABB box, double time)
	{
		return normal(box, this.from.lerp(this.to, time), this.delta);
	}

	private static Vec3 normal(AABB box, Vec3 point, Vec3 delta)
	{
		if (Math.abs(point.y - box.maxY) < EPSILON && delta.y < 0)
			return new Vec3(0, 1, 0);
		if (Math.abs(point.y - box.minY) < EPSILON && delta.y > 0)
			return new Vec3(0, -1, 0);
		if (Math.abs(point.x - box.minX) < EPSILON && delta.x > 0)
			return new Vec3(-1, 0, 0);
		if (Math.abs(point.x - box.maxX) < EPSILON && delta.x < 0)
			return new Vec3(1, 0, 0);
		if (Math.abs(point.z - box.minZ) < EPSILON && delta.z > 0)
			return new Vec3(0, 0, -1);
		if (Math.abs(point.z - box.maxZ) < EPSILON && delta.z < 0)
			return new Vec3(0, 0, 1);
		return delta.normalize().reverse();
	}

	private static double fraction(AABB box, Vec3 from, Vec3 to)
	{
		if (box.contains(from))
			return 0;
		if (from.equals(to))
			return Double.POSITIVE_INFINITY;
		return box.clip(from, to).map(point -> Math.sqrt(from.distanceToSqr(point) / from.distanceToSqr(to))).
				orElseGet(() -> box.contains(to) ? 1d : Double.POSITIVE_INFINITY);
	}

	Optional<Hit> hit()
	{
		return this.hit;
	}

	Optional<Capture> capture()
	{
		return this.capture.filter(receiver -> receiver.time() <= this.hit.map(Hit :: time).orElse(1d));
	}

	List<Touch> touches()
	{
		return this.touches;
	}

	record Hit(double time, Vec3 normal, double extraSpeed, Optional<InteractionParticipant> participant)
	{
	}

	record Capture(double time, BlockPos pos)
	{
	}

	record Touch(double time, InteractionParticipant participant)
	{
	}
}
