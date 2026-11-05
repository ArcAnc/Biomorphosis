/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.terrain;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

public interface AnimatedBlockVertexConsumer
{
    void biomorphosis$setBlockSeed(int seed);

    void biomorphosis$setSprite(TextureAtlasSprite sprite);
}
