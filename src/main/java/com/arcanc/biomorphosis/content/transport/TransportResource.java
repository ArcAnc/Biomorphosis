/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.mojang.serialization.Codec;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** An immutable, nonempty quantity of one resource variant. */
public interface TransportResource
{
	Codec<TransportResource> CODEC = Codec.lazyInitialized(() -> TransportReg.RESOURCES.byNameCodec().
			dispatch(TransportResource :: type, TransportResourceType :: codec));
	StreamCodec<RegistryFriendlyByteBuf, TransportResource> STREAM_CODEC = resourceStreamCodec();

	private static StreamCodec<RegistryFriendlyByteBuf, TransportResource> resourceStreamCodec()
	{
		StreamCodec<RegistryFriendlyByteBuf, TransportResourceType<?>> type = ResourceLocation.STREAM_CODEC.<TransportResourceType<?>>map(id ->
		{
			TransportResourceType<?> registered = TransportReg.RESOURCES.get(id);
			if (registered == null)
				throw new DecoderException("Unknown transport resource type " + id);
			return registered;
		}, resourceType ->
		{
			ResourceLocation id = TransportReg.RESOURCES.getKey(resourceType);
			if (id == null)
				throw new EncoderException("Unregistered transport resource type " + resourceType);
			return id;
		}).cast();
		return type.dispatch(TransportResource :: type, TransportResourceType :: streamCodec);
	}

	TransportResourceType<?> type();

	ResourceLocation variant();

	default Component displayName()
	{
		return Component.literal(variant().toString());
	}

	int amount();

	int maxAmount();

	/** Returns an independent value of the same variant, with 1 <= amount <= maxAmount(). */
	TransportResource withAmount(int amount);

	boolean sameVariant(TransportResource other);

	default boolean isInTag(ResourceLocation tag)
	{
		return false;
	}

	default DataComponentMap components()
	{
		return DataComponentMap.EMPTY;
	}

	/** Applies a patch to an independent resource value, if the type supports it. */
	default Optional<TransportResource> withComponents(DataComponentPatch patch)
	{
		return Optional.empty();
	}

	default TransportResource copy()
	{
		return withAmount(amount());
	}

	default Optional<TransportResource> reducedBy(int removed)
	{
		if (removed < 0 || removed > amount())
			throw new IllegalArgumentException("Invalid removed quantity " + removed);
		return removed == amount() ? Optional.empty() : Optional.of(removed == 0 ? this : withAmount(amount() - removed));
	}

	default Split split(int quantity)
	{
		if (quantity <= 0 || quantity > amount())
			throw new IllegalArgumentException("Invalid split quantity " + quantity);
		return new Split(withAmount(quantity), reducedBy(quantity));
	}

	default Optional<TransportResource> merge(TransportResource other)
	{
		if (type() != other.type() || !sameVariant(other) || other.amount() > maxAmount() - amount())
			return Optional.empty();
		return Optional.of(withAmount(amount() + other.amount()));
	}

	default double volume(TransportDefinitions definitions)
	{
		return definitions.unitVolume(this) * amount();
	}

	default boolean canRelease()
	{
		return false;
	}

	default boolean canReleaseAt(ServerLevel level, TransportLocation location)
	{
		return canRelease() && location.isAvailable(level);
	}

	/**
	 * Releases a quantity into the world and returns the quantity actually released. The owner
	 * deducts exactly that quantity, keeping any remainder. Call only on the server thread.
	 */
	default int release(ServerLevel level, TransportLocation location)
	{
		return 0;
	}

	record Split(TransportResource taken, Optional<TransportResource> remainder)
	{
	}
}
