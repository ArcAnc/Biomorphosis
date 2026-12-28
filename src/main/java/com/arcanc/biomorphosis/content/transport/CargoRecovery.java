/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Spleen slots are saved together with their source ledger, so claiming a cargo is a single save operation. */
public final class CargoRecovery
{
	public static final int SLOTS = 9;
	private final SavedData data;
	private final BooleanSupplier writable;
	private final Map<UUID, Map<Integer, TransportCargo>> contents = new HashMap<>();
	private int size;

	public CargoRecovery(SavedData data, BooleanSupplier writable)
	{
		this.data = data;
		this.writable = writable;
	}

	private long indexedAt = Long.MIN_VALUE;
	private final Map<UUID, List<TransportCargo>> byOwner = new HashMap<>();

	/** Share one snapshot across all spleens. The ledger rechecks identity before each transfer. */
	public List<TransportCargo> candidates(long time, UUID owner, Supplier<List<TransportCargo>> held)
	{
		if (this.indexedAt != time)
		{
			this.byOwner.clear();
			for (TransportCargo cargo : held.get())
				cargo.origin().owner().ifPresent(id -> this.byOwner.computeIfAbsent(id, ignored -> new ArrayList<>()).add(cargo));
			this.indexedAt = time;
		}
		return this.byOwner.getOrDefault(owner, List.of());
	}

	public int size()
	{
		return this.size;
	}

	public void load(List<Entry> entries, Set<UUID> existing)
	{
		HashSet<UUID> ids = new HashSet<>(existing);
		for (CargoRecovery.Entry entry : entries)
		{
			TransportCargo cargo = entry.cargo();
			if (cargo.movement().isPresent() || cargo.origin().owner().isEmpty() || !ids.add(cargo.id()) ||
					this.contents.computeIfAbsent(entry.node(), ignored -> new HashMap<>()).putIfAbsent(entry.slot(), cargo) != null)
				throw new IllegalArgumentException("Invalid stored cargo " + cargo.id());
			this.size++;
		}
	}

	public List<Entry> save()
	{
		ArrayList<CargoRecovery.Entry> entries = new ArrayList<Entry>(this.size);
		this.contents.forEach((node, slots) -> slots.forEach((slot, cargo) -> entries.add(new Entry(node, slot, cargo))));
		return entries;
	}

	public @Nullable TransportCargo get(UUID node, int slot)
	{
		Map<Integer, TransportCargo> slots = this.contents.get(node);
		return slots == null ? null : slots.get(slot);
	}

	public boolean store(UUID node, int slot, TransportCargo cargo)
	{
		if (!this.writable.getAsBoolean() || cargo.movement().isPresent() || cargo.origin().owner().isEmpty() ||
				slot < 0 || slot >= SLOTS || get(node, slot) != null)
			return false;
		this.contents.computeIfAbsent(node, ignored -> new HashMap<>()).put(slot, cargo);
		this.size++;
		this.data.setDirty();
		return true;
	}

	public Optional<TransportResource> extract(UUID node, int slot, UUID owner, int amount, boolean simulate)
	{
		TransportCargo cargo = get(node, slot);
		if (cargo == null || !this.writable.getAsBoolean() || amount <= 0 || cargo.origin().owner().filter(owner :: equals).isEmpty())
			return Optional.empty();
		TransportResource.Split split = cargo.resource().split(Math.min(amount, cargo.resource().amount()));
		if (!simulate)
		{
			Map<Integer, TransportCargo> slots = this.contents.get(node);
			if (split.remainder().isPresent())
				slots.put(slot, cargo.revise(split.remainder().get(), cargo.recipient(), cargo.position(), true, Optional.empty()));
			else
			{
				slots.remove(slot);
				this.size--;
				if (slots.isEmpty())
					this.contents.remove(node);
			}
			this.data.setDirty();
		}
		return Optional.of(split.taken());
	}

	public List<TransportCargo> release(UUID node)
	{
		if (!this.writable.getAsBoolean())
			return List.of();
		Map<Integer, TransportCargo> slots = this.contents.remove(node);
		if (slots == null)
			return List.of();
		this.size -= slots.size();
		this.data.setDirty();
		return List.copyOf(slots.values());
	}

	public record Entry(UUID node, int slot, TransportCargo cargo)
	{
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("node").forGetter(Entry :: node),
				Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Entry :: slot),
				TransportCargo.CODEC.fieldOf("cargo").forGetter(Entry :: cargo)).
				apply(instance, Entry :: new));
	}
}
