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
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderType.class)
public abstract class AnimatedTerrainRenderTypeMixin
{
    @Shadow @Final @Mutable
    public static ImmutableList<RenderType> CHUNK_BUFFER_LAYERS;

    @Inject(method = "<clinit>", at = @At("RETURN"), require = 1)
    private static void biomorphosis$appendTerrainLayer(CallbackInfo ci)
    {
        RenderType layer = AnimatedTerrainRenderType.install(CHUNK_BUFFER_LAYERS.size());
        CHUNK_BUFFER_LAYERS = ImmutableList.<RenderType>builder().addAll(CHUNK_BUFFER_LAYERS).add(layer).build();
    }
}
