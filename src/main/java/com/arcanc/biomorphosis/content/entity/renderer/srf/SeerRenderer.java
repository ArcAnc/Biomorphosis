/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.renderer.srf;

import com.arcanc.biomorphosis.content.ability.astral.AstralAbility;
import com.arcanc.biomorphosis.content.ability.client.AstralGeometry;
import com.arcanc.biomorphosis.content.ability.client.AstralVisuals;
import com.arcanc.biomorphosis.content.entity.srf.Seer;
import com.arcanc.biomorphosis.content.registration.AbilityReg;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import com.arcanc.pulselib.content.animatable.PAnimationController;
import com.arcanc.pulselib.content.model.animation.PAnimationType;
import com.arcanc.pulselib.content.model.baked.PBakedBone;
import com.arcanc.pulselib.content.model.baked.PBakedModel;
import com.arcanc.pulselib.content.model.baked.PMeshRenderContext;
import com.arcanc.pulselib.content.renderer.PEntityRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.util.PRenderTypes;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public final class SeerRenderer extends PEntityRenderer<Seer>
{
	private static final float MODEL_SCALE = 1.9f / 2.073125f;
	private static final PModelData MODEL_DATA = PModelData.entity(Database.rl("seer"));
	private static final ResourceLocation TEXTURE = Database.rl("entity/srf/seer/0");

	private static final Vec3 PALM = new Vec3(0, -0.11d, -0.12d);
	private static final List<CastVisual> CASTS = List.of(
			new CastVisual(Seer.Gesture.STAR_LANCE, AbilityReg.STAR_LANCE, 0xDDD898FF),
			new CastVisual(Seer.Gesture.CONSTELLATION, AbilityReg.CONSTELLATION, 0xDD4BE8FF),
			new CastVisual(Seer.Gesture.COLLAPSE, AbilityReg.COLLAPSE, 0xDDA04CFF),
			new CastVisual(Seer.Gesture.FORETELLING, AbilityReg.FORETELLING, 0xDDD898FF));

	private @Nullable Matrix4f palm;

	private record CastVisual(Seer.Gesture gesture, Supplier<AstralAbility> ability, int accent)
	{
	}

	public SeerRenderer(EntityRendererProvider.Context ctx)
	{
		super(ctx, MODEL_DATA,
				PRenderTypes.RenderTypeProvider :: trianglesCutout);
	}

	@Override
	public void trueSubmit(PoseStack poseStack, Seer animatable, Function<ResourceLocation, RenderType> renderType, MultiBufferSource bufferSource, int packedLight, int packedOverlay, float partialTick, @Nullable Object... additionalData)
	{
		synchronize(animatable, partialTick);
		this.palm = null;
		poseStack.pushPose();
		poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
		super.trueSubmit(poseStack, animatable, renderType, bufferSource, packedLight, packedOverlay, partialTick, additionalData);
		poseStack.popPose();
		if (animatable.currentGestureAge() < 0)
			return;
		for (CastVisual cast : CASTS)
		{
			long age = animatable.gestureAge(cast.gesture);
			if (age < 0)
				continue;
			renderCast(poseStack, animatable, bufferSource, partialTick, age, cast);
			break;
		}
	}

	private void renderCast(PoseStack poseStack, Seer animatable, MultiBufferSource bufferSource, float partialTick,
							long age, CastVisual cast)
	{
		int release = cast.ability.get().getCastTimeTicks();
		if (age >= release + 5)
			return;

		AstralGeometry fx = new AstralGeometry(bufferSource, new Matrix4f(poseStack.last().pose()).rotateY((float)Math.PI));
		float progress = (age + partialTick) / release;
		double power = Math.clamp(Math.min((age + partialTick) / 6, (release + 5 - age - partialTick) / 5), 0, 1);
		fx.sigil(new Vec3(0, 0.035d, 0), 0.72d + power * 0.3d, progress * 0.95d, power, cast.accent);
		for (int i = 0; i < 12; i++)
		{
			double phase = (progress + i / 12.0d) % 1;
			double angle = i * 2.4d + progress * 1.7d;
			Vec3 point = AstralGeometry.orbit(angle, 0.98d - 0.5d * phase).add(0, phase * 1.8d, 0);
			int tint = AstralGeometry.fade(i % 2 == 0 ? cast.accent : 0xFFFFBC3F, power * (1 - phase));
			fx.streak(point.add(0, -0.16d, 0), point, 0, 0.012d, 0, tint);
			fx.spark(point, 0.1d, tint);
		}
		if (this.palm != null)
		{
			// Undo the camera pose and PulseLib's outer 180 degree Y rotation.
			Vector3f offset = new Matrix4f(poseStack.last().pose()).invert().mul(this.palm).transformPosition(PALM.toVector3f());
			Vec3 center = new Vec3(-offset.x, offset.y, -offset.z);
			AstralVisuals.palm(animatable, animatable.getPosition(partialTick).add(center));
			double radius = 0.12d + progress * 0.23d;
			fx.star(center, radius, 0xFFFFBD37);
			fx.corona(center, radius * 0.75d, radius * 0.3d, 0xB46FE5FF);
			for (int i = 0; i < 8; i++)
			{
				double angle = i * Math.PI / 4 + progress * Math.TAU;
				Vec3 mote = AstralGeometry.orbit(angle, 0.56d - progress * 0.36d).xRot(i % 2 == 0 ? 0.84f : -0.84f);
				fx.spark(center.add(mote), 0.105d, i % 2 == 0 ? 0xFFFFDC7A : 0xFFB375FF);
			}
		}
	}

	private static void synchronize(Seer seer, float partialTick)
	{
		long age = seer.currentGestureAge();
		if (age < 0)
			return;

		@Nullable PBakedModel model = MODEL_DATA.getModel();
		if (model == null)
			return;
		PAnimationController<Seer> controller = PLibHelper.getManager(seer).getControllers().get(Seer.CONTROLLER);
		if (seer.hasPendingGesture())
			controller.tick(seer, 0, model);
		if (controller.getCurrentStage() != null && controller.getCurrentStage().animationType() == PAnimationType.PLAY_ONCE &&
				Math.abs(controller.getInterpolatedTime(partialTick) - age - partialTick) > 1.25f)
			controller.seek(model, age + partialTick);
	}

	@Override
	protected void submitBone(Seer seer, PBakedBone bone, PoseStack stack, PModelData data,
							  Collection<PAnimationController<Seer>> controllers, PMeshRenderContext inherited, float partialTick)
	{
		super.submitBone(seer, bone, stack, data, controllers, inherited, partialTick);
		if (!bone.name().equals("hand_R"))
			return;

		long age = seer.gestureAge(Seer.Gesture.STAR_LANCE);
		if (age >= 0 && age < AbilityReg.STAR_LANCE.get().getCastTimeTicks())
			this.palm = new Matrix4f(stack.last().pose());
	}

	public static void registerTextures(final PModelRegistrar registrar)
	{
		registrar.model(MODEL_DATA).
				texture("0", TEXTURE);
	}
}
