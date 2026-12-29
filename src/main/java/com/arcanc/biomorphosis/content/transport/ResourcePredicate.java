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
import com.arcanc.biomorphosis.util.helper.PredicateCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import java.util.function.Predicate;

/** A pure resource query. Recursive extensions should use CODEC for their children. */
public interface ResourcePredicate extends Predicate<TransportResource>
{
	Codec<ResourcePredicate> CODEC = new PredicateCodec<>(() ->
			TransportReg.PREDICATES.byNameCodec().dispatch(ResourcePredicate :: type, Type :: codec));

	Type<?> type();

	record Type<P extends ResourcePredicate>(MapCodec<P> codec)
	{
	}

}
