/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.terrain;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.lwjgl.system.MemoryUtil;

public final class AnimatedTerrainBufferBuilder extends BufferBuilder implements AnimatedBlockVertexConsumer
{
    private int blockSeed;
    private float u0, v0, u1, v1;
    private boolean hasSeed, hasSprite;

    public AnimatedTerrainBufferBuilder(ByteBufferBuilder buffer)
    {
        super(buffer, VertexFormat.Mode.QUADS, AnimatedTerrainRenderType.FORMAT);
    }

    @Override
    public void biomorphosis$setBlockSeed(int seed)
    {
        this.blockSeed = seed;
        this.hasSeed = true;
        this.hasSprite = false;
    }

    @Override
    public void biomorphosis$setSprite(TextureAtlasSprite sprite)
    {
        this.u0 = sprite.getU0();
        this.v0 = sprite.getV0();
        this.u1 = sprite.getU1();
        this.v1 = sprite.getV1();
        this.hasSprite = true;
    }

    @Override
    public void putBulkData(PoseStack.Pose pose,
                            BakedQuad quad,
                            float[] brightness,
                            float red,
                            float green,
                            float blue,
                            float alpha,
                            int[] light,
                            int overlay,
                            boolean readExistingColor)
    {
        biomorphosis$setSprite(quad.getSprite());
        super.putBulkData(pose, quad, brightness, red, green, blue, alpha, light, overlay, readExistingColor);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z)
    {
        if (!this.hasSeed || !this.hasSprite)
            throw new IllegalStateException("Animated terrain vertices require a block seed and sprite bounds");

        super.addVertex(x, y, z);
        long seedPointer = beginElement(AnimatedTerrainRenderType.BLOCK_SEED);
        MemoryUtil.memPutInt(seedPointer, blockSeed);
        long spritePointer = beginElement(AnimatedTerrainRenderType.SPRITE_BOUNDS);
        MemoryUtil.memPutFloat(spritePointer, u0);
        MemoryUtil.memPutFloat(spritePointer + 4, v0);
        MemoryUtil.memPutFloat(spritePointer + 8, u1);
        MemoryUtil.memPutFloat(spritePointer + 12, v1);
        return this;
    }
	
    @Override
    public VertexConsumer misc(VertexFormatElement element, int... rawData)
    {
        if (rawData.length * Integer.BYTES != element.byteSize())
            throw new IllegalArgumentException("Incorrect raw data size for " + element);
        long pointer = beginElement(element);
        if (pointer != -1L)
            for (int i = 0; i < rawData.length; i++)
                MemoryUtil.memPutInt(pointer + (long)i * Integer.BYTES, rawData[i]);
        return this;
    }
}
