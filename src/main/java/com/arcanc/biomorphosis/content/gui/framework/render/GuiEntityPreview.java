/**
 * @author ArcAnc
 * Created at: 10.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.arcanc.biomorphosis.mixin.client.EntityRenderDispatcherAccessor;
import com.arcanc.biomorphosis.mixin.client.RenderSystemLightingAccessor;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector2d;
import org.joml.Vector3f;

public final class GuiEntityPreview
{
	private GuiEntityPreview()
	{
	}

	public static void draw(GuiGraphics graphics, Rect2i bounds, int scale, float offset, int mouseX, int mouseY, LivingEntity entity)
	{
		draw(graphics, bounds, scale, offset, mouseX, mouseY, entity, 0);
	}

	public static void draw(GuiGraphics graphics, Rect2i bounds, int scale, float offset, int mouseX, int mouseY, LivingEntity entity, float angle)
	{
		GuiRenderContext context = GuiRenderContext.active(graphics);
		if (context == null)
		{
			InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, bounds.getX(), bounds.getY(), bounds.getX() + bounds.getWidth(),
					bounds.getY() + bounds.getHeight(), scale, offset, mouseX, mouseY, entity);
			return;
		}

		float centerX = bounds.getWidth() / 2.0f, centerY = bounds.getHeight() / 2.0f;
		Vector2d pointer = context.pointerInCurrentPose(graphics);
		float yaw = pointer == null ? 0 : (float) Math.atan((bounds.getX() + centerX - pointer.x) / 40);
		float pitch = pointer == null ? 0 : (float) Math.atan((bounds.getY() + centerY - pointer.y) / 40);
		Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(pitch * 20));
		Quaternionf orientation = new Quaternionf().rotateZ((float) Math.PI).mul(camera).rotateY(angle);
		EntityRenderDispatcher dispatcher = RenderHelper.mc().getEntityRenderDispatcher();
		Quaternionf previousCamera = new Quaternionf(dispatcher.cameraOrientation());
		boolean previousShadow = ((EntityRenderDispatcherAccessor) dispatcher).biomorphosis$shouldRenderShadow();
		Vector3f[] lights = RenderSystemLightingAccessor.biomorphosis$getShaderLightDirections();
		Vector3f light0 = lights[0], light1 = lights[1];
		float body = entity.yBodyRot, head = entity.yHeadRot, previousHead = entity.yHeadRotO;
		float entityYaw = entity.getYRot(), entityPitch = entity.getXRot();

		graphics.pose().pushPose();
		graphics.pose().translate(bounds.getX(), bounds.getY(), 0);
		context.pushClip(graphics, bounds.getWidth(), bounds.getHeight());
		try
		{
			entity.yBodyRot = 180 + yaw * 20;
			entity.setYRot(180 + yaw * 40);
			entity.setXRot(-pitch * 20);
			entity.yHeadRot = entity.getYRot();
			entity.yHeadRotO = entity.yHeadRot;
			float size = entity.getScale();
			Vector3f center = new Vector3f(0, entity.getBbHeight() / 2 + offset * size, 0);
			InventoryScreen.renderEntityInInventory(graphics, centerX, centerY, scale / size, center, orientation, camera, entity);
		}
		finally
		{
			entity.yBodyRot = body;
			entity.setYRot(entityYaw);
			entity.setXRot(entityPitch);
			entity.yHeadRot = head;
			entity.yHeadRotO = previousHead;
			dispatcher.overrideCameraOrientation(previousCamera);
			dispatcher.setRenderShadow(previousShadow);
			RenderSystem.setShaderLights(light0, light1);
			context.popClip(graphics);
			graphics.pose().popPose();
		}
	}
}
