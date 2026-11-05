/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin.client;

import com.arcanc.biomorphosis.content.terrain.AnimatedTerrainBufferBuilder;
import com.arcanc.biomorphosis.content.terrain.AnimatedTerrainRenderType;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Map;

@Mixin(SectionCompiler.class)
public abstract class AnimatedTerrainSectionCompilerMixin
{
    @Redirect(method = "getOrBeginLayer", at = @At(value = "NEW", target = "com/mojang/blaze3d/vertex/BufferBuilder"), require = 1)
    private BufferBuilder biomorphosis$createLayerBuffer(ByteBufferBuilder buffer,
                                                         VertexFormat.Mode mode,
                                                         VertexFormat format,
                                                         Map<RenderType, BufferBuilder> layers,
                                                         SectionBufferBuilderPack pack,
                                                         RenderType layer)
    {
        return layer == AnimatedTerrainRenderType.animatedTerrain() ?
		        new AnimatedTerrainBufferBuilder(buffer) :
		        new BufferBuilder(buffer, mode, format);
    }
}
