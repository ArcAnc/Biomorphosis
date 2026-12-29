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
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class BallisticSweep
{
	static final double RADIUS = 0.14;
	private static final double CAPTURE_RADIUS = 0.34;
	private static final double EPSILON = 1e-6;

	private final Level level;
	private final Vec3 from;
	private final Vec3 to;
	private final Vec3 delta;
	private final AABB bounds;
	private final List<Touch> touches = new ArrayList<>();
	private Optional<Hit> hit = Optional.empty();
	private Optional<Capture> capture = Optional.empty();

	private BallisticSweep(Level level, Vec3 from, Vec3 to)
	{
		this.level = level;
		this.from = from;
		this.to = to;
		this.delta = to.subtract(from);
		this.bounds = new AABB(from, to).inflate(RADIUS);
	}

	static Optional<BallisticSweep> scan(ServerLevel level, Vec3 from, Vec3 to, boolean flight, @Nullable BlockPos launcher)
	{
		BallisticSweep sweep = new BallisticSweep(level, from, to);
		if (!sweep.blocks(flight, launcher))
			return Optional.empty();
		WorldObjectManager objects = WorldObjectManager.get(level);
		for (WorldObjectSnapshot snapshot : objects.query(sweep.bounds))
			if (objects.isActive(snapshot.id()))
				sweep.object(snapshot);
		if (flight)
			sweep.entities();
		return Optional.of(sweep);
	}

	// Model coordinates in sixteenths of a block, measured from the base.
	static final double BARREL_LENGTH = (14.35 - 7.6) / 16;

	public static Vec3 pivot(BlockPos pos)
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

	public enum Outcome
	{
		RECEIVER, IMPACT, FRAGILE, PORTAL, UNLOADED, LIMIT
	}

	public record Prediction(List<Vec3> points, Outcome outcome, Optional<BlockPos> receiver, double normalSpeed)
	{
		public Prediction(List<Vec3> points, Outcome outcome, Optional<BlockPos> receiver)
		{
			this(points, outcome, receiver, 0);
		}

		public Prediction
		{
			points = List.copyOf(points);
		}
	}

	/** Predict the first impact in loaded terrain. Moving actors and other flights can still intercept a shot. */
	public static List<Vec3> preview(Level level, BlockPos launcher, Vec3 velocity, boolean phase,
									 Function<AABB, List<WorldObjectSnapshot>> objects)
	{
		return predict(level, launcher, velocity, phase, objects).points();
	}

	public static Prediction predict(Level level, BlockPos launcher, Vec3 velocity, boolean phase,
									 Function<AABB, List<WorldObjectSnapshot>> objects)
	{
		ArrayList<Vec3> points = new ArrayList<Vec3>();
		Vec3 from = muzzle(pivot(launcher), velocity);
		points.add(from);
		for (int tick = 0; tick < 100; tick++)
		{
			Vec3 to = from.add(velocity);
			BallisticSweep sweep = new BallisticSweep(level, from, to);
			if (!sweep.blocks(true, tick == 0 ? launcher : null))
				return new Prediction(points, Outcome.UNLOADED, Optional.empty());
			for (WorldObjectSnapshot snapshot : objects.apply(sweep.bounds))
				sweep.object(snapshot);
			Optional<BallisticSweep.Capture> capture = velocity.y <= 0 ? sweep.capture() : Optional.<Capture>empty();
			double stop = capture.map(Capture :: time).orElseGet(() -> sweep.hit.map(Hit :: time).orElse(1d));
			Vec3 end = from.lerp(to, stop);
			if (phase)
			{
				Optional<Vec3> entry = portalEntry(level, from, end);
				if (entry.isPresent())
				{
					points.add(entry.get());
					return new Prediction(points, Outcome.PORTAL, Optional.empty());
				}
			}
			points.add(end);
			if (capture.isPresent())
				return new Prediction(points, Outcome.RECEIVER, capture.map(Capture :: pos));
			if (sweep.hit.isPresent())
			{
				InteractionParticipant target = sweep.hit.get().participant().orElse(null);
				boolean fragile = target instanceof InteractionParticipant.BlockView block &&
						block.state().is(com.arcanc.biomorphosis.data.tags.base.BioBlockTags.BALLISTIC_FRAGILE) && !block.state().hasBlockEntity();
				return new Prediction(points, fragile ? Outcome.FRAGILE : Outcome.IMPACT, Optional.empty(),
						Math.max(0, -velocity.dot(sweep.hit.get().normal())));
			}
			from = to;
			velocity = BallisticMedium.nextVelocity(velocity);
		}
		return new Prediction(points, Outcome.LIMIT, Optional.empty());
	}

	static Optional<Vec3> portalEntry(Level level, Vec3 from, Vec3 to)
	{
		int steps = Math.max(1, (int)Math.ceil(from.distanceTo(to) * 3));
		for (int i = 0; i <= steps; i++)
		{
			Vec3 point = from.lerp(to, (double)i / steps);
			BlockPos pos = BlockPos.containing(point);
			if (LoadedBlockShapes.state(level, pos).filter(state -> state.is(Blocks.NETHER_PORTAL)).isPresent())
				return Optional.of(point);
		}
		return Optional.empty();
	}

	static @Nullable ChunkPos missingChunk(ServerLevel level, Vec3 from, Vec3 to)
	{
		AABB bounds = new AABB(from, to).inflate(RADIUS + 0.25);
		ChunkPos min = new ChunkPos(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ));
		ChunkPos max = new ChunkPos(BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ));
		for (int x = min.x; x <= max.x; x++)
			for (int z = min.z; z <= max.z; z++)
				if (level.getChunkSource().getChunkNow(x, z) == null)
					return new ChunkPos(x, z);
		return null;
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
			LevelChunk chunk = this.level.getChunkSource().getChunkNow(cursor.getX() >> 4, cursor.getZ() >> 4);
			if (chunk == null)
				return false;
			BlockState state = chunk.getBlockState(cursor);
			if (state.isAir() || cursor.equals(launcher) && state.getBlock() instanceof BioBallisticLauncherBlock)
				continue;
			BlockPos pos = cursor.immutable();
			if (flight && BioBallisticOrganBlock.isReceiver(state))
			{
				double time = new Geometries.Sphere(receiverRim(pos), CAPTURE_RADIUS).clip(this.from, this.to);
				if (time < this.capture.map(Capture :: time).orElse(Double.POSITIVE_INFINITY))
					this.capture = Optional.of(new Capture(time, pos));
			}
			for (AABB shape : state.getCollisionShape(this.level, pos).toAabbs())
			{
				AABB box = shape.move(pos).inflate(RADIUS);
				double time = fraction(box, this.from, this.to);
				if (Double.isFinite(time))
					hit(time, normal(box, time), 0, new InteractionParticipant.BlockView(pos, state));
			}
			if (!flight || state.getFluidState().isEmpty())
				continue;
			FluidState fluid = state.getFluidState();
			double height = fluid.getOwnHeight();
			AABB box = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height, pos.getZ() + 1);
			double time = fraction(box.inflate(RADIUS), this.from, this.to);
			if (Double.isFinite(time))
				this.touches.add(new Touch(time, new InteractionParticipant.FluidView(pos, fluid)));
		}
		return true;
	}

	private void object(WorldObjectSnapshot snapshot)
	{
		if (!(snapshot.object() instanceof WorldObject.Raytraceable object))
			return;
		ObjectGeometry geometry = object.geometry();
		double time = firstOverlap(geometry);
		if (!Double.isFinite(time))
			return;
		InteractionParticipant.ObjectView view = new InteractionParticipant.ObjectView(snapshot.id(), snapshot.revision(), object.type(),
				object instanceof VesselObject vessel ? Optional.of(vessel.profile()) : Optional.empty(),
				object instanceof VesselObject vessel ? Set.copyOf(vessel.tissue().tags()) : Set.of(), object instanceof WorldObject.Damageable);
		hit(time, normal(geometry.bounds().inflate(RADIUS), time), 0, view);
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
			AABB box = entity.getBoundingBox().inflate(RADIUS);
			Vec3 motion = entity.position().subtract(entity.xo, entity.yo, entity.zo);
			if (motion.lengthSqr() > 16)
				motion = Vec3.ZERO;
			double time = fraction(box, this.from.add(motion), this.to);
			if (!Double.isFinite(time))
				continue;
			Vec3 velocity = entity.getDeltaMovement();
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
