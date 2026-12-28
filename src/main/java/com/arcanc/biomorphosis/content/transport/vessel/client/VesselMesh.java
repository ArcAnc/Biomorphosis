/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

import java.nio.ShortBuffer;
import java.util.Objects;

record VesselMesh(int version, Vec3 origin, VesselGeometryBuffer.Range vertices, VesselGeometryBuffer.Range indices)
{
	static final VertexFormat FORMAT = VertexFormat.builder().
			add("Position", VertexFormatElement.POSITION).
			add("UV0", VertexFormatElement.UV0).
			add("Normal", VertexFormatElement.NORMAL).
			padding(1).
			build();
	private static final int SIDES = 8;
	private static final double RING_SPACING = 0.14;
	private static final Vec3[] UNIT_RING = unitRing();

	static VesselMesh upload(VesselObject vessel, VesselGeometryBuffer vertices, VesselGeometryBuffer indices)
	{
		VesselPath path = vessel.path();
		Vec3 origin = path.points().getFirst();
		int spans = 0;
		for (int index = 1; index < path.points().size(); index++)
			spans += subdivisions(path.distanceAt(index) - path.distanceAt(index - 1));
		int vertexCount = (spans + 1) * SIDES + 2;
		int indexCount = spans * SIDES * 6 + SIDES * 6;
		try (ByteBufferBuilder vertexBuilder = new ByteBufferBuilder(vertexCount * FORMAT.getVertexSize());
			 ByteBufferBuilder indexBuilder = new ByteBufferBuilder(indexCount * Short.BYTES))
		{
			BufferBuilder builder = new BufferBuilder(vertexBuilder, VertexFormat.Mode.TRIANGLES, FORMAT);
			writeRings(path, builder, origin);
			vertex(builder, Vec3.ZERO, Vec3.ZERO, 0, 1);
			vertex(builder, path.points().getLast().subtract(origin), Vec3.ZERO, path.length(), 1);

			ShortBuffer indexData = MemoryUtil.memShortBuffer(indexBuilder.reserve(indexCount * Short.BYTES), indexCount);
			writeIndices(indexData, spans, vertexCount);
			try (MeshData vertexData = builder.buildOrThrow(); ByteBufferBuilder.Result indexResult = Objects.requireNonNull(indexBuilder.build()))
			{
				VesselGeometryBuffer.Range vertexRange = vertices.upload(vertexData.vertexBuffer());
				try
				{
					return new VesselMesh(vessel.geometryVersion(), origin, vertexRange, indices.upload(indexResult.byteBuffer()));
				}
				catch (RuntimeException | Error exception)
				{
					vertices.release(vertexRange);
					throw exception;
				}
			}
		}
	}

	private static void writeRings(VesselPath path, BufferBuilder vertices, Vec3 origin)
	{
		ring(vertices, origin, path.frame(0), 0);
		for (int index = 1; index < path.points().size(); index++)
		{
			double start = path.distanceAt(index - 1);
			double length = path.distanceAt(index) - start;
			int sections = subdivisions(length);
			for (int section = 1; section < sections; section++)
			{
				double distance = start + length * section / sections;
				ring(vertices, origin, path.along(distance, 0).orElseThrow(), distance);
			}
			ring(vertices, origin, path.frame(index), path.distanceAt(index));
		}
	}

	private static int subdivisions(double length)
	{
		return Math.max(1, (int)Math.ceil(length / RING_SPACING));
	}

	private static void ring(BufferBuilder vertices, Vec3 origin, SpatialAttachment.Frame frame, double distance)
	{
		Vec3 center = frame.position().subtract(origin);
		Vec3 sideways = frame.forward().cross(frame.up());
		for (Vec3 radial : UNIT_RING)
			vertex(vertices, center, frame.up().scale(radial.x).add(sideways.scale(radial.y)), distance, (float)(0.85 + 0.15 * radial.x));
	}

	private static void vertex(BufferBuilder vertices, Vec3 center, Vec3 radial, double distance, float shade)
	{
		vertices.addVertex((float)center.x, (float)center.y, (float)center.z).
				setUv((float)distance, shade).
				setNormal((float)radial.x, (float)radial.y, (float)radial.z);
	}

	private static void writeIndices(ShortBuffer indices, int spans, int vertexCount)
	{
		for (int span = 0; span < spans; span++)
			for (int side = 0; side < SIDES; side++)
			{
				int nextSide = (side + 1) % SIDES;
				int a = span * SIDES + side;
				int b = span * SIDES + nextSide;
				triangle(indices, a, b, b + SIDES);
				triangle(indices, a, b + SIDES, a + SIDES);
			}
		int end = spans * SIDES;
		for (int side = 0; side < SIDES; side++)
		{
			int nextSide = (side + 1) % SIDES;
			triangle(indices, nextSide, side, vertexCount - 2);
			triangle(indices, end + side, end + nextSide, vertexCount - 1);
		}
	}

	private static void triangle(ShortBuffer indices, int a, int b, int c)
	{
		indices.put((short)a).put((short)b).put((short)c);
	}

	private static Vec3[] unitRing()
	{
		Vec3[] ring = new Vec3[SIDES];
		for (int side = 0; side < SIDES; side++)
		{
			double angle = 2 * Math.PI * side / SIDES;
			ring[side] = new Vec3(Math.cos(angle), Math.sin(angle), 0);
		}
		return ring;
	}
}
