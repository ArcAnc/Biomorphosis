/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class WorldObjectIndex
{
	static final int MAX_OBJECTS = 65_536;
	private static final int MAX_OBJECT_CHUNKS = 64;
	private static final int MAX_CHUNK_OBJECTS = 256;
	private static final int MAX_QUERY_CHUNKS = 4096;
	private static final int WORLD_LIMIT = 30_001_024;

	private final Map<UUID, Entry> byId = new HashMap<>();
	private final Map<Long, Set<UUID>> byChunk = new HashMap<>();

	public Optional<WorldObjectSnapshot> get(UUID id)
	{
		return Optional.ofNullable(this.byId.get(id)).map(Entry :: snapshot);
	}

	public boolean put(WorldObjectSnapshot snapshot)
	{
		UUID id = snapshot.id();
		Entry previous = this.byId.get(id);
		if (previous == null && this.byId.size() >= MAX_OBJECTS)
			return false;

		Set<Long> chunks = coveredChunks(snapshot.object().bounds(), MAX_OBJECT_CHUNKS);
		for (long chunk : chunks)
		{
			Set<UUID> ids = this.byChunk.get(chunk);
			if (ids != null && ids.size() >= MAX_CHUNK_OBJECTS && !ids.contains(id))
				return false;
		}

		remove(id);
		this.byId.put(id, new Entry(snapshot, chunks));
		for (long chunk : chunks)
			this.byChunk.computeIfAbsent(chunk, key -> new LinkedHashSet<>()).add(id);
		return true;
	}

	boolean apply(List<WorldObjectSnapshot> before, List<WorldObjectSnapshot> after)
	{
		for (WorldObjectSnapshot snapshot : after)
			coveredChunks(snapshot.object().bounds(), MAX_OBJECT_CHUNKS);
		for (WorldObjectSnapshot snapshot : before)
			remove(snapshot.id());
		for (WorldObjectSnapshot snapshot : after)
			if (!put(snapshot))
			{
				for (WorldObjectSnapshot changed : after)
					remove(changed.id());
				for (WorldObjectSnapshot original : before)
					put(original);
				return false;
			}
		return true;
	}

	public void remove(UUID id)
	{
		Entry previous = this.byId.remove(id);
		if (previous == null)
			return;

		for (long chunk : previous.chunks())
		{
			Set<UUID> ids = this.byChunk.get(chunk);
			ids.remove(id);
			if (ids.isEmpty())
				this.byChunk.remove(chunk);
		}
	}

	boolean hasNearbyChunk(BlockPos position)
	{
		for (int x = (position.getX() - 1) >> 4; x <= (position.getX() + 1) >> 4; x++)
			for (int z = (position.getZ() - 1) >> 4; z <= (position.getZ() + 1) >> 4; z++)
				if (this.byChunk.containsKey(ChunkPos.asLong(x, z)))
					return true;
		return false;
	}

	public @Unmodifiable List<WorldObjectSnapshot> query(AABB bounds)
	{
		Set<UUID> seen = new HashSet<>();
		List<WorldObjectSnapshot> results = new ArrayList<>();
		for (long chunk : coveredChunks(bounds, MAX_QUERY_CHUNKS))
			for (UUID id : this.byChunk.getOrDefault(chunk, Set.of()))
			{
				if (!seen.add(id))
					continue;
				WorldObjectSnapshot sample = this.byId.get(id).snapshot();
				if (intersects(bounds, sample.object().bounds()))
					results.add(sample);
			}
		return List.copyOf(results);
	}

	@Unmodifiable
	List<WorldObjectSnapshot> inChunk(long chunk)
	{
		return this.byChunk.getOrDefault(chunk, Set.of()).stream().
				map(this.byId :: get).
				map(Entry :: snapshot).
				toList();
	}

	Set<Long> chunks(UUID id)
	{
		Entry entry = this.byId.get(id);
		return entry == null ? Set.of() : entry.chunks();
	}

	@Unmodifiable
	Collection<WorldObjectSnapshot> all()
	{
		return this.byId.values().stream().map(Entry :: snapshot).toList();
	}

	private static @Unmodifiable Set<Long> coveredChunks(AABB bounds, int limit)
	{
		if (!(valid(bounds.minX) && valid(bounds.minY) && valid(bounds.minZ) &&
				valid(bounds.maxX) && valid(bounds.maxY) && valid(bounds.maxZ)))
			throw new IllegalArgumentException("World object coordinates out of range");

		int minX = SectionPos.blockToSectionCoord(Mth.floor(bounds.minX));
		int minZ = SectionPos.blockToSectionCoord(Mth.floor(bounds.minZ));
		int maxX = SectionPos.blockToSectionCoord(Mth.floor(bounds.maxX));
		int maxZ = SectionPos.blockToSectionCoord(Mth.floor(bounds.maxZ));
		if ((long)(maxX - minX + 1) * (maxZ - minZ + 1) > limit)
			throw new IllegalArgumentException("World object chunk coverage exceeds " + limit);

		Set<Long> chunks = new LinkedHashSet<>();
		for (int x = minX; x <= maxX; x++)
			for (int z = minZ; z <= maxZ; z++)
				chunks.add(ChunkPos.asLong(x, z));
		return Set.copyOf(chunks);
	}

	private static boolean valid(double value)
	{
		return Math.abs(value) <= WORLD_LIMIT;
	}

	private static boolean intersects(AABB a, AABB b)
	{
		return a.minX <= b.maxX && a.maxX >= b.minX && a.minY <= b.maxY && a.maxY >= b.minY &&
				a.minZ <= b.maxZ && a.maxZ >= b.minZ;
	}

	private record Entry(WorldObjectSnapshot snapshot, Set<Long> chunks)
	{
	}
}
