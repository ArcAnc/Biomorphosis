/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL42;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.TreeMap;

/** Shared geometry storage. Offsets are measured in vertices or indices, depending on the stride. */
final class VesselGeometryBuffer implements AutoCloseable
{
	private final int stride;
	private final TreeMap<Integer, Integer> free = new TreeMap<>();
	private int id;
	private int used;
	private int capacity;
	private int generation;

	VesselGeometryBuffer(int stride)
	{
		this.stride = stride;
	}

	int id()
	{
		return this.id;
	}

	int generation()
	{
		return this.generation;
	}

	Range upload(ByteBuffer source)
	{
		int previous = GL11.glGetInteger(GL42.GL_COPY_WRITE_BUFFER_BINDING);
		try
		{
			Range range = allocate(source.remaining() / this.stride);
			try
			{
				GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, this.id);
				GL15.glBufferSubData(GL31.GL_COPY_WRITE_BUFFER, (long)range.first() * this.stride, source);
				return range;
			}
			catch (RuntimeException | Error exception)
			{
				release(range);
				throw exception;
			}
		}
		finally
		{
			GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, previous);
		}
	}

	private Range allocate(int size)
	{
		for (Map.Entry<Integer, Integer> entry : this.free.entrySet())
		{
			int capacity = entry.getValue();
			if (capacity < size)
				continue;

			int first = entry.getKey();
			this.free.remove(first);
			if (capacity > size)
				this.free.put(first + size, capacity - size);
			return new Range(first, size);
		}

		int first = this.used;
		int end = Math.addExact(first, size);
		if (end > this.capacity)
			grow(end);
		this.used = end;
		return new Range(first, size);
	}

	void release(Range range)
	{
		int first = range.first();
		int end = first + range.count();
		Map.Entry<Integer, Integer> before = this.free.lowerEntry(first);
		if (before != null && before.getKey() + before.getValue() == first)
		{
			first = before.getKey();
			this.free.remove(first);
		}
		Map.Entry<Integer, Integer> after = this.free.ceilingEntry(end);
		if (after != null && after.getKey() == end)
		{
			end += after.getValue();
			this.free.remove(after.getKey());
		}

		if (end == this.used)
			this.used = first;
		else
			this.free.put(first, end - first);
	}

	private void grow(int required)
	{
		int nextCapacity = Math.max(required, Math.max(4096, this.capacity + this.capacity / 2));
		int next = GL15.glGenBuffers();
		try
		{
			GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, next);
			GL15.glBufferData(GL31.GL_COPY_WRITE_BUFFER, (long)nextCapacity * this.stride, GL15.GL_STATIC_DRAW);
			if (this.used > 0)
			{
				int previous = GL11.glGetInteger(GL42.GL_COPY_READ_BUFFER_BINDING);
				try
				{
					GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, this.id);
					GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, 0, 0, (long)this.used * this.stride);
				}
				finally
				{
					GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, previous);
				}
			}
		}
		catch (RuntimeException | Error exception)
		{
			GL15.glDeleteBuffers(next);
			throw exception;
		}
		if (this.id != 0)
			GL15.glDeleteBuffers(this.id);
		this.id = next;
		this.capacity = nextCapacity;
		this.generation++;
	}

	@Override
	public void close()
	{
		if (this.id != 0)
			GL15.glDeleteBuffers(this.id);
		this.id = 0;
		this.used = 0;
		this.capacity = 0;
		this.generation = 0;
		this.free.clear();
	}

	record Range(int first, int count)
	{
	}
}
