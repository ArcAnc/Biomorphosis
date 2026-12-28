/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.util.Database;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TransportRegistries
{
	public static final ResourceKey<Registry<TransportResourceType<?>>> RESOURCE_KEY = ResourceKey.createRegistryKey(Database.Transport.RESOURCE_REGISTRY);
	public static final ResourceKey<Registry<ResourcePredicate.Type<?>>> PREDICATE_KEY = ResourceKey.createRegistryKey(Database.Transport.PREDICATE_REGISTRY);
	public static final ResourceKey<Registry<TransportEndpoint.Adapter>> ENDPOINT_KEY = ResourceKey.createRegistryKey(Database.Transport.ENDPOINT_REGISTRY);
	public static final ResourceKey<Registry<TransportMedium<?>>> MEDIUM_KEY = ResourceKey.createRegistryKey(Database.Transport.MEDIUM_REGISTRY);

	private static final DeferredRegister<TransportResourceType<?>> RESOURCE_TYPES = DeferredRegister.create(RESOURCE_KEY, Database.MOD_ID);
	private static final DeferredRegister<ResourcePredicate.Type<?>> PREDICATE_TYPES = DeferredRegister.create(PREDICATE_KEY, Database.MOD_ID);
	private static final DeferredRegister<TransportEndpoint.Adapter> ENDPOINT_TYPES = DeferredRegister.create(ENDPOINT_KEY, Database.MOD_ID);
	private static final DeferredRegister<TransportMedium<?>> MEDIUM_TYPES = DeferredRegister.create(MEDIUM_KEY, Database.MOD_ID);

	public static final Registry<TransportResourceType<?>> RESOURCES = RESOURCE_TYPES.makeRegistry(builder -> builder.sync(true));
	public static final Registry<ResourcePredicate.Type<?>> PREDICATES = PREDICATE_TYPES.makeRegistry(builder -> builder.sync(true));
	public static final Registry<TransportEndpoint.Adapter> ENDPOINTS = ENDPOINT_TYPES.makeRegistry(builder -> builder.sync(true));
	public static final Registry<TransportMedium<?>> MEDIA = MEDIUM_TYPES.makeRegistry(builder -> builder.sync(true));

	public static final DeferredHolder<TransportResourceType<?>, TransportResourceType<StackResources.Item>> ITEM =
			RESOURCE_TYPES.register(Database.Transport.ITEM.getPath(), () -> new TransportResourceType<>(
					StackResources.Item.CODEC, StackResources.Item.STREAM_CODEC, Database.Transport.ITEM_UNIT, 1,
					id -> BuiltInRegistries.ITEM.containsKey(id) && BuiltInRegistries.ITEM.get(id) != Items.AIR));
	public static final DeferredHolder<TransportResourceType<?>, TransportResourceType<StackResources.Fluid>> FLUID =
			RESOURCE_TYPES.register(Database.Transport.FLUID.getPath(), () -> new TransportResourceType<>(
					StackResources.Fluid.CODEC, StackResources.Fluid.STREAM_CODEC, Database.Transport.MILLIBUCKET_UNIT, 0.004,
					id -> BuiltInRegistries.FLUID.containsKey(id) && BuiltInRegistries.FLUID.get(id) != Fluids.EMPTY));

	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Any>> ANY =
			PREDICATE_TYPES.register(Database.Transport.ANY.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Any.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.ResourceType>> RESOURCE_TYPE =
			PREDICATE_TYPES.register(Database.Transport.RESOURCE_TYPE.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.ResourceType.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.ItemMatch>> ITEM_MATCH =
			PREDICATE_TYPES.register(Database.Transport.ITEM.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.ItemMatch.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.FluidMatch>> FLUID_MATCH =
			PREDICATE_TYPES.register(Database.Transport.FLUID.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.FluidMatch.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Tag>> TAG =
			PREDICATE_TYPES.register(Database.Transport.TAG.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Tag.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ReceptorFilterRules>> RECEPTOR_RULES =
			PREDICATE_TYPES.register(Database.Transport.RECEPTOR_RULES.getPath(), () -> new ResourcePredicate.Type<>(ReceptorFilterRules.MAP_CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Amount>> AMOUNT =
			PREDICATE_TYPES.register(Database.Transport.AMOUNT.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Amount.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Components>> COMPONENTS =
			PREDICATE_TYPES.register(Database.Transport.COMPONENTS.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Components.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Sample>> SAMPLE =
			PREDICATE_TYPES.register(Database.Transport.SAMPLE.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Sample.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.AllOf>> ALL_OF =
			PREDICATE_TYPES.register(Database.Transport.ALL_OF.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.AllOf.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.AnyOf>> ANY_OF =
			PREDICATE_TYPES.register(Database.Transport.ANY_OF.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.AnyOf.CODEC));
	public static final DeferredHolder<ResourcePredicate.Type<?>, ResourcePredicate.Type<ResourcePredicates.Not>> NOT =
			PREDICATE_TYPES.register(Database.Transport.NOT.getPath(), () -> new ResourcePredicate.Type<>(ResourcePredicates.Not.CODEC));

	public static final DeferredHolder<TransportEndpoint.Adapter, BlockTransportEndpoint.BlockAdapter<?>> BLOCK_ITEM =
			ENDPOINT_TYPES.register(Database.Transport.BLOCK_ITEM.getPath(), BlockTransportEndpoint.Items :: new);
	public static final DeferredHolder<TransportEndpoint.Adapter, BlockTransportEndpoint.BlockAdapter<?>> BLOCK_FLUID =
			ENDPOINT_TYPES.register(Database.Transport.BLOCK_FLUID.getPath(), BlockTransportEndpoint.Fluids :: new);
	public static final DeferredHolder<TransportMedium<?>, PeristalticMedium> PERISTALTIC =
			MEDIUM_TYPES.register(Database.Transport.PERISTALTIC.getPath(), PeristalticMedium :: new);
	public static final DeferredHolder<TransportMedium<?>, BallisticMedium> BALLISTIC =
			MEDIUM_TYPES.register("ballistic", BallisticMedium :: new);

	private TransportRegistries()
	{
	}

	public static void register(IEventBus bus)
	{
		RESOURCE_TYPES.register(bus);
		PREDICATE_TYPES.register(bus);
		ENDPOINT_TYPES.register(bus);
		MEDIUM_TYPES.register(bus);
	}

	static StreamCodec<RegistryFriendlyByteBuf, TransportResource> resourceStreamCodec()
	{
		StreamCodec<RegistryFriendlyByteBuf, TransportResourceType<?>> type = ResourceLocation.STREAM_CODEC.<TransportResourceType<?>>map(id ->
		{
			TransportResourceType<?> registered = RESOURCES.get(id);
			if (registered == null)
				throw new DecoderException("Unknown transport resource type " + id);
			return registered;
		}, resourceType ->
		{
			ResourceLocation id = RESOURCES.getKey(resourceType);
			if (id == null)
				throw new EncoderException("Unregistered transport resource type " + resourceType);
			return id;
		}).cast();
		return type.dispatch(TransportResource :: type, TransportResourceType :: streamCodec);
	}
}
