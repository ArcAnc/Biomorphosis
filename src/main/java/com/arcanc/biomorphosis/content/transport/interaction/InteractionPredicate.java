/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.util.helper.PredicateCodec;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Inspects immutable observations only. Use CODEC for nested predicates. */
public interface InteractionPredicate
{
	Codec<InteractionPredicate> CODEC = new PredicateCodec<>(Dispatch :: new);

	Type<?> type();

	boolean test(InteractionParticipant participant);

	record Type<P extends InteractionPredicate>(MapCodec<P> codec)
	{
	}

	record Resource(ResourcePredicate predicate) implements InteractionPredicate
	{
		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.RESOURCE.get();
		}

		@Override
		public boolean test(InteractionParticipant participant)
		{
			return participant.resource().filter(this.predicate).isPresent();
		}
	}
	final class Dispatch implements Codec<InteractionPredicate>
	{
		private final Codec<InteractionPredicate> registered = InteractionTypeReg.PREDICATES.byNameCodec().
				dispatch(InteractionPredicate :: type, Type :: codec);

		private Dispatch()
		{
		}

		@Override
		public <T> DataResult<Pair<InteractionPredicate, T>> decode(DynamicOps<T> ops, T input)
		{
			return ops.get(input, "type").flatMap(value -> ResourceLocation.CODEC.parse(ops, value)).flatMap(id ->
					InteractionTypeReg.PREDICATES.containsKey(id) ? this.registered.decode(ops, input) :
							ResourcePredicate.CODEC.decode(ops, input).map(pair -> pair.mapFirst(Resource :: new)));
		}

		@Override
		public <T> DataResult<T> encode(InteractionPredicate input, DynamicOps<T> ops, T prefix)
		{
			// Keep an explicit resource wrapper when the two registries share a predicate ID.
			if (input instanceof Resource resource && Optional.ofNullable(TransportReg.PREDICATES.getKey(resource.predicate().type())).
					filter(InteractionTypeReg.PREDICATES :: containsKey).isEmpty())
				return ResourcePredicate.CODEC.encode(resource.predicate(), ops, prefix);
			return this.registered.encode(input, ops, prefix);
		}
	}

}
