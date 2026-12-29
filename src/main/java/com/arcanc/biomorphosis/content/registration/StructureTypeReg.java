/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.worldgen.spawner.SpawnerStructure;
import com.arcanc.biomorphosis.content.worldgen.srf.SRFHeadquarters;
import com.arcanc.biomorphosis.content.worldgen.swarm_village.SwarmVillageStructure;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class StructureTypeReg
{
	public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(BuiltInRegistries.STRUCTURE_TYPE, Database.MOD_ID);

	public static final DeferredHolder<StructureType<?>, StructureType<SwarmVillageStructure>> SWARM_VILLAGE_TYPE = STRUCTURE_TYPES.register("swarm_village",
			() -> () -> SwarmVillageStructure.CODEC);

	public static final DeferredHolder<StructureType<?>, StructureType<SpawnerStructure>> SPAWNER_STRUCTURE = STRUCTURE_TYPES.register("spawner",
			() -> () -> SpawnerStructure.CODEC);

	public static final DeferredHolder<StructureType<?>, StructureType<SRFHeadquarters>> SRF_HEADQUARTERS = STRUCTURE_TYPES.register("srf_headquarters",
			() -> () -> SRFHeadquarters.CODEC);

	static void init (final IEventBus bus)
	{
		STRUCTURE_TYPES.register(bus);
	}
}
