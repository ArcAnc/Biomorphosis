/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.terrain;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.Objects;

public final class AnimatedTerrainRenderType
{
	public static final VertexFormatElement BLOCK_SEED = VertexFormatElement.register(
			VertexFormatElement.findNextId(), 3, VertexFormatElement.Type.UINT, VertexFormatElement.Usage.UV, 1);
	public static final VertexFormatElement SPRITE_BOUNDS = VertexFormatElement.register(
			VertexFormatElement.findNextId(), 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4);
	
	public static final VertexFormat FORMAT = VertexFormat.builder().
			add("Position", VertexFormatElement.POSITION).
			add("Color", VertexFormatElement.COLOR).
			add("UV0", VertexFormatElement.UV0).
			add("UV2", VertexFormatElement.UV2).
			add("Normal", VertexFormatElement.NORMAL).
			padding(1).
			add("BlockSeed", BLOCK_SEED).
			add("SpriteBounds", SPRITE_BOUNDS).
			build();
	
    private static RenderType layer;

    private AnimatedTerrainRenderType() {}

    public static RenderType animatedTerrain()
    {
        RenderType.chunkBufferLayers();
        return Objects.requireNonNull(layer, "Animated terrain chunk layer was not installed");
    }
	
    public static RenderType install(int chunkLayerId)
    {
        if (layer != null)
            throw new IllegalStateException("Animated terrain chunk layer installed twice");
        layer = RenderType.create("biomorphosis_terrain_animated",
                FORMAT, VertexFormat.Mode.QUADS,
                RenderType.SMALL_BUFFER_SIZE, true, false,
                RenderType.CompositeState.builder().
				                setShaderState(new RenderStateShard.ShaderStateShard(AnimatedTerrainShader::get)).
				                setTextureState(RenderType.BLOCK_SHEET).
				                setLightmapState(RenderType.LIGHTMAP).
				                setCullState(RenderType.CULL).
		                        createCompositeState(true));
        layer.chunkLayerId = chunkLayerId;
        return layer;
    }
}
