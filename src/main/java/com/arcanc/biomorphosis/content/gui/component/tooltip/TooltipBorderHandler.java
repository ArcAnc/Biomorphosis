/**
 * @author ArcAnc
 * Created at: 26.01.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.component.tooltip;

import com.arcanc.biomorphosis.content.event.CustomEvents;
import com.arcanc.biomorphosis.content.gui.component.animation.AnimationData;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.opengl.GL11;

public class TooltipBorderHandler
{
	private static final int CORNER_SIZE = 32;
	private static final int CORNER_OUTSET = CORNER_SIZE / 2 + 3;
	private static final int CORNER_INSET = CORNER_SIZE - CORNER_OUTSET;
	private static final int CENTER_WIDTH = 96;
	private static final int FRAME_WIDTH = CORNER_SIZE * 2 + CENTER_WIDTH;
	private static final int FRAME_HEIGHT = CORNER_SIZE * 2;
	private static final int FRAME_TICKS = 2;
	private static final int MIN_UNSCALED_HEIGHT = 18;
	private static final int COMPACT_PADDING = 4;
	private static final int COMPACT_CORNER_SIZE = 12;
	private static final int COMPACT_CORNER_OUTSET = 7;
	private static final int EDGE_THICKNESS = 6;
	private static final int EDGE_SOURCE_HEIGHT = CORNER_SIZE / 2;
	private static final int EDGE_JOIN = 3;

    private static TooltipData overrideTooltipData;

    public static void registerHandler()
    {
        NeoForge.EVENT_BUS.addListener(TooltipBorderHandler :: tooltipDisplayEvent);
        NeoForge.EVENT_BUS.addListener(TooltipBorderHandler :: tooltipBackgroundEvent);
    }

    public static void pushTooltipStyle(TooltipData data)
    {
        overrideTooltipData = data;
    }

    public static void popTooltipStyle()
    {
        overrideTooltipData = null;
    }

    private static void tooltipDisplayEvent(final CustomEvents.TooltipDisplayEvent event)
    {
        LocalPlayer player = Minecraft.getInstance().player;

        if (player == null)
            return;

        TooltipData data = getTooltipData(player, event.getStack());
        if (data == null)
            return;
        if (!data.isTextured())
            return;

		ResourceLocation texture = data.decorations().withSuffix("_decorations.png").withPrefix("textures/gui/tooltip/");
		RenderHelper.mc().getTextureManager().getTexture(texture).bind();
		int textureWidth = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
		int textureHeight = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (textureWidth < FRAME_WIDTH || textureHeight < FRAME_HEIGHT || event.getWidth() <= 0 || event.getHeight() <= 0)
			return;

		GuiGraphics graphics = event.getGuiGraphics();
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(0, 0, 410);
			AnimationData animation = AnimationData.construct(textureHeight, FRAME_HEIGHT, FRAME_TICKS);
			int frame = animation.getFrameByTime(player.tickCount).getFirst();
			drawFrame(event, texture, textureWidth, textureHeight, frame, -1);
			if (data.isInterpolated())
			{
				int nextFrame = (frame + 1) % animation.frames().size();
				float progress = (player.tickCount % FRAME_TICKS) / (float) FRAME_TICKS;
				drawFrame(event, texture, textureWidth, textureHeight, nextFrame,
						MathHelper.ColorHelper.colorFromFloat(progress, 1, 1, 1));
			}
		}
		finally
		{
			RenderSystem.disableBlend();
			graphics.pose().popPose();
		}
	}

	private static void drawFrame(CustomEvents.TooltipDisplayEvent event, ResourceLocation texture, int textureWidth,
								  int textureHeight, int frame, int color)
	{
		GuiGraphics graphics = event.getGuiGraphics();
		int x = event.getX();
		int y = event.getY();
		int width = event.getWidth();
		int height = event.getHeight();
		int upper = frame * FRAME_HEIGHT;
		if (height < MIN_UNSCALED_HEIGHT)
		{
			drawCompactFrame(graphics, texture, textureWidth, textureHeight, x, y, width, height, upper, color);
			return;
		}

		float scaleX = Math.min(1, width / (4f * CORNER_INSET));
		float cornerWidth = CORNER_SIZE * scaleX;
		float left = x - CORNER_OUTSET * scaleX;
		float right = x + width - CORNER_INSET * scaleX;
		int top = y - CORNER_OUTSET;
		int bottom = y + height - CORNER_INSET;
		float centerWidth = Math.min(CENTER_WIDTH, right - (left + cornerWidth));
		float centerX = x + (width - centerWidth) / 2;
		int lower = upper + CORNER_SIZE;

		RenderHelper.blit(graphics, texture, left, top, 0, upper,
				cornerWidth, CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, right, top, FRAME_WIDTH - CORNER_SIZE, upper,
				cornerWidth, CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, left, bottom, 0, lower,
				cornerWidth, CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, right, bottom, FRAME_WIDTH - CORNER_SIZE, lower,
				cornerWidth, CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, centerX, y - CORNER_SIZE + 1, CORNER_SIZE, upper,
				centerWidth, CORNER_SIZE, 0, CENTER_WIDTH, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, centerX, y + height - 1, CORNER_SIZE, lower,
				centerWidth, CORNER_SIZE, 0, CENTER_WIDTH, CORNER_SIZE, textureWidth, textureHeight, color);
	}

	private static void drawCompactFrame(GuiGraphics graphics, ResourceLocation texture, int textureWidth, int textureHeight,
										   int x, int y, int width, int height, int upper, int color)
	{
		int inset = COMPACT_CORNER_SIZE - COMPACT_CORNER_OUTSET;
		int left = x - COMPACT_PADDING;
		int right = x + width + COMPACT_PADDING;
		int top = y - COMPACT_PADDING;
		int bottom = y + height + COMPACT_PADDING;
		int lower = upper + CORNER_SIZE;
		int edgeX = left + EDGE_JOIN;
		int edgeWidth = right - left - 2 * EDGE_JOIN;
		RenderHelper.blit(graphics, texture, edgeX, top - EDGE_THICKNESS + 2, CORNER_SIZE, upper + EDGE_SOURCE_HEIGHT,
				edgeWidth, EDGE_THICKNESS, 0, CENTER_WIDTH, EDGE_SOURCE_HEIGHT, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, edgeX, bottom - 2, CORNER_SIZE, lower,
				edgeWidth, EDGE_THICKNESS, 0, CENTER_WIDTH, EDGE_SOURCE_HEIGHT, textureWidth, textureHeight, color);

		int sideLength = bottom - top - 2 * EDGE_JOIN;
		drawCompactSide(graphics, texture, textureWidth, textureHeight, left + 2, top + EDGE_JOIN, 90, sideLength, lower, color);
		drawCompactSide(graphics, texture, textureWidth, textureHeight, right - 2, bottom - EDGE_JOIN, -90, sideLength, lower, color);

		RenderHelper.blit(graphics, texture, left - COMPACT_CORNER_OUTSET, top - COMPACT_CORNER_OUTSET, 0, upper,
				COMPACT_CORNER_SIZE, COMPACT_CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, right - inset, top - COMPACT_CORNER_OUTSET, FRAME_WIDTH - CORNER_SIZE, upper,
				COMPACT_CORNER_SIZE, COMPACT_CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, left - COMPACT_CORNER_OUTSET, bottom - inset, 0, lower,
				COMPACT_CORNER_SIZE, COMPACT_CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
		RenderHelper.blit(graphics, texture, right - inset, bottom - inset, FRAME_WIDTH - CORNER_SIZE, lower,
				COMPACT_CORNER_SIZE, COMPACT_CORNER_SIZE, 0, CORNER_SIZE, CORNER_SIZE, textureWidth, textureHeight, color);
	}

	private static void drawCompactSide(GuiGraphics graphics, ResourceLocation texture, int textureWidth, int textureHeight,
									   int x, int y, int rotation, int length, int frameOffset, int color)
	{
		graphics.pose().pushPose();
		try
		{
			graphics.pose().translate(x, y, 0);
			graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
			int sourceWidth = CORNER_SIZE;
			RenderHelper.blit(graphics, texture, 0, 0, (FRAME_WIDTH - sourceWidth) / 2, frameOffset,
					length, EDGE_THICKNESS, 0, sourceWidth, EDGE_SOURCE_HEIGHT, textureWidth, textureHeight, color);
		}
		finally
		{
			graphics.pose().popPose();
		}
	}

    private static void tooltipBackgroundEvent(final RenderTooltipEvent.Color event)
    {
        TooltipData data = getTooltipData(RenderHelper.clientPlayer(), event.getItemStack());
        if (data == null)
            return;
        
        event.setBackground(MathHelper.ColorHelper.color(240, 50, 29, 27));
        event.setBorderStart(MathHelper.ColorHelper.color(80, 255, 0, 5));
        event.setBorderEnd(MathHelper.ColorHelper.color(80, 127, 0, 2));
        //if (data.isTextured())
            //event.setTexture(data.background());
    }

    private static TooltipData getTooltipData(LocalPlayer player, ItemStack stack)
    {
        if (overrideTooltipData != null)
            return overrideTooltipData;
        if (!(stack.getItem() instanceof ICustomTooltip tooltip))
            return null;

        StyleData style = tooltip.getStyle();
        if (!style.isCustom())
            return null;
        return style.tooltip().apply(player, stack);
    }
}
