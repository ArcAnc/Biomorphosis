/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.mesh;

public final class GuiMesh
{
	public record Resolution(int horizontal, int vertical)
	{
		public static final Resolution SIMPLE = new Resolution(1, 1);
		public static final Resolution LOW = new Resolution(8, 4);
		public static final Resolution MEDIUM = new Resolution(16, 8);
		public static final Resolution HIGH = new Resolution(32, 16);

		public Resolution
		{
			if (horizontal < 1 || vertical < 1 || horizontal > 256 || vertical > 256)
				throw new IllegalArgumentException("Grid segments must be in [1, 256]");
		}
	}

	public record Uv(float minU, float minV, float maxU, float maxV)
	{
		public static final Uv FULL = new Uv(0, 0, 1, 1);

		public Uv
		{
			if (! Float.isFinite(minU) || ! Float.isFinite(minV) || ! Float.isFinite(maxU) || ! Float.isFinite(maxV) || maxU < minU || maxV < minV)
				throw new IllegalArgumentException("Invalid UV rectangle");
		}

		public static Uv pixels(float x, float y, float width, float height, int atlasWidth, int atlasHeight)
		{
			if (width < 1 || height < 1 || atlasWidth <= 0 || atlasHeight <= 0)
				throw new IllegalArgumentException("Invalid atlas region");
			return new Uv((x + 0.5f) / atlasWidth, (y + 0.5f) / atlasHeight, (x + width - 0.5f) / atlasWidth, (y + height - 0.5f) / atlasHeight);
		}
	}

	private final float[] vertices;
	private final int[] indices;

	public GuiMesh(float width, float height, Resolution resolution, Uv uv)
	{
		if (! Float.isFinite(width) || ! Float.isFinite(height) || width <= 0 || height <= 0)
			throw new IllegalArgumentException("Positive finite mesh size required");
		int columns = resolution.horizontal() + 1;
		this.vertices = new float[columns * (resolution.vertical() + 1) * 4];
		this.indices = new int[resolution.horizontal() * resolution.vertical() * 6];
		int cursor = 0;
		for (int y = 0; y <= resolution.vertical(); y++)
			for (int x = 0; x <= resolution.horizontal(); x++)
			{
				float fx = x / (float) resolution.horizontal();
				float fy = y / (float) resolution.vertical();
				this.vertices[cursor++] = fx * width;
				this.vertices[cursor++] = fy * height;
				this.vertices[cursor++] = uv.minU() + fx * (uv.maxU() - uv.minU());
				this.vertices[cursor++] = uv.minV() + fy * (uv.maxV() - uv.minV());
			}
		cursor = 0;
		for (int y = 0; y < resolution.vertical(); y++)
			for (int x = 0; x < resolution.horizontal(); x++)
			{
				int a = y * columns + x;
				int b = a + columns;
				this.indices[cursor++] = a;
				this.indices[cursor++] = b;
				this.indices[cursor++] = a + 1;
				this.indices[cursor++] = a + 1;
				this.indices[cursor++] = b;
				this.indices[cursor++] = b + 1;
			}
	}

	public int vertexCount()
	{
		return this.vertices.length / 4;
	}

	public int indexCount()
	{
		return this.indices.length;
	}

	public float x(int vertex)
	{
		return this.vertices[vertex * 4];
	}

	public float y(int vertex)
	{
		return this.vertices[vertex * 4 + 1];
	}

	public float u(int vertex)
	{
		return this.vertices[vertex * 4 + 2];
	}

	public float v(int vertex)
	{
		return this.vertices[vertex * 4 + 3];
	}

	public int index(int index)
	{
		return this.indices[index];
	}
}
