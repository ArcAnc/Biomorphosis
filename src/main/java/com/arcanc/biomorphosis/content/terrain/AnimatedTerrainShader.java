/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.terrain;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

public final class AnimatedTerrainShader extends ShaderInstance
{
    private static final long SHADER_DAY_MILLIS = 1_200_000L;
    private static AnimatedTerrainShader shader;

    private AnimatedTerrainShader(ResourceProvider resources) throws IOException
    {
        super(resources, Database.rl("animated_terrain"), AnimatedTerrainRenderType.FORMAT);
    }

    public static void register(IEventBus bus)
    {
        bus.addListener(AnimatedTerrainShader::registerShader);
    }

    private static void registerShader(RegisterShadersEvent event)
    {
        try
        {
            event.registerShader(new AnimatedTerrainShader(event.getResourceProvider()),
                    loaded -> shader = (AnimatedTerrainShader)loaded);
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException("Failed to load animated terrain shader", exception);
        }
    }

    public static ShaderInstance get()
    {
        return Objects.requireNonNull(shader, "Animated terrain shader has not been loaded");
    }

    @Override
    public void setDefaultUniforms(VertexFormat.Mode mode, Matrix4f modelView, Matrix4f projection, Window window)
    {
        super.setDefaultUniforms(mode, modelView, projection, window);
        long renderTimeMillis = Util.getMillis();
        safeGetUniform("GameTime").set(Math.floorMod(renderTimeMillis, SHADER_DAY_MILLIS) / (float)SHADER_DAY_MILLIS);
        safeGetUniform("AnimationDay").set((int)Math.floorDiv(renderTimeMillis, SHADER_DAY_MILLIS));
    }
}
