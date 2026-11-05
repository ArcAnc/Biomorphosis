/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin.client;

import com.arcanc.biomorphosis.content.terrain.AnimatedTerrainRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class AnimatedTerrainLevelRendererMixin
{
    @Shadow
    private void renderSectionLayer(RenderType type, double x, double y, double z, Matrix4f modelView, Matrix4f projection)
    {
        throw new AssertionError("Mixin shadow");
    }

    @Inject(method = "renderSectionLayer", at = @At("RETURN"), require = 1)
    private void biomorphosis$drawAnimatedTerrain(RenderType type,
                                                  double x,
                                                  double y,
                                                  double z,
                                                  Matrix4f modelView,
                                                  Matrix4f projection,
                                                  CallbackInfo ci)
    {
        if (type == RenderType.cutout())
            renderSectionLayer(AnimatedTerrainRenderType.animatedTerrain(), x, y, z, modelView, projection);
    }
}
