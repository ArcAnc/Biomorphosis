/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTypes;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectRenderers;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

public final class VesselRenderers
{
	static final float OPACITY = 0.7f;
	static final float HIGHLIGHT_STRENGTH = 0.48f;
	static final int HIGHLIGHT_COLOR = MathHelper.ColorHelper.color(113, 62, 38);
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
	}

	public static void register()
	{
		WorldObjectRenderers.register(VesselTypes.VESSEL.get(), VesselObject.class, VesselRenderers :: vessel);
		WorldObjectRenderers.register(VesselTypes.TROPHIC_NODE.get(), TrophicNodeObject.class, VesselRenderers :: node);
		WorldObjectRenderers.register(ReceptorTypes.RECEPTOR.get(), ReceptorObject.class, VesselRenderers :: receptor);
	}

	public static void flush(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, Vec3 camera, float partialTick)
	{
		buffers.endBatch(TRANSLUCENT_TISSUE);
		VesselShaderRenderer.flush(event, camera, partialTick);
	}

	public static AABB renderBounds(VesselObject vessel)
	{
		return vessel.bounds().inflate(vessel.path().radius());
	}

	public static void discard(UUID id)
	{
		VesselShaderRenderer.discard(id);
	}

	public static void clear()
	{
		VesselShaderRenderer.clear();
	}

	private static void vessel(VesselObject object, WorldObjectRenderers.Context context)
	{
		DyeColor dye = object.dye().orElse(null);
		int tint = dye == null ? NORPH_COLOR : dye.getTextureDiffuseColor();
		if (!VesselShaderRenderer.enqueue(object, tint, context.targeted(), context.cameraPosition()))
			tube(object.path().points(), object.path().radius(), translucentColor(tint, context.targeted()),
					new Mesh(context, TRANSLUCENT_TISSUE));
	}

	private static void node(TrophicNodeObject object, WorldObjectRenderers.Context context)
	{
		int color = translucentColor(NORPH_COLOR, context.targeted());
		Mesh mesh = new Mesh(context, TRANSLUCENT_TISSUE);
		sphere(object.center(), object.tissue().radius(), UP, color, color, mesh);
		for (int index = 0; index < object.tissue().ports(); index++)
		{
			SpatialAttachment.Frame port = object.port(index, 0.028).orElseThrow();
			Vec3 start = object.center().add(port.forward().scale(object.tissue().radius() * 0.87));
			tube(List.of(start, port.position()), 0.024, color, mesh);
		}
	}

	private static int translucentColor(int tint, boolean targeted)
	{
		int surface = targeted ? MathHelper.ColorHelper.lerp(HIGHLIGHT_STRENGTH, tint, HIGHLIGHT_COLOR) : tint;
		return MathHelper.ColorHelper.color(VESSEL_ALPHA, surface);
	}

	private static void receptor(ReceptorObject object, WorldObjectRenderers.Context context)
	{
		var geometry = object.geometry();
		var mode = object.configuration().mode();
		int color = color(mode.color(), context.targeted());
		int rim = MathHelper.ColorHelper.scaleRGB(color, 0.66f);
		double phase = (RenderHelper.mc().level.getGameTime() + context.partialTick() + (object.id().hashCode() & 31)) *
				0.11 * Math.clamp(mode.shape(), 0.7, 1.8);
		int lens = MathHelper.ColorHelper.lerp((float)(0.06 + 0.05 * Math.sin(phase)), color, 0xfffff1af);
		sphere(geometry.center(), geometry.radius(), object.radial(), rim, lens, new Mesh(context));
	}

	static void tube(List<Vec3> points, double radius, int color, WorldObjectRenderers.Context context)
	{
		tube(points, radius, color, new Mesh(context));
	}

	private static void tube(List<Vec3> points, double radius, int color, Mesh mesh)
	{
		Vec3[] previous = ring(points.getFirst(), points.get(1).subtract(points.getFirst()), radius);
		mesh.cap(previous, points.getFirst(), color, true);
		for (int index = 1; index < points.size(); index++)
		{
			Vec3 position = points.get(index);
			Vec3 incoming = position.subtract(points.get(index - 1));
			Vec3 direction = index < points.size() - 1 ?
					incoming.normalize().add(points.get(index + 1).subtract(position).normalize()) : incoming;
			Vec3[] current = ring(position, direction, radius);
			mesh.join(previous, current, color);
			previous = current;
		}
		mesh.cap(previous, points.getLast(), color, false);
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

	private static Vec3[] ring(Vec3 origin, Vec3 direction, double radius)
	{
		SpatialAttachment.Frame axes = SpatialAttachment.Frame.oriented(origin, direction, 0);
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
		return ring(origin, axis, radius * Math.cos(latitude));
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
