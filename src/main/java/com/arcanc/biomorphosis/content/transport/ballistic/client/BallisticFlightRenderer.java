/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic.client;

import com.arcanc.biomorphosis.content.network.packets.S2CBallisticFlight;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticFlight.Segment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class BallisticFlightRenderer
{
	private static final ResourceLocation TEXTURE = Database.rl("textures/block/transfer_system/ballistic.png");
	private static final int SIDES = 12;
	private static final List<Face> MESH = bake();
	private static final ArrayDeque<List<Segment>> PENDING = new ArrayDeque<>();
	private static boolean holding;
	private static List<Segment> current = List.of();
	private static @Nullable ClientLevel level;

	private BallisticFlightRenderer()
	{
	}

	private static void changeLevel(@Nullable ClientLevel next)
	{
		if (level != next)
		{
			level = next;
			holding = false;
			current = List.of();
			PENDING.clear();
		}
	}

	public static void receive(S2CBallisticFlight packet)
	{
		changeLevel(RenderHelper.mc().level);
		if (level == null || !level.dimension().location().equals(packet.dimension()))
			return;
		// Bound presentation latency when several server ticks arrive together.
		if (PENDING.size() == 2)
			PENDING.removeFirst();
		PENDING.addLast(packet.segments());
	}

	public static void tick(ClientTickEvent.Pre event)
	{
		Minecraft game = RenderHelper.mc();
		changeLevel(game.level);
		if (game.isPaused())
			return;
		// Bridge a single late packet without extrapolating through a collision.
		holding = !holding && !current.isEmpty() && PENDING.isEmpty();
		if (!holding)
			current = PENDING.isEmpty() ? List.of() : PENDING.removeFirst();
	}

	public static void render(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || current.isEmpty() ||
				level == null || level != RenderHelper.mc().level)
			return;

		Vec3 camera = event.getCamera().getPosition();
		PoseStack poses = event.getPoseStack();
		MultiBufferSource.BufferSource buffers = RenderHelper.mc().renderBuffers().bufferSource();
		RenderType shell = RenderType.entitySolid(TEXTURE);
		VertexConsumer vertices = buffers.getBuffer(shell);
		float partial = holding ? 1 : event.getPartialTick().getGameTimeDeltaPartialTick(false);
		for (S2CBallisticFlight.Segment segment : current)
		{
			Vector3f delta = segment.delta();
			Vec3 center = segment.start().add(delta.x * partial, delta.y * partial, delta.z * partial);
			BlockPos pos = BlockPos.containing(center);
			if (!level.hasChunkAt(pos) || !event.getFrustum().isVisible(AABB.ofSize(center, 0.6, 0.6, 0.6)))
				continue;

			int light = LevelRenderer.getLightColor(level, pos);
			poses.pushPose();
			poses.translate(center.x - camera.x, center.y - camera.y, center.z - camera.z);
			float yaw = (float)Math.atan2(delta.x, delta.z);
			float pitch = (float)Math.atan2(-delta.y, Math.hypot(delta.x, delta.z));
			poses.mulPose(new Quaternionf().rotationYXZ(yaw, pitch, (segment.age() + partial) * 0.24f));
			for (BallisticFlightRenderer.Face face : MESH)
				face.draw(vertices, poses.last(), light);
			poses.popPose();
		}
		buffers.endBatch(shell);
	}

	// The organ texture has 16px patches of muscle, bone and amber membrane.
	private enum Tissue
	{
		MUSCLE(0, 0), BONE(48, 0), MEMBRANE(48, 16);

		private final float u;
		private final float v;

		Tissue(int x, int y)
		{
			this.u = (x + 1) / 64f;
			this.v = (y + 1) / 64f;
		}
	}

	// Local +Z points along the flight segment. Four swept ribs taper into the tail.
	private record Ring(double z, double radius, double rib, Tissue tissue)
	{
		private Vec3 point(int side)
		{
			double angle = side * Math.TAU / SIDES;
			double r = this.radius + (side % 3 == 0 ? this.rib : 0);
			return new Vec3(r * Math.cos(angle), r * Math.sin(angle), this.z);
		}
	}

	private static List<Face> bake()
	{
		List<BallisticFlightRenderer.Ring> rings = List.of(
				new Ring(-0.23, 0, 0, Tissue.MEMBRANE),
				new Ring(-0.19, 0.045, 0.082, Tissue.BONE),
				new Ring(-0.11, 0.082, 0.056, Tissue.MUSCLE),
				new Ring(-0.047, 0.126, 0.014, Tissue.MUSCLE),
				new Ring(-0.035, 0.119, 0, Tissue.MEMBRANE),
				new Ring(0.015, 0.119, 0, Tissue.BONE),
				new Ring(0.03, 0.14, 0, Tissue.MUSCLE),
				new Ring(0.12, 0.114, 0.012, Tissue.BONE),
				new Ring(0.195, 0.062, 0, Tissue.BONE),
				new Ring(0.245, 0, 0, Tissue.BONE));
		ArrayList<BallisticFlightRenderer.Face> faces = new ArrayList<Face>();
		for (int i = 1; i < rings.size(); i++)
		{
			BallisticFlightRenderer.Ring back = rings.get(i - 1);
			BallisticFlightRenderer.Ring front = rings.get(i);
			for (int side = 0; side < SIDES; side++)
			{
				Vec3 a = back.point(side);
				Vec3 b = back.point(side + 1);
				Vec3 c = front.point(side + 1);
				Vec3 d = front.point(side);
				Vec3 normal = c.subtract(a).cross(d.subtract(b)).normalize();
				faces.add(new Face(a, b, c, d, normal, back.tissue()));
			}
		}
		return List.copyOf(faces);
	}

	private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, Tissue tissue)
	{
		private void draw(VertexConsumer vertices, PoseStack.Pose pose, int light)
		{
			if (this.tissue == Tissue.MEMBRANE)
				light = LightTexture.FULL_BRIGHT;
			float u = this.tissue.u;
			float v = this.tissue.v;
			float span = 14 / 64f;
			vertex(vertices, pose, this.a, u, v, light);
			vertex(vertices, pose, this.b, u + span, v, light);
			vertex(vertices, pose, this.c, u + span, v + span, light);
			vertex(vertices, pose, this.d, u, v + span, light);
		}

		private void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 point, float u, float v, int light)
		{
			vertices.addVertex(pose, (float)point.x, (float)point.y, (float)point.z).
					setColor(0xffffffff).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).
					setNormal(pose, (float)this.normal.x, (float)this.normal.y, (float)this.normal.z);
		}
	}
}
