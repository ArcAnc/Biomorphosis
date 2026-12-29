/**
 * @author ArcAnc
 * Created at: 02.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.worldgen.spawner.SpawnerStructure;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class StructurePieceTypeReg
{
	public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES = DeferredRegister.create(BuiltInRegistries.STRUCTURE_PIECE, Database.MOD_ID);

	public static final DeferredHolder<StructurePieceType, StructurePieceType> SPAWNER_STRUCTURE = STRUCTURE_PIECE_TYPES.register("spawner",
			() -> (context, tag) -> new SpawnerStructure.Piece(context.structureTemplateManager(), tag));

	static void init(final IEventBus bus)
	{
		STRUCTURE_PIECE_TYPES.register(bus);
	}
}
