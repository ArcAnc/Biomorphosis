/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.content.ability.astral.ConstellationState;
import com.arcanc.biomorphosis.content.entity.ForetellingEntity;
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import static com.arcanc.biomorphosis.content.ability.client.AstralGeometry.fade;
import static com.arcanc.biomorphosis.content.ability.client.AstralGeometry.orbit;

public final class AstralVisuals
{
	private static final Set<LivingEntity> OWNERS = new HashSet<>();
	private static final Map<Entity, Palm> PALMS = new WeakHashMap<>();
	private static final List<Flash> FLASHES = new ArrayList<>();
	private static final Vec3 X = new Vec3(1, 0, 0);
	private static final Vec3 Y = new Vec3(0, 1, 0);
	private static final int COLUMN_TICKS = 16;
	private static final int ESCAPE_TICKS = 18;

	private AstralVisuals()
	{
	}

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(AstralVisuals :: tick);
		NeoForge.EVENT_BUS.addListener(AstralVisuals :: leave);
		NeoForge.EVENT_BUS.addListener(AstralVisuals :: render);
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
		{
			if (!FLASHES.isEmpty() && Minecraft.getInstance().level != null)
				FLASHES.removeIf(flash -> flash.endsAt() <= Minecraft.getInstance().level.getGameTime());
		});
		NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) ->
		{
			if (event.getLevel().isClientSide())
			{
				FLASHES.clear();
				PALMS.clear();
				OWNERS.clear();
			}
		});
	}

	public static void palm(Entity caster, Vec3 point)
	{
		PALMS.put(caster, new Palm(point, caster.level().getGameTime()));
	}

	public static @Nullable Vec3 launchPoint(@Nullable Entity caster)
	{
		if (caster == null)
			return null;
		@Nullable Palm palm = PALMS.get(caster);
		return palm != null && caster.level().getGameTime() - palm.time <= 4 ? palm.point : null;
	}

	private record Palm(Vec3 point, long time)
	{
	}

	public static void column(Vec3 center)
	{
		if (Minecraft.getInstance().level != null)
			FLASHES.add(new Column(center, Minecraft.getInstance().level.getGameTime() + COLUMN_TICKS));
	}

	public static void escape(Vec3 start, Vec3 end)
	{
		if (Minecraft.getInstance().level != null)
			FLASHES.add(new Escape(start, end, Minecraft.getInstance().level.getGameTime() + ESCAPE_TICKS));
	}

	private interface Flash
	{
		long endsAt();

		void render(AstralGeometry fx, Vec3 camera, double time);
	}

	private record Escape(Vec3 start, Vec3 end, long endsAt) implements Flash
	{
		@Override
		public void render(AstralGeometry fx, Vec3 camera, double time)
		{
			double progress = Math.clamp(1 - (this.endsAt - time) / ESCAPE_TICKS, 0, 1);
			Vec3 from = this.start.subtract(camera);
			Vec3 to = this.end.subtract(camera);
			if (from.distanceToSqr(to) > 1)
			{
				double pulse = Math.sin(Math.PI * progress);
				for (int i = 0; i < 3; i++)
				{
					Vec3 last = from;
					for (int j = 1; j <= 24; j++)
					{
						double t = j / 24.0d;
						Vec3 point = from.lerp(to, t).add(0, Math.sin(t * Math.PI) * (1.35d + i * 0.27d), 0);
						double intensity = pulse * Math.max(0, 1 - Math.abs(t - progress) * 3);
						int tint = fade(i == 1 ? 0xDCFFD774 : 0xAC8762FF, intensity);
						fx.streak(last, point, 0.016d, 0.016d, tint, tint);
						if (intensity > 0.6d && j % 3 == 0)
							fx.spark(point, 0.15d, 0xEAFFF7D5);
						last = point;
					}
				}
			}
			burst(fx, from, progress, 0xFFB275FF);
			burst(fx, to, 1 - progress, 0xFF56E9FF);
		}

		private static void burst(AstralGeometry fx, Vec3 center, double phase, int tint)
		{
			double size = 1 - phase;
			fx.star(center, 0.85d * size * size, tint);
			fx.corona(center, 0.3d + phase * 1.6d, 0.21d * size, fade(tint, size));
			fx.ring(center.add(0, phase * 1.7d - 0.85d, 0), 0.55d + phase, 0.023d * size, 0, fade(0xFFFFCB55, size));
			for (int i = 0; i < 36; i++)
			{
				double y = (i + 0.5d) / 18 - 1;
				double radius = Math.sqrt(1 - y * y);
				Vec3 ray = orbit(i * 2.4d + phase * 0.8d, radius).add(0, y, 0);
				Vec3 point = center.add(ray.scale(phase * (2.1d + i % 4 * 0.3d)));
				int color = fade(i % 3 == 0 ? 0xFFFFDB72 : tint, size);
				fx.streak(point, point.subtract(ray.scale(0.55d * size)), 0.022d, 0, color, 0);
				fx.spark(point, size * 0.26d, color);
			}
		}
	}

	private record Column(Vec3 center, long endsAt) implements Flash
	{
		@Override
		public void render(AstralGeometry fx, Vec3 camera, double time)
		{
			Vec3 base = this.center.subtract(camera).add(0, 0.035d, 0);
			double age = 1 - Math.clamp((this.endsAt - time) / COLUMN_TICKS, 0, 1);
			double power = 1 - age * age;
			double width = Math.max(0, 1 - age * 1.4d);
			Vec3 tip = base.add(0, ForetellingEntity.COLUMN_HEIGHT, 0);
			fx.streak(base, tip, width * 0.95d, width * 0.54d, 0x799449FF, 0x11433AFF);
			fx.streak(base, tip, width * 0.43d, width * 0.12d, 0xFFFF9728, 0xC4FFCB5B);
			fx.streak(base, tip, width * 0.22d, width * 0.04d, 0xFFFFF4EA, 0xFFFFF4A1);
			fx.star(base.add(0, 0.25d, 0), 1.1d * width, 0xFFFF9F31);
			fx.ring(base, 0.8d + age * 1.25d, 0.045d * power, 0, fade(0xD69B5CFF, power));
			fx.sigil(base, 1.15d, age * 0.65d, power, 0xDCB372FF);
			for (int i = 0; i < 2; i++)
			{
				Vec3 last = base;
				for (int j = 1; j <= 28; j++)
				{
					double t = j / 28.0d;
					double theta = t * 9 + age * 5 + i * Math.PI;
					Vec3 point = base.lerp(tip, t).add(orbit(theta, 0.28d + 0.43d * Math.sin(t * Math.PI)));
					int tint = fade(i == 0 ? 0xFFB36AFF : 0xFFFFBB42, power * (1 - t));
					fx.streak(last, point, 0.033d * power, 0.025d * power, tint, tint);
					last = point;
				}
			}
			fx.ring(base.lerp(tip, age), 0.35d + age * 0.7d, 0.03d * power, 0, fade(0xE5FFCB50, power));
			for (int i = 0; i < 12; i++)
			{
				double angle = i * Math.TAU / 12 + age * 0.65d;
				Vec3 a = base.add(orbit(angle, 1.15d));
				int gold = fade(0xDFFFCA55, power);
				double height = (1.2d + i % 4) * (0.4d + age);
				Vec3 ember = a.add(0, height, 0);
				fx.streak(a, ember, 0.025d * power, 0.007d, fade(0xCA9750FF, power), gold);
				fx.spark(ember, 0.25d * power, gold);
			}
		}
	}

	private static void tick(EntityTickEvent.Post event)
	{
		if (event.getEntity() instanceof LivingEntity caster && caster.level().isClientSide())
		{
			if (caster.hasData(DataAttachmentsReg.CONSTELLATION))
				OWNERS.add(caster);
			else if (!OWNERS.isEmpty())
				OWNERS.remove(caster);
		}
	}

	private static void leave(EntityLeaveLevelEvent event)
	{
		if (event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity caster)
		{
			OWNERS.remove(caster);
			PALMS.remove(caster);
		}
	}

	private static void render(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || OWNERS.isEmpty() && FLASHES.isEmpty())
			return;

		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		Vec3 camera = event.getCamera().getPosition();
		PoseStack stack = event.getPoseStack();
		MultiBufferSource.BufferSource source = Minecraft.getInstance().renderBuffers().bufferSource();
		AstralGeometry fx = new AstralGeometry(source, stack.last().pose());
		Set<Integer> stars = new HashSet<>();
		Set<Long> lines = new HashSet<>();
		if (Minecraft.getInstance().level != null)
			for (Flash flash : FLASHES)
				flash.render(fx, camera, Minecraft.getInstance().level.getGameTime() + (double)partial);
		for (LivingEntity caster : OWNERS)
		{
			if (caster.isRemoved() || !caster.hasData(DataAttachmentsReg.CONSTELLATION))
				continue;
			ConstellationState state = caster.getData(DataAttachmentsReg.CONSTELLATION);
			long now = caster.level().getGameTime();
			if (now >= state.expiresAt())
				continue;
			float pulse = state.pulseAt() < 0 ? -1 : (now - state.pulseAt() + partial) / 8.0f;
			List<LivingEntity> members = new ArrayList<>(state.members().size());
			for (ConstellationState.Member member : state.members())
			{
				@Nullable LivingEntity entity = member.resolve(caster.level());
				if (entity == null || !entity.isAlive())
					continue;
				Vec3 point = marker(entity, partial, camera);
				if (stars.add(entity.getId()))
				{
					double phase = (now % 120 + partial) * Math.TAU / 60 + entity.getId();
					fx.star(point, 0.24d + Math.sin(phase * 2) * 0.035d, 0xFFFFAD25);
					if (point.lengthSqr() < 36 * 36)
					{
						fx.ring(point, 0.28d, 0.012d, 0.38f, 0xBDA774FF);
						for (int i = 0; i < 3; i++)
						{
							Vec3 gem = point.add(orbit(phase + i * Math.TAU / 3, 0.28d).xRot(-0.38f));
							fx.spark(gem, 0.11d, 0xFF6CF6FF);
						}
					}
				}
				for (LivingEntity other : members)
				{
					int low = Math.min(entity.getId(), other.getId());
					int high = Math.max(entity.getId(), other.getId());
					Vec3 start = marker(other, partial, camera);
					if (lines.add((long)low << 32 | high & 0xFFFFFFFFL))
					{
						fx.streak(start, point, 0.036d, 0.036d, 0x24FF8120, 0x24FF8120);
						fx.streak(start, point, 0.012d, 0.012d, 0xBEFF9010, 0xBEFFC034);
						double drift = ((now + low) % 48 + partial) / 48;
						fx.spark(start.lerp(point, drift), 0.12d, 0xFFFFE29C);
					}
					if (pulse >= 0 && pulse <= 1)
					{
						Vec3 head = start.lerp(point, pulse);
						fx.streak(start.lerp(point, Math.max(0, pulse - 0.4d)), head, 0, 0.065d, 0, 0xD14FE6FF);
						fx.star(head, 0.22d, 0xFF6AEAFF);
					}
				}
				members.add(entity);
			}
		}
		source.endBatch(AstralGeometry.GLOW);
	}

	private static Vec3 marker(LivingEntity entity, float partial, Vec3 camera)
	{
		return entity.getPosition(partial).subtract(camera).add(0, entity.getBbHeight() + 0.48d, 0);
	}

	public static void beam(VertexConsumer buffer, Matrix4f pose, Vec3 from, Vec3 to, double width, int color)
	{
		Vec3 direction = to.subtract(from).normalize();
		Vec3 side = direction.cross(Math.abs(direction.y) > 0.99d ? X : Y).normalize().scale(width);
		Vec3 up = direction.cross(side);
		quad(buffer, pose, from.add(side), to.add(side), to.subtract(side), from.subtract(side), color);
		quad(buffer, pose, from.add(up), to.add(up), to.subtract(up), from.subtract(up), color);
	}

	public static void quad(VertexConsumer buffer, Matrix4f pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color)
	{
		vertex(buffer, pose, a, color);
		vertex(buffer, pose, b, color);
		vertex(buffer, pose, c, color);
		vertex(buffer, pose, d, color);
		vertex(buffer, pose, d, color);
		vertex(buffer, pose, c, color);
		vertex(buffer, pose, b, color);
		vertex(buffer, pose, a, color);
	}

	private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 point, int color)
	{
		buffer.addVertex(pose, (float)point.x, (float)point.y, (float)point.z).setColor(color);
	}
}
