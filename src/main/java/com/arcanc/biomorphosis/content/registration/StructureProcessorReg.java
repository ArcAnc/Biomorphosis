/**
 * @author ArcAnc
 * Created at: 04.08.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.worldgen.srf.SRFChestLootProcessor;
import com.arcanc.biomorphosis.content.worldgen.swarm_village.SwarmChestLootProcessor;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class StructureProcessorReg
{
	public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(BuiltInRegistries.STRUCTURE_PROCESSOR, Database.MOD_ID);

	public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<SwarmChestLootProcessor>> SWARM_CHEST_LOOT = PROCESSORS.register(
			"swarm_chest_loot",
			() -> () -> SwarmChestLootProcessor.CODEC);

	public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<SRFChestLootProcessor>> SRF_CHEST_LOOT = PROCESSORS.register(
			"srf_chest_loot",
			() -> () -> SRFChestLootProcessor.CODEC);

	static void init(final IEventBus bus)
	{
		PROCESSORS.register(bus);
	}
}
