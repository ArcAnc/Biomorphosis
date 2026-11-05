/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.model;

import com.arcanc.biomorphosis.util.Database;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.ElementsModel;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

import java.util.function.Function;

public final class AnimatedTerrainModelLoader implements IGeometryLoader<AnimatedTerrainModelLoader.Geometry>
{
    public static void register(ModelEvent.RegisterGeometryLoaders event)
    {
        event.register(Database.rl("animated_terrain"), new AnimatedTerrainModelLoader());
    }

    @Override
    public Geometry read(JsonObject json, JsonDeserializationContext context)
    {
        return new Geometry(ElementsModel.Loader.INSTANCE.read(json, context));
    }

    public record Geometry(ElementsModel elements) implements IUnbakedGeometry<Geometry>
    {
        @Override
        public BakedModel bake(IGeometryBakingContext context,
                               ModelBaker baker,
                               Function<Material, TextureAtlasSprite> sprites,
                               ModelState state,
                               ItemOverrides overrides)
        {
            Function<Material, TextureAtlasSprite> sheets = material ->
            {
                TextureAtlasSprite sprite = sprites.apply(material);
                SpriteContents contents = sprite.contents();
                if (contents.metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent())
                    throw new IllegalArgumentException("Animated terrain requires a static sheet without animation mcmeta: " + material.texture());
                if (contents.width() % 4 != 0 || contents.height() % 4 != 0)
                    throw new IllegalArgumentException("Animated terrain requires a 4 by 4 sheet grid: " + material.texture());
                return sprite;
            };
            return new AnimatedTerrainBakedModel(elements.bake(context, baker, sheets, state, overrides));
        }
    }
}
