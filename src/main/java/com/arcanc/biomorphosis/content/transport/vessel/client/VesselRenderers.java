/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus.Face;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorBloom;
import com.arcanc.biomorphosis.content.transport.receptor.client.ReceptorInspection;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.NodeInduction;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectIndex;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectRenderers;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

import java.util.UUID;

public final class VesselRenderers
{
	static final float OPACITY = 0.7f;
	static final float HIGHLIGHT_STRENGTH = 0.48f;
	static final int HIGHLIGHT_COLOR = MathHelper.ColorHelper.color(113, 62, 38);
	private static final ReceptorBloom BLOOM = new ReceptorBloom();
	private static final int SIDES = 8;
	private static final int LATITUDES = 6;
	private static final int NORPH_COLOR = MathHelper.ColorHelper.color(68, 23, 11);
	private static final int VESSEL_ALPHA = Math.round(OPACITY * 255);
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final RenderType TRANSLUCENT_TISSUE = RenderType.create("biomorphosis_translucent_tissue", DefaultVertexFormat.POSITION_COLOR,
			VertexFormat.Mode.QUADS, RenderType.SMALL_BUFFER_SIZE, false, true,
			RenderType.CompositeState.builder().
					setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer :: getPositionColorShader)).
					setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY).
					setWriteMaskState(RenderType.COLOR_WRITE).
					createCompositeState(false));

	private VesselRenderers()
	{
	}

	public static void init(IEventBus modEventBus)
	{
		VesselShaderRenderer.register(modEventBus);
		NeoForge.EVENT_BUS.addListener(VesselRenderers :: tick);
	}

	private static void tick(ClientTickEvent.Post event)
	{
		Minecraft game = RenderHelper.mc();
		if (game.isPaused())
			return;
		LocalPlayer player = game.player;
		BLOOM.tick(player != null && !player.isSpectator() &&
				(VesselTool.isWrench(player.getMainHandItem()) || VesselTool.isWrench(player.getOffhandItem())));
	}

	public static void register()
	{
		WorldObjectRenderers.register(VesselTypeReg.VESSEL.get(), VesselObject.class, VesselRenderers :: vessel);
		WorldObjectRenderers.register(VesselTypeReg.TROPHIC_NODE.get(), TrophicNodeObject.class, VesselRenderers :: node);
		WorldObjectRenderers.register(ReceptorTypes.RECEPTOR.get(), ReceptorObject.class, VesselRenderers :: receptor);
	}

	public static void flush(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, Vec3 camera, float partialTick)
	{
		buffers.endBatch(TRANSLUCENT_TISSUE);
		VesselShaderRenderer.flush(event, camera, partialTick);
	}

	public static AABB renderBounds(VesselObject vessel)
	{
		return vessel.bounds().inflate(vessel.path().radius() * 0.78);
	}

	public static void discard(UUID id)
	{
		VesselShaderRenderer.discard(id);
	}

	public static void clear()
	{
		BLOOM.clear();
		VesselShaderRenderer.clear();
	}

	private static void vessel(VesselObject object, WorldObjectRenderers.Context context)
	{
		DyeColor dye = object.dye().orElse(null);
		int tint = dye == null ? NORPH_COLOR : dye.getTextureDiffuseColor();
		if (!VesselShaderRenderer.enqueue(object, tint, context.targeted(), context.cameraPosition()))
			tube(object.path(), translucentColor(tint, context.targeted()),
					new Mesh(context, TRANSLUCENT_TISSUE));
	}

	/** Gold chevrons point toward increasing path distance, independent of any cargo. */
	public static void direction(VesselObject vessel, Vec3 hit, WorldObjectRenderers.Context context)
	{
		if (VesselToolClient.previewing())
			return;
		VesselPath path = vessel.path();
		double size = Math.min(0.1, path.length() / 6);
		double center = Math.clamp(path.distanceAt(hit), 3 * size, Math.max(3 * size, path.length() - 3 * size));
		VesselRenderers.Mesh mesh = new Mesh(context);
		if (vessel.wall().mode() != VesselWall.Mode.CLOSED)
			pores(mesh, path, center, vessel.wall().mode() == VesselWall.Mode.SELECTIVE);
		for (int marker = -1; marker <= 1; marker++)
		{
			double distance = Math.min(path.length(), center + marker * 2 * size);
			marker(mesh, path, distance, true, size, 0xffffda62);
		}
	}

	/** Small diagnostic marks alongside the direction arrows, fixed to path distances. */
	private static void pores(Mesh mesh, VesselPath path, double center, boolean selective)
	{
		double radius = path.radius();
		double spacing = Math.max(0.24, radius * 5);
		int first = Math.max(0, (int)Math.floor((center - 1.5) / spacing));
		double end = Math.min(path.length(), center + 1.5);
		for (double at = (first + 0.5) * spacing; at < end; at += spacing)
		{
			if (Math.abs(at - center) < 0.34)
				continue;
			SpatialAttachment.Frame frame = path.along(at, 0).orElseThrow();
			Vec3 forward = frame.forward();
			Vec3 side = forward.cross(mesh.camera.subtract(frame.position())).normalize();
			if (side.lengthSqr() < 0.5)
				continue;
			Vec3 normal = side.cross(forward);
			Vec3 point = frame.position().add(normal.scale(radius * 1.78 + 0.004));
			Vec3 length = forward.scale(radius * 0.80);
			Vec3 width = side.scale(radius * (selective ? 0.31 : 0.56));
			mesh.quad(point.subtract(length), point.add(width), point.add(length), point.subtract(width),
					selective ? 0xff68d9ff : 0xff7af3ac);
			point = point.add(normal.scale(0.001));
			length = length.scale(0.62);
			width = width.scale(0.50);
			mesh.quad(point.subtract(length), point.add(width), point.add(length), point.subtract(width), 0xff341823);
		}
	}

	private static void marker(Mesh mesh, VesselPath path, double distance, boolean positive, double size, int color)
	{
		SpatialAttachment.Frame frame = path.along(distance, 0).orElseThrow();
		Vec3 forward = frame.forward();
		Vec3 side = forward.cross(mesh.camera.subtract(frame.position())).normalize();
		if (side.lengthSqr() < 0.5)
			side = frame.up();
		Vec3 normal = side.cross(forward);
		Vec3 origin = frame.position().add(normal.scale(path.radius() * 1.78 + 0.006));
		if (!positive)
		{
			forward = forward.reverse();
			side = side.reverse();
		}
		chevron(mesh, origin, forward, side, size, 0.68, 0xff411f19);
		chevron(mesh, origin.add(normal.scale(0.002)), forward, side, size * 0.84, 0.44, color);
	}

	public static void links(ReceptorObject receptor, WorldObjectSnapshot snapshot, ClientLevel level,
							 WorldObjectIndex index, WorldObjectRenderers.Context context)
	{
		if (VesselToolClient.previewing())
			return;
		S2CReceptorStatus info = ReceptorInspection.inspect(snapshot);
		if (info == null)
			return;
		VesselRenderers.Mesh mesh = new Mesh(context);
		if (receptor.configuration().mode() == ReceptorTypes.FILTER.get())
		{
			Attachments.Along anchor = receptor.anchor();
			WorldObjectSnapshot parent = index.get(anchor.object()).orElse(null);
			if (parent == null || !(parent.object() instanceof VesselObject vessel) || vessel.geometryVersion() != anchor.geometryVersion())
				return;
			VesselPath path = vessel.path();
			double size = Math.min(0.1, path.length() / 8);
			double center = Math.clamp(anchor.distance(), 3 * size, path.length() - 3 * size);
			int color = info.deny() ? 0xffff755d : 0xff68ffac;
			if (info.direction().allows(true))
				marker(mesh, path, center + 2 * size, true, size, color);
			if (info.direction().allows(false))
				marker(mesh, path, center - 2 * size, false, size, color);
			return;
		}

		double phase = (level.getGameTime() % 32 + context.partialTick()) / 32;
		Vec3 center = receptor.geometry().center();
		for (Face source : info.sources())
			link(mesh, level, center, source, 0xff4afac8, 1 - phase);
		info.destination().ifPresent(target -> link(mesh, level, center, target, 0xffbf91ff, phase));

		int budget = 96;
		for (PeristalticMedium.Leg leg : info.route())
		{
			WorldObjectSnapshot current = index.get(leg.vessel()).orElse(null);
			if (current == null || !(current.object() instanceof VesselObject vessel) || vessel.topologyVersion() != leg.topologyVersion())
				continue;
			VesselPath path = vessel.path();
			double spacing = path.length() / Math.ceil(path.length() / 1.5);
			for (double offset = phase * spacing; offset < path.length(); offset += spacing)
			{
				double distance = leg.forward() ? offset : path.length() - offset;
				marker(mesh, path, distance, leg.forward(), Math.min(0.08, spacing / 4), 0xffffda62);
				if (--budget == 0)
					return;
			}
		}
	}

	/** Dotted guides identify configured faces even when there is no active cargo. */
	private static void link(Mesh mesh, ClientLevel level, Vec3 origin, Face face, int color, double phase)
	{
		BlockPos pos = face.pos();
		if (!level.hasChunkAt(pos) || !pos.closerToCenterThan(mesh.camera, 128))
			return;
		VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
		AABB bounds = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
		Vec3 normal = Vec3.atLowerCornerOf(face.side().getNormal());
		double depth = face.side().getAxis().choose(bounds.getXsize(), bounds.getYsize(), bounds.getZsize());
		Vec3 center = bounds.getCenter().add(normal.scale(0.01 + depth / 2));
		Vec3 up = SpatialAttachment.Frame.oriented(center, normal, 0).up();
		Vec3 side = normal.cross(up);
		for (int edge = 0; edge < 4; edge++)
		{
			Vec3 a = center.add(up.scale(0.24));
			Vec3 b = center.add(up.scale(0.20));
			Vec3 half = side.scale(0.24);
			mesh.quad(a.subtract(half), a.add(half), b.add(half), b.subtract(half), color);
			Vec3 previous = up;
			up = side;
			side = previous.reverse();
		}
		Vec3 delta = center.subtract(origin);
		Vec3 across = delta.cross(mesh.camera.subtract(origin)).normalize();
		if (across.lengthSqr() < 0.5)
			return;
		int count = Math.clamp((int)(delta.length() * 4), 2, 48);
		for (int i = 0; i < count; i++)
		{
			double t = (i + 0.5) / count;
			double width = 0.012 + 0.025 * Math.max(0, 1 - Math.abs(t - phase) * 6);
			Vec3 half = across.scale(width);
			Vec3 a = origin.add(delta.scale(t - 0.23 / count));
			Vec3 b = origin.add(delta.scale(t + 0.23 / count));
			mesh.quad(a.subtract(half), a.add(half), b.add(half), b.subtract(half), color);
		}
	}

	private static void chevron(Mesh mesh, Vec3 origin, Vec3 forward, Vec3 side, double size, double width, int color)
	{
		Vec3 tip = origin.add(forward.scale(size * 0.8));
		Vec3 notch = tip.subtract(forward.scale(size * width));
		Vec3 wings = origin.subtract(forward.scale(size * 0.8));
		Vec3 inner = wings.add(forward.scale(size * width));
		Vec3 spread = side.scale(size);
		mesh.quad(tip, inner.subtract(spread), wings.subtract(spread), notch, color);
		mesh.quad(notch, wings.add(spread), inner.add(spread), tip, color);
	}

	private static void node(TrophicNodeObject object, WorldObjectRenderers.Context context)
	{
		int color = translucentColor(NORPH_COLOR, context.targeted());
		Mesh mesh = new Mesh(context, TRANSLUCENT_TISSUE);
		sphere(object.center(), object.tissue().radius(), UP, color, color, mesh);
		LocalPlayer player = RenderHelper.mc().player;
		boolean active = object.induction().isPresent();
		if (active || context.targeted() && player != null && NodeInduction.matches(player.registryAccess(), player.getMainHandItem()))
		{
			Geometries.Sphere organ = object.organ();
			int tint = MathHelper.ColorHelper.color(active ? 224 : 105, 0x992448);
			sphere(organ.center(), organ.radius(), UP, tint, tint, mesh);
		}
		for (int index = 0; index < object.tissue().ports(); index++)
		{
			SpatialAttachment.Frame port = object.port(index, 0.028).orElseThrow();
			Vec3 start = object.center().add(port.forward().scale(object.tissue().radius() * 0.87));
			SpatialAttachment.Frame axes = SpatialAttachment.Frame.oriented(start, port.forward(), 0);
			Vec3[] first = ring(axes, 0.024);
			Vec3[] last = ring(new SpatialAttachment.Frame(port.position(), axes.forward(), axes.up()), 0.024);
			mesh.cap(first, start, color, true);
			mesh.join(first, last, color);
			mesh.cap(last, port.position(), color, false);
		}
	}

	private static int translucentColor(int tint, boolean targeted)
	{
		int surface = targeted ? MathHelper.ColorHelper.lerp(HIGHLIGHT_STRENGTH, tint, HIGHLIGHT_COLOR) : tint;
		return MathHelper.ColorHelper.color(VESSEL_ALPHA, surface);
	}

	private static void receptor(ReceptorObject object, WorldObjectRenderers.Context context)
	{
		Geometries.Sphere geometry = object.geometry();
		ReceptorMode mode = object.configuration().mode();
		int color = color(mode.color(), context.targeted());
		Minecraft game = RenderHelper.mc();
		double open = game.player == null ? 0 :
				BLOOM.openness(game.player.getEyePosition(context.partialTick()).distanceToSqr(geometry.center()), context.partialTick());
		double phase = (game.level.getGameTime() + (double)context.partialTick() + (object.id().hashCode() & 31)) *
				0.11 * Math.clamp(mode.shape(), 0.7, 1.8);
		double pulse = Math.sin(phase);
		int rim = MathHelper.ColorHelper.scaleRGB(color, (float)(0.66 + 0.24 * open));
		int lens = MathHelper.ColorHelper.lerp((float)(0.06 + 0.05 * pulse + open * (0.34 + 0.09 * pulse)), color, 0xfffff1af);
		VesselRenderers.Mesh mesh = new Mesh(context);
		Vec3 axis = object.radial();
		double lift = geometry.radius() * open * 0.23;
		// Grow outwards so the base of the lens stays embedded in the vessel.
		sphere(geometry.center().add(axis.scale(lift)), geometry.radius() + lift, axis, rim, lens, mesh);
		if (open > 0)
			petals(mesh, geometry.center(), axis, geometry.radius(), open, color, lens);
	}

	private static void petals(Mesh mesh, Vec3 center, Vec3 axis, double radius, double open, int color, int lens)
	{
		Vec3 direction = SpatialAttachment.Frame.oriented(center, axis, 0).up();
		Vec3 root = center.add(axis.scale(radius * 0.36));
		Vec3 shoulder = center.add(axis.scale(radius * (0.55 + 0.22 * open)));
		// The tips rise over the lens before spreading sideways.
		Vec3 crown = center.add(axis.scale(radius * (0.84 + open * (1.9 - 2.22 * open))));
		double spread = radius * (0.18 + 1.72 * open);
		double width = radius * 0.56 * open;
		int shade = MathHelper.ColorHelper.scaleRGB(color, 0.58f);
		int edge = MathHelper.ColorHelper.scaleRGB(color, 0.82f);
		for (int petal = 0; petal < 6; petal++)
		{
			Vec3 tangent = axis.cross(direction);
			Vec3 base = root.add(direction.scale(radius * 0.64));
			Vec3 middle = shoulder.add(direction.scale(radius * (0.44 + 0.95 * open)));
			Vec3 ridge = middle.add(axis.scale(radius * 0.20 * open));
			Vec3 tip = crown.add(direction.scale(spread));
			Vec3 wing = tangent.scale(width);
			Vec3 left = middle.subtract(wing);
			Vec3 right = middle.add(wing);
			mesh.quad(base, left, ridge, ridge, shade);
			mesh.quad(base, ridge, right, right, edge);
			mesh.quad(left, tip, ridge, ridge, color);
			mesh.quad(ridge, tip, right, right, lens);
			direction = direction.scale(0.5).add(tangent.scale(Math.sqrt(3) / 2));
		}
	}

	static void tube(VesselPath path, int color, WorldObjectRenderers.Context context)
	{
		tube(path, color, new Mesh(context));
	}

	private static void tube(VesselPath path, int color, Mesh mesh)
	{
		Vec3[] previous = ring(path.frame(0), path.radius());
		mesh.cap(previous, path.points().getFirst(), color, true);
		for (int index = 1; index < path.points().size(); index++)
		{
			Vec3[] current = ring(path.frame(index), path.radius());
			mesh.join(previous, current, color);
			previous = current;
		}
		mesh.cap(previous, path.points().getLast(), color, false);
	}

	static void sphere(Vec3 center, double radius, int color, WorldObjectRenderers.Context context)
	{
		sphere(center, radius, UP, color, color, new Mesh(context));
	}

	private static void sphere(Vec3 center, double radius, Vec3 axis, int base, int cap, Mesh mesh)
	{
		Vec3[] previous = latitude(center, radius, axis, 0);
		for (int step = 1; step <= LATITUDES; step++)
		{
			Vec3[] current = latitude(center, radius, axis, step);
			int color = step > LATITUDES / 2 + 1 ? cap : base;
			mesh.join(previous, current, color);
			previous = current;
		}
	}

	private static Vec3[] ring(SpatialAttachment.Frame axes, double radius)
	{
		Vec3 origin = axes.position();
		Vec3 sideways = axes.forward().cross(axes.up());
		Vec3[] points = new Vec3[SIDES];
		for (int side = 0; side < SIDES; side++)
		{
			double angle = 2 * Math.PI * side / SIDES;
			points[side] = origin.add(axes.up().scale(radius * Math.cos(angle))).add(sideways.scale(radius * Math.sin(angle)));
		}
		return points;
	}

	private static Vec3[] latitude(Vec3 center, double radius, Vec3 axis, int step)
	{
		double latitude = -Math.PI / 2 + Math.PI * step / LATITUDES;
		Vec3 origin = center.add(axis.scale(radius * Math.sin(latitude)));
		return ring(SpatialAttachment.Frame.oriented(origin, axis, 0), radius * Math.cos(latitude));
	}

	private static int color(int rgb, boolean targeted)
	{
		int opaque = 0xff000000 | rgb;
		return targeted ? MathHelper.ColorHelper.lerp(0.45f, opaque, 0xfffff1af) : opaque;
	}

	private record Mesh(VertexConsumer vertices, Matrix4f pose, Vec3 camera)
	{
		private Mesh(WorldObjectRenderers.Context context)
		{
			this(context, RenderType.debugQuads());
		}

		private Mesh(WorldObjectRenderers.Context context, RenderType layer)
		{
			this(context.buffers().getBuffer(layer), context.poses().last().pose(), context.cameraPosition());
		}

		private void join(Vec3[] first, Vec3[] second, int color)
		{
			for (int side = 0; side < SIDES; side++)
			{
				int next = (side + 1) % SIDES;
				int shaded = MathHelper.ColorHelper.scaleRGB(color, 0.7f + 0.3f * (side % 4) / 3);
				quad(first[side], first[next], second[next], second[side], shaded);
			}
		}

		private void cap(Vec3[] ring, Vec3 center, int color, boolean start)
		{
			for (int side = 0; side < SIDES; side++)
			{
				int next = (side + 1) % SIDES;
				quad(ring[start ? next : side], ring[start ? side : next], center, center, color);
			}
		}

		private void quad(Vec3 first, Vec3 second, Vec3 third, Vec3 fourth, int color)
		{
			vertex(first, color);
			vertex(second, color);
			vertex(third, color);
			vertex(fourth, color);
		}

		private void vertex(Vec3 point, int color)
		{
			Vec3 local = point.subtract(this.camera);
			this.vertices.addVertex(this.pose, (float)local.x, (float)local.y, (float)local.z).setColor(color);
		}
	}
}
