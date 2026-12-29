/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.mutations.GeneDefinition;
import com.arcanc.biomorphosis.content.mutations.templates.GenomeTemplate;
import com.arcanc.biomorphosis.content.mutations.types.BalanceEffectType;
import com.arcanc.biomorphosis.content.mutations.types.DamageEffectType;
import com.arcanc.biomorphosis.content.mutations.types.HealthEffectType;
import com.arcanc.biomorphosis.content.mutations.types.IGeneEffectType;
import com.arcanc.biomorphosis.content.mutations.types.JumpStrengthEffectType;
import com.arcanc.biomorphosis.content.mutations.types.ProtectionEffectType;
import com.arcanc.biomorphosis.content.mutations.types.SpeedEffectType;
import com.arcanc.biomorphosis.content.mutations.types.SwimSpeedEffectType;
import com.arcanc.biomorphosis.content.mutations.types.VampirismEffectType;
import com.arcanc.biomorphosis.content.mutations.types.WingsEffectType;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class GenomeReg
{
	public static final ResourceKey<Registry<IGeneEffectType<?>>> EFFECT_TYPE_KEY = ResourceKey.createRegistryKey(Database.rl("genome_effect_type"));
	public static final ResourceKey<Registry<GeneDefinition>> DEFINITION_KEY = ResourceKey.createRegistryKey(Database.mineRl("genome/effect"));
	public static final ResourceKey<Registry<GenomeTemplate>> GENOME_TEMPLATES_KEY = ResourceKey.createRegistryKey(Database.mineRl("genome/templates"));

	public static final DeferredRegister<IGeneEffectType<?>> EFFECT_TYPES = DeferredRegister.create(EFFECT_TYPE_KEY, Database.MOD_ID);
	public static Registry<IGeneEffectType<?>> EFFECT_TYPE_REGISTRY;

	public static final DeferredHolder<IGeneEffectType<?>, BalanceEffectType> BALANCE = EFFECT_TYPES.register("balance", BalanceEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, DamageEffectType> DAMAGE = EFFECT_TYPES.register("damage", DamageEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, JumpStrengthEffectType> JUMP_STRENGTH = EFFECT_TYPES.register("jump_strength", JumpStrengthEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, HealthEffectType> HEALTH = EFFECT_TYPES.register("health", HealthEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, ProtectionEffectType> PROTECTION = EFFECT_TYPES.register("protection", ProtectionEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, SpeedEffectType> SPEED = EFFECT_TYPES.register("speed", SpeedEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, SwimSpeedEffectType> SWIM_SPEED = EFFECT_TYPES.register("swim_speed", SwimSpeedEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, VampirismEffectType> VAMPIRISM = EFFECT_TYPES.register("vampirism", VampirismEffectType :: new);
	public static final DeferredHolder<IGeneEffectType<?>, WingsEffectType> WINGS = EFFECT_TYPES.register("wings", WingsEffectType :: new);

	private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(DEFINITION_KEY, GeneDefinition.CODEC, GeneDefinition.CODEC, regBuilder -> Registration.makeRegistry(regBuilder, DEFINITION_KEY));
		event.dataPackRegistry(GENOME_TEMPLATES_KEY, GenomeTemplate.CODEC, GenomeTemplate.CODEC, regBuilder -> Registration.makeRegistry(regBuilder, GENOME_TEMPLATES_KEY));
	}

	public static void init(final IEventBus modEventBus)
	{
		EFFECT_TYPE_REGISTRY = EFFECT_TYPES.makeRegistry(builder -> Registration.makeRegistry(builder, EFFECT_TYPE_KEY));
		EFFECT_TYPES.register(modEventBus);
		modEventBus.addListener(GenomeReg :: registerDataPackRegister);
	}
}
