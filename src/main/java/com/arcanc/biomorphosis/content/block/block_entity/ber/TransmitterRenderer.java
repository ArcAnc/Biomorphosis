/**
 * @author ArcAnc
 * Created at: 21.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.block_entity.ber;

import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import com.arcanc.pulselib.content.renderer.PBlockRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.util.PRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

public final class TransmitterRenderer extends PBlockRenderer<BioFluidTransmitter>
{
	public static final PModelData MODEL = PModelData.block(Database.rl("transmitter"));

	public TransmitterRenderer(BlockEntityRendererProvider.Context context)
	{
		super(MODEL, PRenderTypes.RenderTypeProvider :: trianglesCutout);
	}

	public static void registerTextures(PModelRegistrar registrar)
	{
		registrar.model(MODEL).
				texture("ballistic", BallisticOrganRenderer.TEXTURE);
	}

	@Override
	protected Direction getAnimatableFacing(BioFluidTransmitter transmitter)
	{
		return transmitter.getBlockState().getValue(BioFluidTransmitterBlock.FACING);
	}

	@Override
	protected void tryRotateToRealRotation(PoseStack poseStack, Direction facing)
	{
		if (facing == Direction.DOWN)
			return;

		poseStack.translate(0, 0.5, 0);
		switch (facing)
		{
			case NORTH -> poseStack.mulPose(Axis.XP.rotationDegrees(90));
			case SOUTH -> poseStack.mulPose(Axis.XP.rotationDegrees(-90));
			case UP -> poseStack.mulPose(Axis.XP.rotationDegrees(180));
			case EAST -> poseStack.mulPose(Axis.ZP.rotationDegrees(90));
			case WEST -> poseStack.mulPose(Axis.ZP.rotationDegrees(-90));
		}
		poseStack.translate(0, -0.5, 0);
	}

	@Override
	public void preSubmit(PoseStack poseStack, BioFluidTransmitter transmitter, Function<ResourceLocation, RenderType> renderType,
						  MultiBufferSource buffers, int light, int overlay, float partialTick, @Nullable Object... additionalData)
	{
		Rotation roll = transmitter.getBlockState().getValue(BioFluidTransmitterBlock.ROLL);
		if (roll != Rotation.NONE)
			poseStack.mulPose(Axis.YN.rotationDegrees(roll.rotate(0, 4) * 90));
	}
}
