/**
 * @author ArcAnc
 * Created at: 11.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.mixin.client.RenderSystemLightingAccessor;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Fits an item model to the preview area and turns it under a fixed viewing angle. */
public final class GuiItemPreview extends GuiElement
{
	private static final float CAMERA_TILT = (float) Math.toRadians(25);
	private static final float INITIAL_YAW = (float) Math.toRadians(45);

	private final ItemStack stack;
	private final float radiansPerSecond;
	private final Quaternionf orientation = new Quaternionf();
	private float yaw;

	public GuiItemPreview(ItemStack stack, float radiansPerSecond)
	{
		super(0, 0);
		this.stack = stack.copy();
		this.radiansPerSecond = radiansPerSecond;
	}

	@Override
	public void update(double delta)
	{
		super.update(delta);
		this.yaw = (float) ((this.yaw + delta * this.radiansPerSecond) % Math.TAU);
		invalidate();
	}

	@Override
	protected void draw(GuiGraphics graphics, float opacity)
	{
		Minecraft client = RenderHelper.mc();
		ItemRenderer renderer = client.getItemRenderer();
		BakedModel model = renderer.getModel(this.stack, client.level, client.player, 0);
		boolean custom = model.isCustomRenderer();
		ItemTransform transform = model.getTransforms().getTransform(ItemDisplayContext.GUI);
		float size = (float) Math.min(this.width.get(), this.height.get()) * 0.62f;
		float scale = custom || !model.isGui3d() ? size : size * (11f / 16f);
		Vector3f[] lights = RenderSystemLightingAccessor.biomorphosis$getShaderLightDirections();
		Vector3f light0 = lights[0];
		Vector3f light1 = lights[1];
		graphics.flush();
		float[] color = RenderSystem.getShaderColor();
		float red = color[0], green = color[1], blue = color[2], alpha = color[3];
		PoseStack pose = graphics.pose();
		pose.pushPose();
		try
		{
			RenderSystem.setShaderColor(red, green, blue, alpha * opacity);
			pose.translate(this.width.get() / 2, this.height.get() / 2, 0);
			if (model.usesBlockLight())
				Lighting.setupFor3DItems();
			else
				Lighting.setupForFlatItems();
			pose.translate(0, 0, 150);
			pose.scale(scale, -scale, scale);
			if (custom)
				pose.translate(transform.translation.x, transform.translation.y, transform.translation.z);
			pose.mulPose(this.orientation.rotationX(CAMERA_TILT).rotateY(INITIAL_YAW + this.yaw));
			if (custom)
			{
				// Preserve the GUI size and use the GUI render path for immediate drawing.
				pose.scale(transform.scale.x, transform.scale.y, transform.scale.z);
				pose.translate(-0.5, -0.5, -0.5);
				IClientItemExtensions.of(this.stack).getCustomRenderer().renderByItem(this.stack, ItemDisplayContext.GUI,
						pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			}
			else
				renderer.render(this.stack, ItemDisplayContext.NONE, false, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT,
						OverlayTexture.NO_OVERLAY, model);
			graphics.flush();
		}
		finally
		{
			pose.popPose();
			RenderSystem.setShaderLights(light0, light1);
			RenderSystem.setShaderColor(red, green, blue, alpha);
		}
	}
}
