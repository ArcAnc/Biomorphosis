/**
 * @author ArcAnc
 * Created at: 31.05.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.worldgen.biome.wastes.WastesSpireFeature;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class FeatureReg
{
	public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(BuiltInRegistries.FEATURE, Database.MOD_ID);

	public static final DeferredHolder<Feature<?>, WastesSpireFeature> SPIRE = FEATURES.register("spire",
			() -> new WastesSpireFeature(NoneFeatureConfiguration.CODEC));

	static void init (final IEventBus bus)
	{
		FEATURES.register(bus);
	}
}
