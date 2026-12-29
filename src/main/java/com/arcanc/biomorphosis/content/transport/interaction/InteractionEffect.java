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
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import java.util.Set;

/** Effects describe changes to the draft. Only the medium's validated commit owns the live resources. */
public interface InteractionEffect
{
	Codec<InteractionEffect> CODEC = Codec.lazyInitialized(() -> InteractionTypeReg.EFFECTS.byNameCodec().
			dispatch(InteractionEffect :: type, Type :: codec));

	Type<?> type();

	Set<String> references();

	boolean plan(InteractionExecutionPlan plan);

	record Type<E extends InteractionEffect>(MapCodec<E> codec)
	{
	}
}
