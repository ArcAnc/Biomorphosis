/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionBehaviors;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCondition;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEffect;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEffects;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionPredicate;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionRouting;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTrigger;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class InteractionTypeReg
{
	public static final ResourceKey<Registry<InteractionParticipant.Type>> PARTICIPANT_KEY = ResourceKey.createRegistryKey(Database.Interactions.PARTICIPANTS);
	public static final ResourceKey<Registry<InteractionPredicate.Type<?>>> PREDICATE_KEY = ResourceKey.createRegistryKey(Database.Interactions.PREDICATES);
	public static final ResourceKey<Registry<InteractionCondition.Type<?>>> CONDITION_KEY = ResourceKey.createRegistryKey(Database.Interactions.CONDITIONS);
	public static final ResourceKey<Registry<InteractionEffect.Type<?>>> EFFECT_KEY = ResourceKey.createRegistryKey(Database.Interactions.EFFECTS);
	public static final ResourceKey<Registry<InteractionTrigger.Type<?>>> TRIGGER_KEY = ResourceKey.createRegistryKey(Database.Interactions.TRIGGERS);
	public static final ResourceKey<Registry<InteractionRouting.Policy.Type<?>>> ROUTING_KEY = ResourceKey.createRegistryKey(Database.Interactions.ROUTING);

	private static final DeferredRegister<InteractionParticipant.Type> PARTICIPANT_TYPES = DeferredRegister.create(PARTICIPANT_KEY, Database.MOD_ID);
	private static final DeferredRegister<InteractionPredicate.Type<?>> PREDICATE_TYPES = DeferredRegister.create(PREDICATE_KEY, Database.MOD_ID);
	private static final DeferredRegister<InteractionCondition.Type<?>> CONDITION_TYPES = DeferredRegister.create(CONDITION_KEY, Database.MOD_ID);
	private static final DeferredRegister<InteractionEffect.Type<?>> EFFECT_TYPES = DeferredRegister.create(EFFECT_KEY, Database.MOD_ID);
	private static final DeferredRegister<InteractionTrigger.Type<?>> TRIGGER_TYPES = DeferredRegister.create(TRIGGER_KEY, Database.MOD_ID);
	private static final DeferredRegister<InteractionRouting.Policy.Type<?>> ROUTING_TYPES = DeferredRegister.create(ROUTING_KEY, Database.MOD_ID);

	public static final Registry<InteractionParticipant.Type> PARTICIPANTS = PARTICIPANT_TYPES.makeRegistry(builder -> builder.sync(false));
	public static final Registry<InteractionPredicate.Type<?>> PREDICATES = PREDICATE_TYPES.makeRegistry(builder -> builder.sync(false));
	public static final Registry<InteractionCondition.Type<?>> CONDITIONS = CONDITION_TYPES.makeRegistry(builder -> builder.sync(false));
	public static final Registry<InteractionEffect.Type<?>> EFFECTS = EFFECT_TYPES.makeRegistry(builder -> builder.sync(false));
	public static final Registry<InteractionTrigger.Type<?>> TRIGGERS = TRIGGER_TYPES.makeRegistry(builder -> builder.sync(false));
	public static final Registry<InteractionRouting.Policy.Type<?>> ROUTING = ROUTING_TYPES.makeRegistry(builder -> builder.sync(false));

	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> CARGO =
			PARTICIPANT_TYPES.register(Database.Interactions.CARGO.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> WORLD_OBJECT =
			PARTICIPANT_TYPES.register(Database.Interactions.WORLD_OBJECT.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> TRUNK =
			PARTICIPANT_TYPES.register(Database.Interactions.TRUNK.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> BLOCK =
			PARTICIPANT_TYPES.register(Database.Interactions.BLOCK.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> WORLD_FLUID =
			PARTICIPANT_TYPES.register(Database.Interactions.WORLD_FLUID.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> ENTITY =
			PARTICIPANT_TYPES.register(Database.Interactions.ENTITY.getPath(), InteractionParticipant.Type :: new);
	public static final DeferredHolder<InteractionParticipant.Type, InteractionParticipant.Type> SHELL =
			PARTICIPANT_TYPES.register(Database.Interactions.SHELL.getPath(), InteractionParticipant.Type :: new);

	public static final DeferredHolder<InteractionPredicate.Type<?>, InteractionPredicate.Type<InteractionPredicate.Resource>> RESOURCE =
			PREDICATE_TYPES.register(Database.Interactions.RESOURCE.getPath(), () -> new InteractionPredicate.Type<>(
					ResourcePredicate.CODEC.fieldOf("predicate").
							xmap(InteractionPredicate.Resource :: new, InteractionPredicate.Resource :: predicate)));

	private InteractionTypeReg()
	{
	}

	static void init(final IEventBus bus)
	{
		InteractionBehaviors.register();
		InteractionEffects.register();
		PARTICIPANT_TYPES.register(bus);
		PREDICATE_TYPES.register(bus);
		CONDITION_TYPES.register(bus);
		EFFECT_TYPES.register(bus);
		TRIGGER_TYPES.register(bus);
		ROUTING_TYPES.register(bus);
	}

	public static void predicate(ResourceLocation id, Supplier<? extends InteractionPredicate.Type<?>> type)
	{
		PREDICATE_TYPES.register(id.getPath(), type);
	}

	public static void condition(ResourceLocation id, Supplier<? extends InteractionCondition.Type<?>> type)
	{
		CONDITION_TYPES.register(id.getPath(), type);
	}

	public static void effect(ResourceLocation id, Supplier<? extends InteractionEffect.Type<?>> type)
	{
		EFFECT_TYPES.register(id.getPath(), type);
	}

	public static void trigger(ResourceLocation id, Supplier<? extends InteractionTrigger.Type<?>> type)
	{
		TRIGGER_TYPES.register(id.getPath(), type);
	}

	public static void routing(ResourceLocation id, Supplier<? extends InteractionRouting.Policy.Type<?>> type)
	{
		ROUTING_TYPES.register(id.getPath(), type);
	}
}
