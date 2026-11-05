/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.model;

import com.arcanc.biomorphosis.content.terrain.AnimatedTerrainRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class AnimatedTerrainBakedModel extends BakedModelWrapper<BakedModel>
{
    private static final ChunkRenderTypeSet LAYERS = ChunkRenderTypeSet.of(AnimatedTerrainRenderType.animatedTerrain());

    public AnimatedTerrainBakedModel(BakedModel parent)
    {
        super(parent);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data)
    {
        return LAYERS;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state,
                                    @Nullable Direction side,
                                    RandomSource random,
                                    ModelData data,
                                    @Nullable RenderType renderType)
    {
        if (renderType != null && renderType != AnimatedTerrainRenderType.animatedTerrain())
            return List.of();
        return this.originalModel.getQuads(state, side, random, data, null);
    }
}
