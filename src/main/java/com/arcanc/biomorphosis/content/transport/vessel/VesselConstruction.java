/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.geometry.GeometryDistances;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import com.arcanc.biomorphosis.util.geometry.SurfacePathFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

public final class VesselConstruction
{
	static final double SUPPORT_GAP = 0.14;
	private static final double SURFACE_CLEARANCE = 0.008;
	private static final double MAX_PORT_TRANSITION = 0.48;
	private static final int SAMPLES_PER_BLOCK = 8;
	private static final int SEARCH_VISITS = 5_000;
	private static final int MAX_OBSTACLES = 512;
	private static final double EPSILON = 1.0e-10;

	private VesselConstruction()
	{
	}

	/** Builds a fresh plan on the server thread. Call again immediately before publishing the object. */
	public static Optional<VesselObject> planVessel(ServerLevel level, UUID id, UUID owner, ResourceLocation profile,
	                                                List<? extends SpatialAttachment> anchors, Predicate<BlockPos> permitted)
	{
		if (anchors.size() < 2 || anchors.size() > VesselObject.MAX_ANCHORS || new HashSet<>(anchors).size() != anchors.size())
			return Optional.empty();

		Optional<VesselProfiles.Vessel> definition = VesselProfiles.vessel(level, profile);
		if (definition.isEmpty())
			return Optional.empty();
		VesselProfiles.Vessel tissue = definition.get();
		WorldObjectManager objects = WorldObjectManager.get(level);
		List<Vec3> waypoints = new ArrayList<>(anchors.size());
		List<SpatialAttachment> resolvedAnchors = new ArrayList<>(anchors.size());
		double requestedLength = 0;
		for (int index = 0; index < anchors.size(); index++)
		{
			SpatialAttachment anchor = anchors.get(index);
			if (anchor instanceof Attachments.Port port)
			{
				if (index != 0 && index != anchors.size() - 1 || !portAvailable(objects, port))
					return Optional.empty();
				anchor = new Attachments.Port(port.object(), port.index(), port.geometryVersion(), tissue.radius());
			}
			Optional<SpatialAttachment.Frame> location = anchor.frame(level);
			if (location.isEmpty())
				return Optional.empty();
			SpatialAttachment.Frame frame = location.get();
			Vec3 center = frame.position();
			if (anchor instanceof Attachments.Surface surface)
			{
				if (!permitted.test(surface.block()) || !supportAllowed(level, surface.block(), tissue.surfaceRule()))
					return Optional.empty();
				center = center.add(frame.forward().scale(tissue.radius() + SURFACE_CLEARANCE));
			}
			if (!permitted.test(BlockPos.containing(center)))
				return Optional.empty();
			if (!waypoints.isEmpty())
			{
				double distance = center.distanceTo(waypoints.getLast());
				requestedLength += distance;
				if (!(distance >= 0.15 && requestedLength <= VesselPath.MAX_LENGTH))
					return Optional.empty();
			}
			waypoints.add(center);
			resolvedAnchors.add(anchor);
		}

		Space space = new Space(level, searchBounds(waypoints), tissue.surfaceRule(), permitted);
		if (space.obstacles.size() > MAX_OBSTACLES)
			return Optional.empty();
		List<Vec3> points = SurfacePathFinder.findAnchoredPath(waypoints, space :: shape, space :: allowedSupport,
				(from, to) -> space.clear(from, to, tissue.radius()), SEARCH_VISITS);
		if (points.isEmpty() || length(points) > VesselPath.MAX_LENGTH)
			points = straightPath(waypoints, space, tissue.radius());
		if (points.size() < 2 || points.size() > VesselPath.MAX_POINTS || length(points) > VesselPath.MAX_LENGTH)
			return Optional.empty();

		VesselPath path = new VesselPath(points, tissue.radius());
		if (foldsIntoItself(path))
			return Optional.empty();

		Set<VesselObject.SupportContact> supports = new LinkedHashSet<>();
		for (int index = 0; index < waypoints.size(); index++)
			if (resolvedAnchors.get(index) instanceof Attachments.Surface surface)
				supports.add(new VesselObject.SupportContact(surface.block(), waypoints.get(index)));
		for (int index = 0; index < points.size(); index++)
		{
			Vec3 point = points.get(index);
			Optional<BlockPos> support = space.nearestSupport(point, tissue.radius() + SUPPORT_GAP);
			if (support.isPresent())
				supports.add(new VesselObject.SupportContact(support.get(), point));
			else if (!(resolvedAnchors.getFirst() instanceof Attachments.Port && path.distanceAt(index) <= MAX_PORT_TRANSITION ||
					resolvedAnchors.getLast() instanceof Attachments.Port && path.length() - path.distanceAt(index) <= MAX_PORT_TRANSITION))
				return Optional.empty();
		}
		if (supports.isEmpty() || supports.size() > 256)
			return Optional.empty();
		return Optional.of(new VesselObject(id, owner, profile, tissue, path, resolvedAnchors,
				List.copyOf(supports), tissue.integrity(), 1, 1, Optional.empty()));
	}

	/** Checks exact segments when stepping onto the surface grid would make the path too long. */
	private static List<Vec3> straightPath(List<Vec3> waypoints, Space space, double radius)
	{
		List<Vec3> points = new ArrayList<>();
		points.add(waypoints.getFirst());
		for (int index = 1; index < waypoints.size(); index++)
		{
			Vec3 start = waypoints.get(index - 1);
			Vec3 end = waypoints.get(index);
			int samples = (int)Math.ceil(start.distanceTo(end) * SAMPLES_PER_BLOCK);
			for (int sample = 1; sample <= samples; sample++)
			{
				Vec3 point = sample == samples ? end : start.lerp(end, sample / (double)samples);
				if (!space.clear(points.getLast(), point, radius))
					return List.of();
				points.add(point);
			}
		}
		return points;
	}

	public static Optional<TrophicNodeObject> planNode(ServerLevel level, UUID id, UUID owner, ResourceLocation profile,
	                                                  Attachments.Surface anchor, Predicate<BlockPos> permitted)
	{
		Optional<VesselProfiles.Node> definition = VesselProfiles.node(level, profile);
		Optional<SpatialAttachment.Frame> location = anchor.frame(level);
		if (definition.isEmpty() || location.isEmpty() || !permitted.test(anchor.block()))
			return Optional.empty();
		VesselProfiles.Node tissue = definition.get();
		if (!supportAllowed(level, anchor.block(), tissue.surfaceRule()))
			return Optional.empty();

		SpatialAttachment.Frame frame = location.get();
		Vec3 center = frame.position().add(frame.forward().scale(tissue.radius() + SURFACE_CLEARANCE));
		Space space = new Space(level, new AABB(center, center).inflate(1), tissue.surfaceRule(), permitted);
		if (space.obstacles.size() > MAX_OBSTACLES || !space.clear(center, center, tissue.radius()))
			return Optional.empty();
		return Optional.of(new TrophicNodeObject(id, owner, center, anchor, profile, tissue, tissue.integrity(), 1));
	}

	static Optional<Splice> planSplice(ServerLevel level, VesselObject vessel, double distance, UUID nodeId, UUID secondId,
									  Predicate<BlockPos> permitted)
	{
		var definition = VesselProfiles.node(level, VesselProfiles.DEFAULT);
		if (definition.isEmpty() || vessel.geometryVersion() == Integer.MAX_VALUE || vessel.topologyVersion() == Integer.MAX_VALUE)
			return Optional.empty();
		var tissue = definition.get();
		var path = vessel.path();
		double trim = tissue.radius() + path.radius() + 0.2;
		double left = distance - trim;
		double right = distance + trim;
		if (left < 0.15 || right > path.length() - 0.15)
			return Optional.empty();

		Vec3 cut = path.along(distance, 0).orElseThrow().position();
		var space = new Space(level, new AABB(cut, cut).inflate(2), tissue.surfaceRule(), permitted, Optional.of(vessel.id()));
		if (space.obstacles.size() > MAX_OBSTACLES)
			return Optional.empty();
		var surface = space.supportSurface(cut, 0.35);
		if (surface.isEmpty())
			return Optional.empty();
		var frame = surface.get().frame(level).orElseThrow();
		Vec3 center = frame.position().add(frame.forward().scale(tissue.radius() + SURFACE_CLEARANCE));
		if (!space.clear(center, center, tissue.radius()))
			return Optional.empty();
		var node = new TrophicNodeObject(nodeId, vessel.owner(), center, surface.get(), VesselProfiles.DEFAULT, tissue, tissue.integrity(), 1);

		var first = spliceEnds(vessel, node, space, left, true);
		var second = spliceEnds(vessel, node, space, right, false);
		for (var a : first)
			for (var b : second)
			{
				if (a.port().index() == b.port().index() || !separate(a.path(), b.path()))
					continue;
				var upstream = section(level, vessel, a, vessel.id(), left, true, vessel.geometryVersion() + 1);
				var downstream = section(level, vessel, b, secondId, right, false, 1);
				return Optional.of(new Splice(node, upstream, downstream, left, right));
			}
		return Optional.empty();
	}

	private static List<SpliceEnd> spliceEnds(VesselObject vessel, TrophicNodeObject node, Space space,
											 double cut, boolean first)
	{
		var path = vessel.path();
		var retained = path.sweep(first ? 0 : cut, first ? cut : path.length(), VesselPath.MAX_POINTS).points();
		Vec3 tip = first ? retained.getLast() : retained.getFirst();
		List<SpliceEnd> choices = new ArrayList<>();
		for (int index = 0; index < node.tissue().ports(); index++)
		{
			var port = new Attachments.Port(node.id(), index, node.geometryVersion(), path.radius());
			Vec3 point = node.port(index, path.radius()).orElseThrow().position();
			double length = tip.distanceTo(point);
			if (length <= 1e-6 || length > MAX_PORT_TRANSITION || !space.clear(tip, point, path.radius()))
				continue;
			var points = new ArrayList<>(retained);
			points.add(first ? points.size() : 0, point);
			if (points.size() > VesselPath.MAX_POINTS || length(points) > VesselPath.MAX_LENGTH)
				continue;
			var shape = new VesselPath(points, path.radius());
			if (!shape.overlapsCapsule(node.center(), node.center(), node.tissue().radius()) && !foldsIntoItself(shape))
				choices.add(new SpliceEnd(port, shape, length));
		}
		choices.sort(java.util.Comparator.comparingDouble(SpliceEnd :: length));
		return choices;
	}

	private static boolean separate(VesselPath a, VesselPath b)
	{
		if (!a.bounds().intersects(b.bounds()))
			return true;
		var points = a.points();
		for (int index = 1; index < points.size(); index++)
			if (b.overlapsCapsule(points.get(index - 1), points.get(index), a.radius()))
				return false;
		return true;
	}

	private static VesselObject section(ServerLevel level, VesselObject parent, SpliceEnd end, UUID id, double cut,
										boolean first, int version)
	{
		var anchors = new ArrayList<SpatialAttachment>();
		if (!first)
			anchors.add(end.port());
		var old = parent.anchors();
		for (int index = 0; index < old.size(); index++)
		{
			var anchor = old.get(index);
			if (index == 0 && first || index == old.size() - 1 && !first ||
					index > 0 && index < old.size() - 1 && anchor.frame(level).filter(frame ->
							onSection(parent.path().distanceAt(frame.position()), cut, first)).isPresent())
				anchors.add(anchor);
		}
		if (first)
			anchors.add(end.port());
		var contacts = parent.contacts().stream().
				filter(contact -> onSection(parent.path().distanceAt(contact.point()), cut, first)).toList();
		return new VesselObject(id, parent.owner(), parent.profile(), parent.tissue(), end.path(), anchors, contacts,
				parent.integrity(), first ? parent.topologyVersion() + 1 : 1, version, parent.dye());
	}

	private static boolean onSection(double distance, double cut, boolean first)
	{
		return first ? distance <= cut : distance >= cut;
	}

	record Splice(TrophicNodeObject node, VesselObject first, VesselObject second, double firstEnd, double secondStart)
	{
	}

	private record SpliceEnd(Attachments.Port port, VesselPath path, double length)
	{
	}

	public static boolean receptorFits(ServerLevel level, VesselObject vessel, Vec3 center, Predicate<BlockPos> permitted)
	{
		Space space = new Space(level, new AABB(center, center).inflate(1), vessel.tissue().surfaceRule(), permitted, Optional.of(vessel.id()));
		return space.obstacles.size() <= MAX_OBSTACLES && space.clear(center, center, ReceptorObject.RADIUS);
	}

	private static boolean portAvailable(WorldObjectManager objects, Attachments.Port port)
	{
		return objects.isActive(port.object()) && objects.find(port.object()).
				filter(snapshot -> snapshot.object() instanceof TrophicNodeObject node &&
						node.geometryVersion() == port.geometryVersion() && node.connections(objects, port.index()).isEmpty()).
				isPresent();
	}

	static boolean supportAllowed(ServerLevel level, BlockPos position, ResourceLocation rule)
	{
		VesselProfiles.SurfaceRule policy = VesselProfiles.SURFACE_RULES.get(rule);
		return policy != null && LoadedBlockShapes.state(level, position).filter(state -> policy.allows(level, position, state)).isPresent();
	}

	private static AABB searchBounds(List<Vec3> anchors)
	{
		AABB bounds = new AABB(anchors.getFirst(), anchors.getFirst());
		for (Vec3 point : anchors)
			bounds = bounds.minmax(new AABB(point, point));
		return bounds.inflate(2);
	}

	private static double length(List<Vec3> vertices)
	{
		double length = 0;
		for (int index = 1; index < vertices.size(); index++)
			length += vertices.get(index - 1).distanceTo(vertices.get(index));
		return length;
	}

	private static boolean foldsIntoItself(VesselPath path)
	{
		List<Vec3> points = path.points();
		double width = path.radius() * 2;
		for (int index = 1; index < points.size(); index++)
		{
			Vec3 from = points.get(index - 1);
			Vec3 to = points.get(index);
			if (index + 1 < points.size() && to.subtract(from).normalize().dot(points.get(index + 1).subtract(to).normalize()) < -0.8)
				return true;
			for (int other = index + 2; other < points.size(); other++)
				if (path.distanceAt(other - 1) - path.distanceAt(index) > width &&
						GeometryDistances.betweenSegmentsSquared(from, to, points.get(other - 1), points.get(other)) < width * width - EPSILON)
					return true;
		}
		return false;
	}

	private static final class Space
	{
		private final ServerLevel level;
		private final AABB bounds;
		private final AABB shapeBounds;
		private final ResourceLocation rule;
		private final Predicate<BlockPos> permitted;
		private final List<Obstacle> obstacles;
		private final Map<BlockPos, Optional<BlockGeometry>> blocks = new HashMap<>();
		private final Map<BlockPos, Boolean> supports = new HashMap<>();
		private final Map<BlockPos, Boolean> permissions = new HashMap<>();

		private Space(ServerLevel level, AABB bounds, ResourceLocation rule, Predicate<BlockPos> permitted)
		{
			this(level, bounds, rule, permitted, Optional.empty());
		}

		private Space(ServerLevel level, AABB bounds, ResourceLocation rule, Predicate<BlockPos> permitted, Optional<UUID> host)
		{
			this.level = level;
			this.bounds = bounds;
			this.shapeBounds = bounds.inflate(2);
			this.rule = rule;
			this.permitted = permitted;
			this.obstacles = WorldObjectManager.get(level).query(bounds.inflate(1)).stream().
					filter(snapshot -> host.filter(snapshot.id() :: equals).isEmpty()).
					map(WorldObjectSnapshot :: object).
					map(object -> new Obstacle(object.bounds(), object instanceof WorldObject.Raytraceable raytraceable ? raytraceable.geometry() : null)).
					toList();
		}

		private Optional<BlockGeometry> block(BlockPos position)
		{
			return this.blocks.computeIfAbsent(position.immutable(), key ->
			{
				if (!this.shapeBounds.contains(Vec3.atCenterOf(key)))
					return Optional.empty();
				if (this.level.isOutsideBuildHeight(key))
					return Optional.of(new BlockGeometry(Shapes.empty(), List.of()));
				return LoadedBlockShapes.collision(this.level, key).
						map(shape -> new BlockGeometry(shape, shape.toAabbs().stream().
								map(box -> box.move(key.getX(), key.getY(), key.getZ())).
								toList()));
			});
		}

		private Optional<VoxelShape> shape(BlockPos position)
		{
			return block(position).map(BlockGeometry :: shape);
		}

		private boolean allowedSupport(BlockPos position)
		{
			return this.supports.computeIfAbsent(position.immutable(), key ->
					permitted(key) && supportAllowed(this.level, key, this.rule));
		}

		private boolean permitted(BlockPos pos)
		{
			return this.permissions.computeIfAbsent(pos.immutable(), this.permitted :: test);
		}

		private boolean clear(Vec3 from, Vec3 to, double radius)
		{
			if (!this.bounds.contains(from) || !this.bounds.contains(to) ||
					!permitted(BlockPos.containing(from)) || !permitted(BlockPos.containing(to)))
				return false;

			AABB sweep = new AABB(from, to).inflate(radius);
			double threshold = radius * radius - EPSILON;
			for (Obstacle obstacle : this.obstacles)
				if (obstacle.bounds().intersects(sweep) && obstacle.overlaps(from, to, radius))
					return false;

			for (BlockPos position : surrounding(sweep))
			{
				Optional<BlockGeometry> block = block(position);
				if (block.isEmpty())
					return false;
				for (AABB box : block.get().boxes())
					if (box.intersects(sweep) && GeometryDistances.segmentToBoxSquared(from, to, box) < threshold)
						return false;
			}
			return true;
		}

		private Optional<Attachments.Surface> supportSurface(Vec3 point, double range)
		{
			return nearestSupport(point, range).flatMap(pos -> block(pos).flatMap(block ->
			{
				var local = point.subtract(Vec3.atLowerCornerOf(pos));
				return block.shape().closestPointTo(local).flatMap(hit ->
				{
					var normal = local.subtract(hit);
					if (normal.lengthSqr() <= EPSILON)
						return Optional.empty();
					var face = Direction.getNearest(normal.x, normal.y, normal.z);
					var surface = new Attachments.Surface(pos, face, hit);
					return surface.frame(this.level).map(frame -> surface);
				});
			}));
		}

		private Optional<BlockPos> nearestSupport(Vec3 point, double distance)
		{
			@Nullable BlockPos nearest = null;
			double best = distance * distance + EPSILON;
			for (BlockPos position : surrounding(new AABB(point, point).inflate(distance)))
			{
				Optional<BlockGeometry> block = block(position);
				if (block.isEmpty() || block.get().boxes().isEmpty() || !allowedSupport(position))
					continue;
				for (AABB box : block.get().boxes())
				{
					double current = box.distanceToSqr(point);
					if (current < best)
					{
						nearest = position.immutable();
						best = current;
					}
				}
			}
			return Optional.ofNullable(nearest);
		}

		private static Iterable<BlockPos> surrounding(AABB box)
		{
			return BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ).offset(-1, -1, -1),
					BlockPos.containing(box.maxX, box.maxY, box.maxZ).offset(1, 1, 1));
		}
	}

	private record BlockGeometry(VoxelShape shape, List<AABB> boxes)
	{
	}

	private record Obstacle(AABB bounds, @Nullable ObjectGeometry geometry)
	{
		private boolean overlaps(Vec3 from, Vec3 to, double radius)
		{
			if (this.geometry != null)
				return this.geometry.overlapsCapsule(from, to, radius);
			return GeometryDistances.segmentToBoxSquared(from, to, this.bounds) < radius * radius - EPSILON;
		}
	}
}
