/**
 * @author ArcAnc
 * Created at: 14.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.model;

import com.arcanc.biomorphosis.util.Database;
import net.neoforged.neoforge.client.model.generators.CustomLoaderBuilder;
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class AnimatedTerrainModelBuilder<T extends ModelBuilder<T>> extends CustomLoaderBuilder<T>
{
    private AnimatedTerrainModelBuilder(T parent, ExistingFileHelper files)
    {
        super(Database.rl("animated_terrain"), parent, files, true);
    }

    public static <T extends ModelBuilder<T>> AnimatedTerrainModelBuilder<T> begin(T parent, ExistingFileHelper files)
    {
        return new AnimatedTerrainModelBuilder<>(parent, files);
    }
}
