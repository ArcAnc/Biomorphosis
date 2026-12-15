/**
 * @author ArcAnc
 * Created at: 23.01.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin.client;

import com.arcanc.biomorphosis.content.event.CustomEvents;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiTooltips;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.List;

@Mixin(GuiGraphics.class)
public class GuiGraphicsMixin
{
	@Inject(method = "containsPointInScissor", at = @At("HEAD"), cancellable = true)
	private void acceptEmbeddedPointer(int x, int y, CallbackInfoReturnable<Boolean> result)
	{
		if (GuiTooltips.isEmbeddedPointer((GuiGraphics) (Object) this, x, y))
			result.setReturnValue(true);
	}

    @Inject(method = "renderTooltipInternal", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", shift = At.Shift.AFTER), locals = LocalCapture.CAPTURE_FAILSOFT)
    public void onTooltipRender(Font font, List<ClientTooltipComponent> tooltip, int mouseX, int mouseY, ClientTooltipPositioner tooltipPositioner, CallbackInfo ci, RenderTooltipEvent.Pre preEvent, int width, int height, int postWidth, int postHeight, Vector2ic postPos)
    {
        if (!tooltip.isEmpty())
            NeoForge.EVENT_BUS.post(new CustomEvents.TooltipDisplayEvent(postPos.x(), postPos.y(), postWidth, postHeight, (GuiGraphics) (Object) this, preEvent.getItemStack()));
    }
}
