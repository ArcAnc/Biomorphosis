/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.renderer;

import com.arcanc.biomorphosis.content.ability.client.AstralVisuals;
import com.arcanc.biomorphosis.content.entity.ForetellingEntity;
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

public final class ForetellingRenderer extends EntityRenderer<ForetellingEntity>
{
	public ForetellingRenderer(EntityRendererProvider.Context context)
	{
		super(context);
	}

	@Override
	public void render(ForetellingEntity spell, float yaw, float partialTick, PoseStack stack, MultiBufferSource source, int light)
	{
		Matrix4f pose = stack.last().pose();
		VertexConsumer buffer = source.getBuffer(RenderType.lightning());
		Vec3 center = new Vec3(0, 0.014d, 0);
		for (int i = 0; i < 32; i++)
		{
			Vec3 from = new Vec3(0.44d, 0, 0).yRot(i * (float)Math.PI / 16);
			Vec3 to = from.yRot((float)Math.PI / 16);
			AstralVisuals.beam(buffer, pose, center.add(from), center.add(to), 0.009d, 0x426E5322);
			if (i % 8 == 0)
			{
				Vec3 inner = from.yRot((float)Math.PI / 4).scale(0.32d);
				AstralVisuals.beam(buffer, pose, center.add(from), center.add(inner), 0.012d, 0x556E5322);
				AstralVisuals.beam(buffer, pose, center.add(inner), center.add(from.yRot((float)Math.PI / 2)), 0.012d, 0x556E5322);
			}
		}
	}

	@Override
	public ResourceLocation getTextureLocation(ForetellingEntity entity)
	{
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
