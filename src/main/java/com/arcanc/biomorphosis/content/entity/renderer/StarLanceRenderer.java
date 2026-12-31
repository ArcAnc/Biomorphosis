/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.renderer;

import com.arcanc.biomorphosis.content.ability.client.AstralGeometry;
import com.arcanc.biomorphosis.content.ability.client.AstralVisuals;
import com.arcanc.biomorphosis.content.entity.StarLanceProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class StarLanceRenderer extends EntityRenderer<StarLanceProjectile>
{
	public StarLanceRenderer(EntityRendererProvider.Context context)
	{
		super(context);
	}

	@Override
	public void render(StarLanceProjectile lance, float yaw, float partialTick, PoseStack stack, MultiBufferSource source, int light)
	{
		AstralGeometry fx = new AstralGeometry(source, stack.last().pose());
		Vec3 direction = lance.getDeltaMovement().normalize();
		double age = Math.max(0, lance.tickCount - 1 + partialTick);
		double traveled = age * lance.getDeltaMovement().length();
		Vec3 tail = direction.scale(-Math.min(StarLanceProjectile.TRAIL_LENGTH, traveled));
		Vec3 tip = Vec3.ZERO;
		@Nullable Vec3 palm = lance.tickCount <= 3 ? AstralVisuals.launchPoint(lance.getOwner()) : null;
		if (palm != null)
		{
			Vec3 start = palm.subtract(lance.getPosition(partialTick));
			tip = start.lerp(Vec3.ZERO, Math.min(age, 1));
			double length = start.distanceTo(tip);
			tail = length <= StarLanceProjectile.TRAIL_LENGTH ? start : tip.lerp(start, StarLanceProjectile.TRAIL_LENGTH / length);
		}
		fx.streak(tail, tip, 0.015d, 0.22d, 0x149842FF, 0x705052FD);
		fx.streak(tail, tip, 0, 0.074d, 0x36FF603A, 0xFFFFA718);
		fx.streak(tail.lerp(tip, 0.35d), tip.add(direction.scale(0.42d)), 0.018d, 0.036d, 0x8DFCB331, 0xFFFFF8DE);
		Vec3 side = direction.cross(Math.abs(direction.y) > 0.95d ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		Vec3 up = direction.cross(side);
		double spread = Math.min(1, tail.distanceTo(tip));
		for (int strand = 0; strand < 2; strand++)
		{
			Vec3 last = tip;
			int color = strand == 0 ? 0xFF76F1FF : 0xFFE086FF;
			for (int i = 1; i <= 20; i++)
			{
				double t = i / 20.0d;
				double angle = t * Math.TAU * 1.6d + age * 0.72d + strand * Math.PI;
				double radius = spread * (0.075d + t * 0.16d);
				Vec3 point = tip.lerp(tail, t).add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
				fx.streak(last, point, 0.018d, 0.012d, AstralGeometry.fade(color, 1.05d - t), AstralGeometry.fade(color, 1 - t));
				if (i % 5 == 0)
					fx.spark(point, 0.13d * (1 - t), color);
				last = point;
			}
		}
		fx.star(tip, 0.36d, 0xFFFFBE37);
		fx.corona(tip, 0.16d, 0.065d, 0xA86CEBFF);
		super.render(lance, yaw, partialTick, stack, source, light);
	}

	@Override
	public ResourceLocation getTextureLocation(StarLanceProjectile entity)
	{
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
