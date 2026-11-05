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
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.UncheckedIOException;

public final class AbilityHudShader
{
    private static ShaderInstance shader;

    private AbilityHudShader() {}

    public static void register(IEventBus bus)
    {
        bus.addListener(AbilityHudShader::registerShader);
    }

    private static void registerShader(RegisterShadersEvent event)
    {
        try
        {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Database.rl("ability_hud"),
                    DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> shader = loaded);
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException("Cannot load ability HUD shader", exception);
        }
    }

    public static boolean isReady()
    {
        return shader != null;
    }

    public static void icon(GuiGraphics graphics, ResourceLocation texture, int x, int y, int size, float activity)
    {
        texture(graphics, texture, x, y, size, size, activity, 0.68F + activity * 0.32F);
    }

    public static void texture(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height,
                               float saturation, float brightness)
    {
        textureRegion(graphics, texture, x, y, width, height, 0, 1, saturation, brightness);
    }

    public static void textureRegion(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height,
                                     float minV, float maxV, float saturation, float brightness)
    {
        graphics.flush();
        RenderSystem.setShaderTexture(0, texture);
        draw(graphics, x, y, width, height, minV, maxV, saturation, brightness, false);
    }

    public static void hotbar(GuiGraphics graphics, int texture, float activity)
    {
        graphics.flush();
        RenderSystem.setShaderTexture(0, texture);
        draw(graphics, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 1, 0,
                1 - activity, 1 - activity * 0.42F, true);
    }

    private static void draw(GuiGraphics graphics, int x, int y, int width, int height, float topV, float bottomV,
                             float saturation, float brightness, boolean hotbar)
    {
        if (shader == null)
            return;
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        shader.safeGetUniform("Saturation").set(saturation);
        shader.safeGetUniform("Brightness").set(brightness);
        shader.safeGetUniform("PreserveText").set(hotbar ? 1F : 0F);
        RenderSystem.enableBlend();
        if (hotbar)
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        else
            RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(pose, x, y, 0).setUv(0, topV).setColor(-1);
        buffer.addVertex(pose, x, y + height, 0).setUv(0, bottomV).setColor(-1);
        buffer.addVertex(pose, x + width, y + height, 0).setUv(1, bottomV).setColor(-1);
        buffer.addVertex(pose, x + width, y, 0).setUv(1, topV).setColor(-1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
