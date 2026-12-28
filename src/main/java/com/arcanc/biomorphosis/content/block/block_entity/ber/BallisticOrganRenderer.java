/**
 * @author ArcAnc
 * Created at: 18.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.block_entity.ber;

import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity.Aim;
import com.arcanc.biomorphosis.content.transport.ballistic.client.BallisticAimScreen;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import com.arcanc.pulselib.content.animatable.PAnimationController;
import com.arcanc.pulselib.content.model.animation.PPose;
import com.arcanc.pulselib.content.model.baked.PBakedBone;
import com.arcanc.pulselib.content.model.baked.PBakedModel;
import com.arcanc.pulselib.content.model.baked.PMeshRenderContext;
import com.arcanc.pulselib.content.renderer.PBlockRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.data.gecko.MolangParser;
import com.arcanc.pulselib.util.PRenderTypes;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;

public final class BallisticOrganRenderer extends PBlockRenderer<BioBallisticOrganBlockEntity>
{
	public static final ResourceLocation TEXTURE = Database.rl("block/transfer_system/ballistic");
	public static final PModelData LAUNCHER = PModelData.block(Database.rl("ballistic_sender"));
	public static final PModelData RECEIVER = PModelData.block(Database.rl("ballistic_receiver"));

	public BallisticOrganRenderer(BlockEntityRendererProvider.Context context)
	{
		super(LAUNCHER, PRenderTypes.RenderTypeProvider :: trianglesCutout);
	}

	public static void registerTextures(PModelRegistrar registrar)
	{
		registrar.model(LAUNCHER).texture("ballistic", TEXTURE);
		registrar.model(RECEIVER).texture("ballistic", TEXTURE);
	}

	@Override
	public PModelData getModelData(BioBallisticOrganBlockEntity organ)
	{
		return organ.isLauncher() ? LAUNCHER : RECEIVER;
	}

	@Override
	public void preSubmit(PoseStack poseStack, BioBallisticOrganBlockEntity organ, Function<ResourceLocation, RenderType> renderType,
						  MultiBufferSource buffers, int light, int overlay, float partialTick, @Nullable Object... additionalData)
	{
		PBakedModel model = getModel(organ);
		if (model == null)
			return;
		BioBallisticOrganBlockEntity.AnimationSample sample = organ.animation(partialTick);
		PAnimationController<BioBallisticOrganBlockEntity> controller = PLibHelper.getManager(organ).getControllers().get(BioBallisticOrganBlockEntity.ANIMATION_CONTROLLER);
		controller.play(sample.clip());
		if (sample.tick() >= 0)
			controller.seek(model, sample.tick());
	}

	@Override
	protected void perBoneSubmit(BioBallisticOrganBlockEntity organ, PoseStack poseStack, PBakedBone bone, PPose pose,
								 Collection<PAnimationController<BioBallisticOrganBlockEntity>> controllers,
								 Map<PAnimationController<BioBallisticOrganBlockEntity>, MolangParser.Context> molangContexts,
								 PMeshRenderContext inherited, float partialTick)
	{
		boolean yaw = "aim_yaw".equals(bone.name());
		if (yaw || "aim_pitch".equals(bone.name()))
		{
			BioBallisticOrganBlockEntity.Aim preview = BallisticAimScreen.preview(organ.getBlockPos());
			BioBallisticOrganBlockEntity.Aim start = preview == null ? organ.aimStart() : preview;
			BioBallisticOrganBlockEntity.Aim target = preview == null ? organ.aimTarget() : null;
			PBakedModel model = getModel(organ);
			if (model != null && (start != null || target != null))
			{
				int index = model.boneIndex(bone);
				Quaternionf rotation = start == null ? new Quaternionf(pose.rotation(index)) : rotation(start, yaw);
				if (target != null)
					rotation.slerp(rotation(target, yaw), organ.aimProgress(partialTick));
				pose.rotation(index, rotation);
			}
		}
		super.perBoneSubmit(organ, poseStack, bone, pose, controllers, molangContexts, inherited, partialTick);
	}

	private static Quaternionf rotation(Aim aim, boolean yaw)
	{
		return yaw ? new Quaternionf().rotationY(aim.yaw()) : new Quaternionf().rotationX(aim.pitch());
	}
}
