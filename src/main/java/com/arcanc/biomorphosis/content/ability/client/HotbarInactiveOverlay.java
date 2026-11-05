/**
 * @author ArcAnc
 * Created at: 19.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class HotbarInactiveOverlay
{
    private static RenderTarget target;
    private static boolean capturing;
    private static float activity;

    private HotbarInactiveOverlay() {}

    public static void registerGuiLayers(RegisterGuiLayersEvent event)
    {
        event.registerBelow(VanillaGuiLayers.HOTBAR, Database.rl("hotbar_capture"), HotbarInactiveOverlay::begin);
        event.registerAbove(VanillaGuiLayers.HOTBAR, Database.rl("hotbar_inactive"), HotbarInactiveOverlay::end);
    }

    private static void begin(GuiGraphics graphics, DeltaTracker delta)
    {
        Minecraft minecraft = RenderHelper.mc();
        activity = AbilityHudOverlay.activity();
        if (minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator() ||
                activity <= 0 || !AbilityHudShader.isReady())
            return;

        graphics.flush();
        RenderTarget main = minecraft.getMainRenderTarget();
        if (target == null)
        {
            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            target.setClearColor(0, 0, 0, 0);
        }
        else if (target.width != main.width || target.height != main.height)
            target.resize(main.width, main.height, Minecraft.ON_OSX);

        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        capturing = true;
    }

    private static void end(GuiGraphics graphics, DeltaTracker delta)
    {
        if (!capturing)
            return;
        try
        {
            graphics.flush();
        }
        finally
        {
            RenderHelper.mc().getMainRenderTarget().bindWrite(true);
            capturing = false;
        }
        AbilityHudShader.hotbar(graphics, target.getColorTextureId(), activity);
    }

    public static void release()
    {
        if (target != null)
        {
            if (capturing)
                RenderHelper.mc().getMainRenderTarget().bindWrite(true);
            capturing = false;
            target.destroyBuffers();
            target = null;
        }
    }
}
