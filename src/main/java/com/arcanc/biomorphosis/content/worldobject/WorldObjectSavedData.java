/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;

final class WorldObjectSavedData extends SavedData
{
	private static final String NAME = Database.WorldObjects.SAVED_DATA;
	private static final Factory<WorldObjectSavedData> FACTORY = new Factory<>(WorldObjectSavedData :: new, WorldObjectSavedData :: load);
	private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			WorldObjectSnapshot.COUNTER_CODEC.fieldOf("revision").forGetter(Contents :: revision),
			WorldObjectSnapshot.STORAGE_CODEC.sizeLimitedListOf(WorldObjectIndex.MAX_OBJECTS).
					fieldOf("objects").forGetter(Contents :: objects)).
			apply(instance, Contents :: new));

	private final WorldObjectIndex index = new WorldObjectIndex();
	private long revision;
	private boolean writable = true;

	static WorldObjectSavedData get(ServerLevel level)
	{
		return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
	}

	static WorldObjectSavedData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		try
		{
			CompoundTag cleaned = removeLegacyMarkers(tag);
			Contents contents = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), cleaned).getOrThrow();
			WorldObjectSavedData data = new WorldObjectSavedData();
			data.revision = contents.revision();
			for (WorldObjectSnapshot snapshot : contents.objects())
			{
				WorldObjectManager.supports(snapshot.object());
				WorldObjectManager.parents(snapshot.object());
				if (snapshot.revision() > data.revision || data.index.get(snapshot.id()).isPresent() || !data.index.put(snapshot))
					throw new IllegalArgumentException("Invalid or duplicate world object " + snapshot.id());
			}
			if (cleaned != tag)
				data.setDirty();
			return data;
		}
		catch (IllegalArgumentException | IllegalStateException exception)
		{
			Database.LOGGER.error("Could not load {}. The world-object store is read-only.", NAME, exception);
			WorldObjectSavedData data = new WorldObjectSavedData();
			data.writable = false;
			return data;
		}
	}

	private static CompoundTag removeLegacyMarkers(CompoundTag tag)
	{
		ListTag objects = tag.getList("objects", Tag.TAG_COMPOUND);
		if (objects.stream().noneMatch(WorldObjectSavedData :: isLegacyMarker))
			return tag;
		// Filter a copy so an unsuccessful decode cannot change the original save.
		CompoundTag cleaned = tag.copy();
		cleaned.getList("objects", Tag.TAG_COMPOUND).removeIf(WorldObjectSavedData :: isLegacyMarker);
		return cleaned;
	}

	private static boolean isLegacyMarker(Tag snapshot)
	{
		return snapshot instanceof CompoundTag entry && entry.getCompound("object").getString("type").equals("biomorphosis:marker");
	}

	WorldObjectIndex index()
	{
		return this.index;
	}

	boolean writable()
	{
		return this.writable && this.revision < Long.MAX_VALUE - 1;
	}

	long nextRevision()
	{
		if (!writable())
			throw new IllegalStateException("World object store cannot accept changes");
		return this.revision + 1;
	}

	void commit(long revision)
	{
		this.revision = revision;
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		Contents contents = new Contents(this.revision, List.copyOf(this.index.all()));
		return (CompoundTag)CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents).getOrThrow();
	}

	private record Contents(long revision, List<WorldObjectSnapshot> objects)
	{
	}
}
