/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.List;

final class InteractionCodecs
{
	static final Codec<String> NAME = Codec.STRING.validate(name -> name.matches("[a-z][a-z0-9_]{0,31}") ?
			DataResult.success(name) : DataResult.error(() -> "Invalid interaction role name " + name));
	static final Codec<Integer> AMOUNT = Codec.intRange(1, Integer.MAX_VALUE);
	static final Codec<Double> SPEED = Codec.doubleRange(0, 1024);
	static final Codec<Integer> TICKS = Codec.intRange(1, 72000);

	private InteractionCodecs()
	{
	}

	static <T> Codec<List<T>> nonempty(Codec<T> codec, int limit)
	{
		return codec.sizeLimitedListOf(limit).validate(values -> values.isEmpty() ?
				DataResult.error(() -> "An interaction list requires at least one entry") : DataResult.success(values));
	}
}
