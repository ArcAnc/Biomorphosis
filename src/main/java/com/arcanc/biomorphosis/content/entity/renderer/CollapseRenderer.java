/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.renderer;

import com.arcanc.biomorphosis.content.ability.client.AstralGeometry;
import com.arcanc.biomorphosis.content.ability.client.AstralVisuals;
import com.arcanc.biomorphosis.content.entity.CollapseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class CollapseRenderer extends EntityRenderer<CollapseEntity>
{
	public CollapseRenderer(EntityRendererProvider.Context context)
	{
		super(context);
	}

	@Override
	public void render(CollapseEntity spell, float yaw, float partialTick, PoseStack stack, MultiBufferSource source, int light)
	{
		Matrix4f pose = stack.last().pose();
		float age = spell.age() + partialTick;
		stack.pushPose();
		stack.mulPose(this.entityRenderDispatcher.cameraOrientation());
		VertexConsumer dark = source.getBuffer(RenderType.debugQuads());
		for (int i = 0; i < 40; i++)
		{
			Vec3 a = new Vec3(0.52d, 0, 0).zRot(i * (float)Math.PI / 20);
			Vec3 b = a.zRot((float)Math.PI / 20);
			Vec3 innerA = a.scale(0.76d).add(0, 0, 0.35d);
			Vec3 innerB = b.scale(0.76d).add(0, 0, 0.35d);
			Vec3 front = new Vec3(0, 0, 0.52d);
			AstralVisuals.quad(dark, stack.last().pose(), front, innerA, innerB, front, 0xFF0B0614);
			AstralVisuals.quad(dark, stack.last().pose(), innerA, a, b, innerB, 0xFF1F122D);
		}
		stack.popPose();
		AstralGeometry fx = new AstralGeometry(source, pose);
		fx.corona(Vec3.ZERO, 0.51d, 0.11d, 0xFFFFBA34);
		fx.corona(Vec3.ZERO, 0.55d, 0.63d, 0xA29140FF);
		fx.corona(Vec3.ZERO, 0.58d, 0.035d, 0xF6FFF1B9);
		float tilt = 0.36f + 0.1f * (float)Math.sin(age * 0.09d);
		fx.ring(Vec3.ZERO, 0.81d, 0.26d, tilt, 0x43FF721B);
		fx.ring(Vec3.ZERO, 1.08d, 0.017d, tilt, 0xF3FFC55A);
		fx.ring(Vec3.ZERO, 1.32d, 0.012d, tilt, 0xABAD60FF);
		fx.ring(Vec3.ZERO, 1.53d, 0.009d, -tilt, 0x7C546DFF);
		for (int i = 0; i < 6; i++)
		{
			double angle = age * 0.14d + i * Math.TAU / 6;
			Vec3 last = AstralGeometry.orbit(angle, 0.58d).xRot(-tilt);
			for (int j = 1; j <= 22; j++)
			{
				double t = j / 22.0d;
				Vec3 next = AstralGeometry.orbit(angle - t * 3.8d, 0.58d + t * t * 1.9d).xRot(-tilt);
				int tint = AstralGeometry.fade(t < 0.45d ? 0xE2FFAF32 : 0xBF9F5AFF, 1 - t);
				fx.streak(last, next, 0.047d * (1 - t), 0.038d * (1 - t), tint, tint);
				last = next;
			}
			fx.star(AstralGeometry.orbit(angle, 1.32d).xRot(-tilt), 0.11d, 0xFF78EFFF);
		}
		for (int i = 0; i < 48; i++)
		{
			double phase = 1 - (age + i * 13) % 30 / 30;
			double angle = i * 2.4d + age * 0.075d + 2 * (1 - phase);
			double radius = 0.55d + phase * (CollapseEntity.RADIUS - 0.55d);
			double height = Math.sin(i * 7.0d) * radius * 0.43d;
			Vec3 point = AstralGeometry.orbit(angle, radius).add(0, height, 0);
			Vec3 tail = AstralGeometry.orbit(angle - 0.15d, radius + 0.24d).add(0, height * 1.1d, 0);
			int color = i % 3 == 0 ? 0xFFFFBB44 : 0xFFA077FF;
			fx.streak(tail, point, 0, 0.019d, 0, color);
			fx.spark(point, 0.095d + (1 - phase) * 0.06d, color);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(CollapseEntity entity)
	{
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
