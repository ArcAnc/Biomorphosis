/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.util.helper.MathHelper.ColorHelper;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class AstralGeometry
{
	public static final RenderType GLOW = RenderType.create("biomorphosis_astral",
			DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 16384, false, false,
			RenderType.CompositeState.builder().
					setShaderState(RenderType.RENDERTYPE_LIGHTNING_SHADER).
					setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY).
					setDepthTestState(RenderType.LEQUAL_DEPTH_TEST).
					setWriteMaskState(RenderType.COLOR_WRITE).
					setCullState(RenderType.NO_CULL).
					createCompositeState(false));

	private static final int SEGMENTS = 32;
	private static final double[] COS = new double[SEGMENTS + 1];
	private static final double[] SIN = new double[SEGMENTS + 1];

	static
	{
		for (int i = 0; i <= SEGMENTS; i++)
		{
			COS[i] = Math.cos(i * Math.TAU / SEGMENTS);
			SIN[i] = Math.sin(i * Math.TAU / SEGMENTS);
		}
	}

	private final VertexConsumer buffer;
	private final Matrix4f pose;
	private final Vec3 horizontal;
	private final Vec3 vertical;
	private final Vec3 view;

	public AstralGeometry(MultiBufferSource source, Matrix4f pose)
	{
		this.buffer = source.getBuffer(GLOW);
		this.pose = pose;
		Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		this.horizontal = new Vec3(camera.getLeftVector());
		this.vertical = new Vec3(camera.getUpVector());
		this.view = new Vec3(camera.getLookVector());
	}

	public static int fade(int color, double factor)
	{
		return ColorHelper.color((int)(ColorHelper.alpha(color) * Math.clamp(factor, 0, 1)), color);
	}

	public static Vec3 orbit(double angle, double radius)
	{
		return new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
	}

	public void halo(Vec3 center, double radius, int color)
	{
		int edge = ColorHelper.transparent(color);
		Vec3 a = center.add(this.horizontal.scale(radius));
		for (int i = 2; i <= SEGMENTS; i += 2)
		{
			Vec3 b = center.add(this.horizontal.scale(radius * COS[i])).add(this.vertical.scale(radius * SIN[i]));
			gradient(center, center, a, b, color, edge);
			a = b;
		}
	}

	public void spark(Vec3 point, double size, int color)
	{
		Vec3 width = this.horizontal.scale(size);
		Vec3 height = this.vertical.scale(size);
		int edge = ColorHelper.transparent(color);
		rays(point, width.scale(0.19d), height, color, edge);
		rays(point, height.scale(0.14d), width, color, edge);
	}

	private void rays(Vec3 point, Vec3 halfWidth, Vec3 length, int color, int edge)
	{
		Vec3 a = point.add(halfWidth);
		Vec3 b = point.subtract(halfWidth);
		Vec3 top = point.add(length);
		Vec3 bottom = point.subtract(length);
		gradient(a, b, top, top, color, edge);
		gradient(a, b, bottom, bottom, color, edge);
	}

	public void star(Vec3 point, double size, int tint)
	{
		halo(point, size * 1.85d, fade(tint, 0.32d));
		halo(point, size * 0.75d, fade(tint, 0.72d));
		spark(point, size * 1.5d, tint);
		spark(point, size, 0xFFFFF7D1);
	}

	public void ring(Vec3 center, double radius, double width, float tilt, int color)
	{
		Vec3 axis = new Vec3(0, Math.sin(tilt), Math.cos(tilt));
		band(center, new Vec3(1, 0, 0), axis, radius - width, radius + width, color, color);
	}

	public void sigil(Vec3 center, double radius, double angle, double power, int color)
	{
		int gold = fade(0xC8FFAF36, power);
		int accent = fade(color, power);
		ring(center, radius, 0.013d, 0, gold);
		ring(center, radius * 0.81d, 0.01d, 0, accent);
		for (int i = 0; i < 8; i++)
		{
			double theta = angle + i * Math.PI / 4;
			Vec3 point = center.add(orbit(theta, radius * 0.81d));
			Vec3 outer = center.add(orbit(theta, radius * 1.12d));
			Vec3 corner = center.add(orbit(theta + Math.PI / 2, radius * 0.81d));
			streak(point, corner, 0.01d, 0.01d, accent, gold);
			streak(point, outer, 0.036d, 0, gold, accent);
			spark(outer, 0.12d * power, gold);
			for (int j = 1; j <= 3; j++)
			{
				double tick = theta + j * Math.PI / 16;
				Vec3 inner = center.add(orbit(tick, radius * (j == 2 ? 0.87d : 0.94d)));
				streak(inner, center.add(orbit(tick, radius)), 0.009d, 0.009d, gold, gold);
			}
		}
	}

	public void corona(Vec3 center, double radius, double width, int color)
	{
		band(center, this.horizontal, this.vertical, radius, radius + width, color, ColorHelper.transparent(color));
	}

	private void band(Vec3 center, Vec3 x, Vec3 y, double inner, double outer, int inside, int outside)
	{
		Vec3 a = center.add(x.scale(inner));
		Vec3 b = center.add(x.scale(outer));
		for (int i = 1; i <= SEGMENTS; i++)
		{
			Vec3 axis = x.scale(COS[i]).add(y.scale(SIN[i]));
			Vec3 c = center.add(axis.scale(inner));
			Vec3 d = center.add(axis.scale(outer));
			gradient(a, c, d, b, inside, outside);
			a = c;
			b = d;
		}
	}

	public void streak(Vec3 start, Vec3 end, double startWidth, double endWidth, int from, int to)
	{
		Vec3 side = end.subtract(start).cross(this.view).normalize();
		Vec3 a = side.scale(startWidth);
		Vec3 b = side.scale(endWidth);
		gradient(start.add(a), start.subtract(a), end.subtract(b), end.add(b), from, to);
	}

	private void gradient(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int start, int end)
	{
		vertex(a, start);
		vertex(b, start);
		vertex(c, end);
		vertex(d, end);
	}

	private void vertex(Vec3 point, int color)
	{
		this.buffer.addVertex(this.pose, (float)point.x, (float)point.y, (float)point.z).setColor(color);
	}
}
