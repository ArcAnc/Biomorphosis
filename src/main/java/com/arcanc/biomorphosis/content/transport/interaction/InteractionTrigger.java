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

public interface InteractionTrigger
{
	Codec<InteractionTrigger> CODEC = Codec.lazyInitialized(() -> InteractionTypeReg.TRIGGERS.byNameCodec().
			dispatch(InteractionTrigger :: type, Type :: codec));

	Type<?> type();

	boolean fires(Timing time);

	record Type<T extends InteractionTrigger>(MapCodec<T> codec)
	{
	}

	record Timing(long duration, long lastApplied, boolean starting, boolean ending)
	{
	}
}
