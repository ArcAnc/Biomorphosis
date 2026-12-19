/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Tracks only chunks already sent to each observer. */
final class WorldObjectTracking<P>
{
	private final Map<P, Set<Long>> watchedByPlayer = new HashMap<>();
	private final Map<Long, Set<P>> watchersByChunk = new HashMap<>();

	boolean watch(P player, long chunk)
	{
		if (!this.watchedByPlayer.computeIfAbsent(player, key -> new HashSet<>()).add(chunk))
			return false;
		this.watchersByChunk.computeIfAbsent(chunk, key -> new HashSet<>()).add(player);
		return true;
	}

	boolean unwatch(P player, long chunk)
	{
		Set<Long> watched = this.watchedByPlayer.get(player);
		if (watched == null || !watched.remove(chunk))
			return false;
		removeWatcher(player, chunk);
		if (watched.isEmpty())
			this.watchedByPlayer.remove(player);
		return true;
	}

	void forget(P player)
	{
		Set<Long> watched = this.watchedByPlayer.remove(player);
		if (watched != null)
			for (long chunk : watched)
				removeWatcher(player, chunk);
	}

	boolean sees(P player, Set<Long> objectChunks, @Nullable Long except)
	{
		Set<Long> watched = this.watchedByPlayer.getOrDefault(player, Set.of());
		for (long chunk : objectChunks)
			if ((except == null || chunk != except) && watched.contains(chunk))
				return true;
		return false;
	}

	Set<P> observing(Set<Long> before, Set<Long> after)
	{
		Set<P> result = new HashSet<>();
		for (long chunk : before)
			result.addAll(this.watchersByChunk.getOrDefault(chunk, Set.of()));
		for (long chunk : after)
			result.addAll(this.watchersByChunk.getOrDefault(chunk, Set.of()));
		return result;
	}

	private void removeWatcher(P player, long chunk)
	{
		Set<P> watchers = this.watchersByChunk.get(chunk);
		watchers.remove(player);
		if (watchers.isEmpty())
			this.watchersByChunk.remove(chunk);
	}
}
