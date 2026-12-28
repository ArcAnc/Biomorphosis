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
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.util.helper.MathHelper.ColorHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Builds one stream of shader records and indirect commands for the visible meshes. */
final class VesselRenderBatch implements AutoCloseable
{
	private static final int STORAGE_BINDING = 0;
	private static final int INSTANCE_ATTRIBUTE = 3;
	private static final int FLOATS_PER_ROW = 4;
	private static final int FLOATS_PER_APPEARANCE = FLOATS_PER_ROW;
	private static final int FLOATS_PER_VESSEL = 5 * FLOATS_PER_ROW;
	private static final int FLOATS_PER_PULSE = 2 * FLOATS_PER_ROW;
	private static final int INTS_PER_COMMAND = 5;

	private final VesselGeometryBuffer vertices = new VesselGeometryBuffer(VesselMesh.FORMAT.getVertexSize());
	private final VesselGeometryBuffer indices = new VesselGeometryBuffer(Short.BYTES);
	private final Map<UUID, VesselMesh> meshes = new HashMap<>();
	private @Nullable ByteBuffer staging;
	private @Nullable IntBuffer commands;
	private int frameBuffer;
	private int drawArray;
	private int instanceBuffer;
	private int instanceCapacity;
	private int vertexGeneration;
	private int indexGeneration;

	void draw(List<Draw> visible, Vec3 camera, float partialTick)
	{
		int size = visible.size();
		float time = (RenderHelper.mc().level.getGameTime() % 64 + partialTick) / 64f;
		ByteBuffer frame = staging(size);
		IntBuffer indirect = commands(size);
		FloatBuffer records = frame.asFloatBuffer();
		int highlight = VesselRenderers.HIGHLIGHT_COLOR;
		records.put(ColorHelper.red(highlight) / 255f).put(ColorHelper.green(highlight) / 255f).
				put(ColorHelper.blue(highlight) / 255f).put(VesselRenderers.OPACITY);
		FloatBuffer pulses = frame.asFloatBuffer().position(FLOATS_PER_APPEARANCE + size * FLOATS_PER_VESSEL);
		for (int slot = 0; slot < size; slot++)
		{
			VesselRenderBatch.Draw draw = visible.get(slot);
			VesselObject vessel = draw.vessel();
			VesselMesh mesh = mesh(vessel);
			Vec3 start = mesh.origin();
			int firstPulse = (pulses.position() - FLOATS_PER_APPEARANCE) / FLOATS_PER_ROW;
			int pulseCount = VesselFlowClient.writePulses(vessel, partialTick, pulses);

			records.put((float)(start.x - camera.x)).put((float)(start.y - camera.y)).put((float)(start.z - camera.z)).
					put((float)vessel.path().length());
			records.put(ColorHelper.red(draw.color()) / 255f).put(ColorHelper.green(draw.color()) / 255f).
					put(ColorHelper.blue(draw.color()) / 255f).put(draw.targeted() ? VesselRenderers.HIGHLIGHT_STRENGTH : 0);
			VesselProfiles.Animation animation = vessel.tissue().animation();
			float phase = (float)((time + (vessel.id().hashCode() & 65535) / 65536f) * Math.TAU);
			records.put((float)vessel.path().radius()).put(firstPulse).put(pulseCount).put(phase);
			records.put(animation.resting()).put(animation.expansion()).put(animation.contraction()).put(animation.relaxation());
			records.put(animation.expansionWidth()).put(animation.contractionWidth()).
					put(animation.contractionOffset()).put(animation.relaxationOffset());
			indirect.put(mesh.indices().count()).put(1).put(mesh.indices().first()).put(mesh.vertices().first()).put(slot);
		}

		int commandOffset = pulses.position() * Float.BYTES;
		frame.position(commandOffset).asIntBuffer().put(indirect.flip());
		frame.limit(commandOffset + indirect.limit() * Integer.BYTES).position(0);
		drawIndirect(size, frame, commandOffset);
	}

	private VesselMesh mesh(VesselObject vessel)
	{
		VesselMesh mesh = this.meshes.get(vessel.id());
		if (mesh == null || mesh.version() != vessel.geometryVersion())
		{
			VesselMesh updated = VesselMesh.upload(vessel, this.vertices, this.indices);
			discard(vessel.id());
			this.meshes.put(vessel.id(), updated);
			return updated;
		}
		return mesh;
	}

	private void drawIndirect(int size, ByteBuffer frame, int commandOffset)
	{
		int oldIndirect = GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING);
		int oldStorage = GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING);
		int oldIndexed = GL30.glGetIntegeri(GL43.GL_SHADER_STORAGE_BUFFER_BINDING, STORAGE_BINDING);
		long oldOffset = oldIndexed == 0 ? 0 : GL32.glGetInteger64i(GL43.GL_SHADER_STORAGE_BUFFER_START, STORAGE_BINDING);
		long oldSize = oldIndexed == 0 ? 0 : GL32.glGetInteger64i(GL43.GL_SHADER_STORAGE_BUFFER_SIZE, STORAGE_BINDING);
		try
		{
			bindArray(size);
			if (this.frameBuffer == 0)
				this.frameBuffer = GL15.glGenBuffers();
			// Shader records and indirect commands share one upload. The shader only reads the prefix.
			GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, this.frameBuffer);
			GL15.glBufferData(GL40.GL_DRAW_INDIRECT_BUFFER, frame, GL15.GL_STREAM_DRAW);
			GL30.glBindBufferRange(GL43.GL_SHADER_STORAGE_BUFFER, STORAGE_BINDING, this.frameBuffer, 0, commandOffset);
			GL43.glMultiDrawElementsIndirect(GL11.GL_TRIANGLES, GL11.GL_UNSIGNED_SHORT, (long)commandOffset, size, 0);
		}
		finally
		{
			GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, oldIndirect);
			if (oldSize > 0)
				GL30.glBindBufferRange(GL43.GL_SHADER_STORAGE_BUFFER, STORAGE_BINDING, oldIndexed, oldOffset, oldSize);
			else
				GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, STORAGE_BINDING, oldIndexed);
			GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, oldStorage);
		}
	}

	private void bindArray(int size)
	{
		BufferUploader.invalidate();
		if (this.drawArray == 0)
			this.drawArray = GL30.glGenVertexArrays();
		GL30.glBindVertexArray(this.drawArray);

		if (this.vertexGeneration == this.vertices.generation() && this.indexGeneration == this.indices.generation() && size <= this.instanceCapacity)
			return;
		int previous = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
		try
		{
			if (this.vertexGeneration != this.vertices.generation())
			{
				GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertices.id());
				VesselMesh.FORMAT.setupBufferState();
				this.vertexGeneration = this.vertices.generation();
			}
			if (this.indexGeneration != this.indices.generation())
			{
				GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, this.indices.id());
				this.indexGeneration = this.indices.generation();
			}
			if (size > this.instanceCapacity)
				uploadInstanceSlots(size);
		}
		finally
		{
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previous);
		}
	}

	private void uploadInstanceSlots(int size)
	{
		int capacity = Math.max(size, Math.max(256, this.instanceCapacity + this.instanceCapacity / 2));
		IntBuffer slots = MemoryUtil.memAllocInt(capacity);
		try
		{
			for (int index = 0; index < capacity; index++)
				slots.put(index);
			if (this.instanceBuffer == 0)
				this.instanceBuffer = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.instanceBuffer);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, slots.flip(), GL15.GL_STATIC_DRAW);
			GL20.glEnableVertexAttribArray(INSTANCE_ATTRIBUTE);
			// The draw command's baseInstance selects a frame record on OpenGL 4.3.
			GL30.glVertexAttribIPointer(INSTANCE_ATTRIBUTE, 1, GL11.GL_UNSIGNED_INT, Integer.BYTES, 0L);
			GL33.glVertexAttribDivisor(INSTANCE_ATTRIBUTE, 1);
			this.instanceCapacity = capacity;
		}
		finally
		{
			MemoryUtil.memFree(slots);
		}
	}

	private ByteBuffer staging(int size)
	{
		int bytes = FLOATS_PER_APPEARANCE * Float.BYTES +
				size * ((FLOATS_PER_VESSEL + FLOATS_PER_PULSE * VesselFlowClient.MAX_VESSEL_PULSES) * Float.BYTES +
				INTS_PER_COMMAND * Integer.BYTES);
		ByteBuffer result = this.staging;
		if (result == null || result.capacity() < bytes)
		{
			int capacity = result == null ? 4096 : result.capacity() + result.capacity() / 2;
			result = MemoryUtil.memRealloc(result, Math.max(bytes, capacity));
			this.staging = result;
		}
		return result.clear();
	}

	private IntBuffer commands(int size)
	{
		int count = size * INTS_PER_COMMAND;
		IntBuffer result = this.commands;
		if (result == null || result.capacity() < count)
		{
			int capacity = result == null ? 256 : result.capacity() + result.capacity() / 2;
			result = MemoryUtil.memRealloc(result, Math.max(count, capacity));
			this.commands = result;
		}
		return result.clear();
	}

	void discard(UUID id)
	{
		VesselMesh mesh = this.meshes.remove(id);
		if (mesh != null)
		{
			this.vertices.release(mesh.vertices());
			this.indices.release(mesh.indices());
		}
	}

	@Override
	public void close()
	{
		if (this.drawArray != 0)
			GL30.glDeleteVertexArrays(this.drawArray);
		if (this.frameBuffer != 0)
			GL15.glDeleteBuffers(this.frameBuffer);
		if (this.instanceBuffer != 0)
			GL15.glDeleteBuffers(this.instanceBuffer);
		this.vertices.close();
		this.indices.close();
		MemoryUtil.memFree(this.staging);
		MemoryUtil.memFree(this.commands);
		this.staging = null;
		this.commands = null;
		this.drawArray = this.frameBuffer = this.instanceBuffer = this.instanceCapacity = 0;
		this.vertexGeneration = this.indexGeneration = 0;
		this.meshes.clear();
	}

	record Draw(VesselObject vessel, int color, boolean targeted, double distanceSquared)
	{
	}
}
