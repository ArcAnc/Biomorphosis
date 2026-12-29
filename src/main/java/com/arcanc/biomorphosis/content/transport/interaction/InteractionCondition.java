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
import com.arcanc.biomorphosis.util.helper.PredicateCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import java.util.Map;
import java.util.Set;

/** Cross-participant and environment checks, without access to a mutable level. */
public interface InteractionCondition
{
	Codec<InteractionCondition> CODEC = new PredicateCodec<>(() -> InteractionTypeReg.CONDITIONS.byNameCodec().
			dispatch(InteractionCondition :: type, Type :: codec));

	Type<?> type();

	boolean test(InteractionContact contact, Map<String, InteractionParticipant> roles, long duration);

	default Set<String> references()
	{
		return Set.of();
	}

	record Type<C extends InteractionCondition>(MapCodec<C> codec)
	{
	}
}
