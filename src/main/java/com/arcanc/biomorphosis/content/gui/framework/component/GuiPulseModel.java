/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.mixin.client.RenderSystemLightingAccessor;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.content.model.baked.PBakedModel;
import com.arcanc.pulselib.content.renderer.PRenderContexts;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.function.Function;

public final class GuiPulseModel extends GuiElement
{
	private final PModelData modelData;
	private final Function<ResourceLocation, RenderType> renderType;
	private final Quaternionf orientation;
	private final float centerX, centerY, scale;
	private @Nullable AnimationOwner animation;
	private @Nullable PBakedModel boundModel;
	private double fractionalTick;
	private float turnSpeed, angle;

	public GuiPulseModel(PModelData modelData, Function<ResourceLocation, RenderType> renderType, PRawAnimation animation,
						 Quaternionfc orientation, float centerX, float centerY, float scale)
	{
		super(0, 0);
		this.modelData = modelData;
		this.renderType = renderType;
		this.animation = new AnimationOwner(animation);
		this.orientation = new Quaternionf(orientation);
		this.centerX = centerX;
		this.centerY = centerY;
		this.scale = scale;
	}

	public void turntable(float radiansPerSecond)
	{
		this.turnSpeed = radiansPerSecond;
	}

	@Override
	public void update(double delta)
	{
		super.update(delta);
		this.angle = (float) ((this.angle + delta * this.turnSpeed) % Math.TAU);
		AnimationOwner animation = this.animation;
		PBakedModel model = this.modelData.getModel();
		if (animation == null || model == null)
			return;
		if (this.boundModel != model)
		{
			this.boundModel = model;
			animation.manager.bindModel(model);
			animation.manager.tick();
		}
		this.fractionalTick += delta * 20;
		while (this.fractionalTick >= 1)
		{
			animation.manager.tick();
			this.fractionalTick -= 1;
		}
		invalidate();
	}

	@Override
	protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		AnimationOwner animation = this.animation;
		PBakedModel model = this.boundModel;
		if (animation == null || model == null)
			return;
		graphics.flush();
		Vector3f[] light = RenderSystemLightingAccessor.biomorphosis$getShaderLightDirections();
		Vector3f previous0 = light[0], previous1 = light[1];
		graphics.pose().pushPose();
		try (PRenderContexts.Scope scope = PRenderContexts.enter(context.offscreen() ? PRenderContexts.Context.OFFSCREEN : PRenderContexts.Context.GUI))
		{
			Lighting.setupForEntityInInventory();
			float size = (float) Math.min(this.width.get(), this.height.get()) * this.scale;
			graphics.pose().translate(this.width.get() * this.centerX, this.height.get() * this.centerY, 120);
			graphics.pose().scale(size, -size, -size);
			graphics.pose().mulPose(this.orientation);
			graphics.pose().mulPose(Axis.YP.rotation(this.angle));
			model.instantDraw(graphics.pose(), this.modelData, animation.manager.getControllers().values(), this.renderType,
					0x00ffffff | Math.round(opacity * 255) << 24, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (float) this.fractionalTick);
		}
		finally
		{
			graphics.pose().popPose();
			RenderSystem.setShaderLights(previous0, previous1);
		}
	}

	@Override
	protected void onClose()
	{
		this.boundModel = null;
		this.animation = null;
	}

	private static final class AnimationOwner implements PAnimatable<AnimationOwner>
	{
		private final PRawAnimation animation;
		private final PAnimationManager<AnimationOwner> manager;

		private AnimationOwner(PRawAnimation animation)
		{
			this.animation = animation;
			this.manager = PLibHelper.createInstanceManager(this);
		}

		@Override
		public PAnimationManager<AnimationOwner> getAnimationManager(AnimManagerKey key)
		{
			return this.manager;
		}

		@Override
		public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<AnimationOwner> registrar)
		{
			registrar.add("preview", () -> state ->
			{
				state.controller().play(this.animation);
				return state.controller().getState();
			});
		}
	}
}
