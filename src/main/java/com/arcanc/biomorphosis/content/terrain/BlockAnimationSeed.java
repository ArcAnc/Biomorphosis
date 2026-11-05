/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.terrain;

import net.minecraft.core.BlockPos;

public final class BlockAnimationSeed
{
    private BlockAnimationSeed() {}

    public static int from(BlockPos pos)
    {
        return from(pos.getX(), pos.getY(), pos.getZ());
    }

    public static int from(int x, int y, int z)
    {
        int hash = mix(x ^ 0x9e3779b9);
        hash = mix(hash ^ Integer.rotateLeft(mix(y ^ 0x85ebca6b), 11));
        return mix(hash ^ Integer.rotateLeft(mix(z ^ 0xc2b2ae35), 22));
    }

    private static int mix(int value)
    {
        value = (value ^ (value >>> 16)) * 0x7feb352d;
        value = (value ^ (value >>> 15)) * 0x846ca68b;
        return value ^ (value >>> 16);
    }
}
