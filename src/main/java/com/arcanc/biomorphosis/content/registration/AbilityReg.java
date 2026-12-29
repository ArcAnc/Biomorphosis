/**
 * @author ArcAnc
 * Created at: 04.08.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.ability.Ability;
import com.arcanc.biomorphosis.content.ability.AbilityType;
import com.arcanc.biomorphosis.content.ability.EntityAbilityDefinition;
import com.arcanc.biomorphosis.content.ability.IAbility;
import com.arcanc.biomorphosis.content.ability.IAbilityType;
import com.arcanc.biomorphosis.content.ability.hook.HookAbility;
import com.arcanc.biomorphosis.content.ability.hook.HookAbilityType;
import com.arcanc.biomorphosis.content.ability.spike.SpikeBarrageAbility;
import com.arcanc.biomorphosis.content.ability.spike.SpikeBarrageAbilityType;
import com.arcanc.biomorphosis.content.ability.wave.WaveAbility;
import com.arcanc.biomorphosis.content.ability.wave.WaveAbilityType;
import com.arcanc.biomorphosis.util.Database;

import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class AbilityReg
{
	public static final ResourceKey<Registry<IAbilityType<?>>> TYPE_KEY = ResourceKey.createRegistryKey(Database.rl("ability_type"));
	public static final ResourceKey<Registry<IAbility>> ABILITY_KEY = ResourceKey.createRegistryKey(Database.rl("ability"));
	public static final ResourceKey<Registry<EntityAbilityDefinition>> ENTITY_ABILITY_KEY = ResourceKey.createRegistryKey(Database.mineRl("entity_ability"));

	public static final DeferredRegister<IAbilityType<?>> TYPES = DeferredRegister.create(TYPE_KEY, Database.MOD_ID);
	public static final DeferredRegister<IAbility> ABILITIES = DeferredRegister.create(ABILITY_KEY, Database.MOD_ID);

	public static Registry<IAbilityType<?>> TYPE_REGISTRY;
	public static Registry<IAbility> ABILITY_REGISTRY;

	public static final DeferredHolder<IAbilityType<?>, IAbilityType<Ability>> BASIC = registerType(
			"basic", () -> new AbilityType<>(Ability.class));
	public static final DeferredHolder<IAbilityType<?>, IAbilityType<WaveAbility>> WAVE_TYPE = registerType(
			"wave", WaveAbilityType :: new);
	public static final DeferredHolder<IAbilityType<?>, IAbilityType<HookAbility>> HOOK_TYPE = registerType(
			"hook", HookAbilityType :: new);
	public static final DeferredHolder<IAbilityType<?>, IAbilityType<SpikeBarrageAbility>> SPIKE_BARRAGE_TYPE = registerType(
			"spike_barrage", SpikeBarrageAbilityType :: new);

	public static final DeferredHolder<IAbility, WaveAbility> WAVE = register(
			"wave", () -> new WaveAbility(WAVE_TYPE));
	public static final DeferredHolder<IAbility, HookAbility> HOOK = register(
			"hook", () -> new HookAbility(HOOK_TYPE));
	public static final DeferredHolder<IAbility, SpikeBarrageAbility> SPIKE_BARRAGE = register(
			"spike_barrage", () -> new SpikeBarrageAbility(SPIKE_BARRAGE_TYPE));

	public static <A extends IAbility> DeferredHolder<IAbilityType<?>, IAbilityType<A>> registerType(
			String name, Supplier<? extends IAbilityType<A>> type)
	{
		return TYPES.register(name, type);
	}

	public static DeferredHolder<IAbility, Ability> register(String name, int cooldownTicks)
	{
		return register(name, () -> new Ability(BASIC, cooldownTicks));
	}

	public static <A extends IAbility> DeferredHolder<IAbility, A> register(String name, Supplier<? extends A> ability)
	{
		return ABILITIES.register(name, ability);
	}

	private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(ENTITY_ABILITY_KEY, EntityAbilityDefinition.CODEC, EntityAbilityDefinition.CODEC,
				regBuilder -> Registration.makeRegistry(regBuilder, ENTITY_ABILITY_KEY));
	}

	public static void init(final IEventBus modEventBus)
	{
		TYPE_REGISTRY = TYPES.makeRegistry(builder -> Registration.makeRegistry(builder, TYPE_KEY));
		ABILITY_REGISTRY = ABILITIES.makeRegistry(builder -> Registration.makeRegistry(builder, ABILITY_KEY));
		TYPES.register(modEventBus);
		ABILITIES.register(modEventBus);
		modEventBus.addListener(AbilityReg :: registerDataPackRegistry);
	}
}
