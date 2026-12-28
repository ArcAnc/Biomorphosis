/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.render;

import com.arcanc.biomorphosis.content.event.CustomEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2ic;

import java.util.List;
import java.util.Optional;

public final class GuiTooltips
{
	private static @Nullable Scope active;

	private GuiTooltips()
	{
	}

	public static void withDocument(GuiRenderContext context, GuiGraphics graphics, int pointerX, int pointerY, int localX, int localY, Runnable draw)
	{
		Scope previous = active;
		active = new Scope(context, graphics, pointerX, pointerY, localX, localY);
		try
		{
			draw.run();
		}
		finally
		{
			active = previous;
		}
	}

	public static boolean isEmbeddedPointer(GuiGraphics graphics, int localX, int localY)
	{
		Scope scope = active;
		return scope != null && scope.graphics == graphics && scope.localX == localX && scope.localY == localY;
	}

	public static void show(GuiGraphics graphics, Font font, Component text, int x, int y)
	{
		show(graphics, font, List.of(text), Optional.empty(), x, y);
	}

	public static void show(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image, int x, int y)
	{
		if (!queue(graphics, font, lines, image, ItemStack.EMPTY))
			graphics.renderTooltip(font, lines, image, x, y);
	}

	public static void show(GuiGraphics graphics, Font font, ItemStack item, int x, int y)
	{
		if (active == null || active.graphics != graphics)
			graphics.renderTooltip(font, item, x, y);
		else
			queue(graphics, font, Screen.getTooltipFromItem(Minecraft.getInstance(), item), item.getTooltipImage(), item);
	}

	private static boolean queue(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image, ItemStack item)
	{
		Scope scope = active;
		if (scope == null || scope.graphics != graphics)
			return false;
		scope.context.tooltip(font, lines, image, item, scope.x, scope.y);
		return true;
	}

	static void draw(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image,
					 ItemStack item, int width, int height, int pointerX, int pointerY)
	{
		List<ClientTooltipComponent> tooltip = ClientHooks.gatherTooltipComponents(item, lines, image, pointerX, width, height, font);
		if (tooltip.isEmpty())
			return;
		RenderTooltipEvent.Pre pre = ClientHooks.onRenderTooltipPre(item, graphics, pointerX, pointerY, width, height, tooltip, font, DefaultTooltipPositioner.INSTANCE);
		if (pre.isCanceled())
			return;
		Font tooltipFont = pre.getFont();
		int tooltipWidth = tooltip.stream().mapToInt(line -> line.getWidth(tooltipFont)).max().orElse(0);
		int tooltipHeight = tooltip.stream().mapToInt(ClientTooltipComponent :: getHeight).sum() - (tooltip.size() == 1 ? 2 : 0);
		Vector2ic position = pre.getTooltipPositioner().positionTooltip(width, height, pre.getX(), pre.getY(), tooltipWidth, tooltipHeight);
		int x = Math.clamp(position.x(), 4, Math.max(4, width - tooltipWidth - 4));
		int y = Math.clamp(position.y(), 4, Math.max(4, height - tooltipHeight - 4));
		graphics.pose().pushPose();
		try
		{
			RenderTooltipEvent.Color colors = ClientHooks.onRenderTooltipColor(item, graphics, x, y, tooltipFont, tooltip);
			TooltipRenderUtil.renderTooltipBackground(graphics, x, y, tooltipWidth, tooltipHeight, 400,
					colors.getBackgroundStart(), colors.getBackgroundEnd(), colors.getBorderStart(), colors.getBorderEnd());
			graphics.pose().translate(0, 0, 400);
			int rowY = y;
			for (int row = 0; row < tooltip.size(); row++)
			{
				ClientTooltipComponent line = tooltip.get(row);
				line.renderText(tooltipFont, x, rowY, graphics.pose().last().pose(), graphics.bufferSource());
				line.renderImage(tooltipFont, x, rowY, graphics);
				rowY += line.getHeight() + (row == 0 ? 2 : 0);
			}
			graphics.flush();
		}
		finally
		{
			graphics.pose().popPose();
		}
		NeoForge.EVENT_BUS.post(new CustomEvents.TooltipDisplayEvent(x, y, tooltipWidth, tooltipHeight, graphics, item));
	}

	private record Scope(GuiRenderContext context, GuiGraphics graphics, int x, int y, int localX, int localY)
	{
	}
}
