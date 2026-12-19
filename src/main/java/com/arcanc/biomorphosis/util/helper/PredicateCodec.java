/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.helper;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

import java.util.function.Supplier;

/** Bounds recursion across all predicate codecs participating in the same parse or encode. */
public final class PredicateCodec<V> implements Codec<V>
{
	private static final int MAX_DEPTH = 8;
	private static final int MAX_NODES = 128;
	private static final ThreadLocal<Budget> ACTIVE = new ThreadLocal<>();
	private final Codec<V> delegate;

	public PredicateCodec(Supplier<Codec<V>> codec)
	{
		this.delegate = Codec.lazyInitialized(codec);
	}

	@Override
	public <T> DataResult<Pair<V, T>> decode(DynamicOps<T> ops, T input)
	{
		return check(() -> this.delegate.decode(ops, input));
	}

	@Override
	public <T> DataResult<T> encode(V input, DynamicOps<T> ops, T prefix)
	{
		return check(() -> this.delegate.encode(input, ops, prefix));
	}

	private static <T> DataResult<T> check(Supplier<DataResult<T>> action)
	{
		Budget budget = ACTIVE.get();
		if (budget == null)
		{
			budget = new Budget();
			ACTIVE.set(budget);
		}
		if (budget.depth >= MAX_DEPTH || budget.nodes >= MAX_NODES)
			return DataResult.error(() -> "Predicate exceeds " + MAX_DEPTH + " levels or " + MAX_NODES + " nodes");
		budget.depth++;
		budget.nodes++;
		try
		{
			return action.get();
		}
		finally
		{
			if (--budget.depth == 0)
				ACTIVE.remove();
		}
	}

	private static final class Budget
	{
		private int depth;
		private int nodes;
	}
}
