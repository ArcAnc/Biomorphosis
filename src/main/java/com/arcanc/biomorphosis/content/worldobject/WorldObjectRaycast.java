/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;

public final class WorldObjectRaycast
{
	private WorldObjectRaycast()
	{
	}

	public static Optional<Hit> pick(WorldObjectIndex index, Player player, float partialTick, Predicate<WorldObjectSnapshot> available)
	{
		Vec3 start = player.getEyePosition(partialTick);
		double reach = Math.min(16, player.blockInteractionRange());
		if (!(reach > 0))
			return Optional.empty();
		Vec3 end = start.add(player.getViewVector(partialTick).scale(reach));
		return pick(index, player.level(), new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player),
				available, !player.isSpectator() && (VesselTool.isWrench(player.getMainHandItem()) || VesselTool.isWrench(player.getOffhandItem())));
	}

	/** Resolves the nearest object before the first world hit using the supplied block and fluid clipping policies. */
	public static Optional<Hit> pick(WorldObjectIndex index, Level level, ClipContext ray, Predicate<WorldObjectSnapshot> available)
	{
		return pick(index, level, ray, available, false);
	}

	private static Optional<Hit> pick(WorldObjectIndex index, Level level, ClipContext ray, Predicate<WorldObjectSnapshot> available,
									  boolean preferReceptor)
	{
		Vec3 start = ray.getFrom();
		Vec3 end = ray.getTo();
		double distance = start.distanceTo(end);
		if (!(distance > 0 && distance <= 128))
			return Optional.empty();

		Optional<BlockHitResult> hit = LoadedBlockShapes.clip(level, ray);
		if (hit.isEmpty())
			return Optional.empty();
		BlockHitResult block = hit.get();
		boolean occluded = block.getType() != HitResult.Type.MISS;
		double limit = occluded ? Math.min(1, start.distanceTo(block.getLocation()) / distance) : 1;
		return pick(index, start, end, limit, occluded, available, preferReceptor);
	}

	private static Optional<Hit> pick(WorldObjectIndex index, Vec3 start, Vec3 end, double limit, boolean occluded,
							  Predicate<WorldObjectSnapshot> available, boolean preferReceptor)
	{
		Vec3 visibleEnd = start.lerp(end, limit);
		@Nullable Hit best = null;
		@Nullable Hit mounted = null;
		// The spatial index contains only the closed, physical bounds.
		double margin = MathHelper.STANDARD_EPSILON + (preferReceptor ? ReceptorObject.RADIUS : 0);
		for (WorldObjectSnapshot snapshot : index.query(new AABB(start, visibleEnd).inflate(margin)))
		{
			if (!(snapshot.object() instanceof WorldObject.Raytraceable raytraceable) || !available.test(snapshot))
				continue;
			ObjectGeometry geometry = preferReceptor && raytraceable instanceof ReceptorObject target ?
					target.selectionGeometry(start) : raytraceable.geometry();
			double fraction = geometry.clip(start, end);
			if (!(fraction >= 0 && fraction <= limit) || occluded && fraction >= limit - MathHelper.STANDARD_EPSILON)
				continue;
			boolean nearest = closer(best, snapshot, fraction);
			boolean receptor = preferReceptor && snapshot.object() instanceof ReceptorObject && closer(mounted, snapshot, fraction);
			if (!nearest && !receptor)
				continue;
			WorldObjectRaycast.Hit candidate = new Hit(snapshot, start.lerp(end, fraction), fraction);
			if (nearest)
				best = candidate;
			if (receptor)
				mounted = candidate;
		}
		// Only override the mounting wall, never a different vessel or a distant bend.
		if (best != null && mounted != null && best.snapshot().object() instanceof VesselObject vessel &&
				mounted.snapshot().object() instanceof ReceptorObject receptor && receptor.anchor().object().equals(vessel.id()) &&
				best.position().distanceTo(receptor.geometry().center()) <= 2 * vessel.path().radius() + ReceptorObject.RADIUS)
			return Optional.of(mounted);
		return Optional.ofNullable(best);
	}

	private static boolean closer(@Nullable Hit best, WorldObjectSnapshot snapshot, double fraction)
	{
		return best == null || fraction < best.fraction() || fraction == best.fraction() && snapshot.id().compareTo(best.snapshot().id()) < 0;
	}

	public record Hit(WorldObjectSnapshot snapshot, Vec3 position, double fraction)
	{
	}
}
