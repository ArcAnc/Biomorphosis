/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.entity.ai.brain.sensor.SwarmHurtBySensor;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class AIReg
{
	public static final DeferredRegister<MemoryModuleType<?>> MEMORY_MODULES = DeferredRegister.create(BuiltInRegistries.MEMORY_MODULE_TYPE, Database.MOD_ID);
	public static final DeferredRegister<SensorType<?>> SENSOR_TYPES = DeferredRegister.create(BuiltInRegistries.SENSOR_TYPE, Database.MOD_ID);

	public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<UUID>> QUEEN_GUARD_QUEEN_UUID = register("queen_uuid", UUIDUtil.CODEC);
	public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> QUEEN_GUARD_PATROL_POS = register("patrol_pos", BlockPos.CODEC);
	public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> INFESTOR_HOME_POS = register("infestor_home_pos", BlockPos.CODEC);
	public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> INFESTOR_RETURN_POS = register("infestor_return_pos", BlockPos.CODEC);
	public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<LivingEntity>> INFESTOR_ALERT_TARGET = register("infestor_alert_target");

	public static final DeferredHolder<SensorType<?>, SensorType<SwarmHurtBySensor>> INFESTOR_SWARM_HURT_BY = SENSOR_TYPES.register(
			"infestor_swarm_hurt_by",
			() -> new SensorType<>(SwarmHurtBySensor :: new));

	private static <T> DeferredHolder<MemoryModuleType<?>, MemoryModuleType<T>> register(String name, Codec<T> codec)
	{
		return MEMORY_MODULES.register(name, () -> new MemoryModuleType<>(Optional.ofNullable(codec)));
	}

	private static <T> DeferredHolder<MemoryModuleType<?>, MemoryModuleType<T>> register(String name)
	{
		return MEMORY_MODULES.register(name, () -> new MemoryModuleType<>(Optional.empty()));
	}

	static void init (final IEventBus bus)
	{
		MEMORY_MODULES.register(bus);
		SENSOR_TYPES.register(bus);
	}
}
