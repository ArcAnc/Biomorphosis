/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

final class BallisticData extends SavedData
{
	static final int MAX_ORGANS = 1024;
	static final int MAX_RESOURCES = 1024;
	private static final int MAX_SAVED = 16384;
	private static final String NAME = Database.MOD_ID + "_ballistics";
	private static final Factory<BallisticData> FACTORY = new Factory<>(BallisticData :: new, BallisticData :: load);
	private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Organ.CODEC.sizeLimitedListOf(MAX_SAVED).fieldOf("organs").forGetter(Contents :: organs),
			TransportCargo.CODEC.sizeLimitedListOf(MAX_SAVED).fieldOf("cargoes").forGetter(Contents :: cargoes),
			CargoRecovery.Entry.CODEC.sizeLimitedListOf(MAX_SAVED).optionalFieldOf("spleens", List.of()).forGetter(Contents :: spleens),
			Waiting.CODEC.sizeLimitedListOf(MAX_SAVED).optionalFieldOf("waiting", List.of()).forGetter(Contents :: waiting)).
			apply(instance, Contents :: new));

	private final Map<BlockPos, Organ> byPosition = new LinkedHashMap<>();
	final Map<BlockPos, Organ> organs = Collections.unmodifiableMap(this.byPosition);
	private final List<LinkedHashSet<BlockPos>> phases = new ArrayList<>(BallisticNetwork.ORGAN_INTERVAL);
	private int occupiedBuffers;
	final Map<UUID, TransportCargo> cargoes = new LinkedHashMap<>();
	final Map<UUID, Long> waiting = new LinkedHashMap<>();
	private final Set<UUID> portalArrivals = new HashSet<>();
	private int arrivalTick;
	private CompoundTag original = new CompoundTag();
	boolean writable = true;
	final CargoRecovery spleens = new CargoRecovery(this, () -> this.writable);

	BallisticData()
	{
		for (int i = 0; i < BallisticNetwork.ORGAN_INTERVAL; i++)
			this.phases.add(new LinkedHashSet<>());
	}

	static BallisticData get(ServerLevel level)
	{
		return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
	}

	static BallisticData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		BallisticData data = new BallisticData();
		try
		{
			if (tag.contains("format") && (!tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != 1))
				throw new IllegalArgumentException("Unsupported ballistic save format");
			BallisticData.Contents contents = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
			for (Organ organ : contents.organs())
			{
				if (data.organs.containsKey(organ.pos()))
					throw new IllegalArgumentException("Duplicate ballistic organ at " + organ.pos());
				data.index(organ);
			}
			for (TransportCargo cargo : contents.cargoes())
				if (cargo.movement().isPresent() && !(cargo.movement().get() instanceof BallisticMedium.Flight))
					throw new IllegalArgumentException("Invalid ballistic cargo " + cargo.id());
				else if (data.cargoes.putIfAbsent(cargo.id(), cargo) != null)
					throw new IllegalArgumentException("Duplicate ballistic cargo " + cargo.id());
			for (BallisticData.Waiting entry : contents.waiting())
			{
				TransportCargo cargo = data.cargoes.get(entry.id());
				if (cargo == null || !(cargo.movement().orElse(null) instanceof BallisticMedium.Flight) ||
						data.waiting.putIfAbsent(entry.id(), entry.chunk()) != null)
					throw new IllegalArgumentException("Invalid waiting flight " + entry.id());
			}
			data.spleens.load(contents.spleens(), data.cargoes.keySet());
			if (data.resources() > MAX_SAVED)
				throw new IllegalArgumentException("Too many ballistic resources");
		}
		catch (RuntimeException error)
		{
			data = new BallisticData();
			data.original = tag.copy();
			data.writable = false;
			Database.LOGGER.error("Cannot load {}. Ballistic transport is read-only.", NAME, error);
		}
		return data;
	}

	int flights()
	{
		return (int)this.cargoes.values().stream().filter(cargo -> cargo.movement().isPresent() &&
				!this.waiting.containsKey(cargo.id())).count();
	}

	void beginTick(int tick)
	{
		if (this.arrivalTick != tick)
		{
			this.portalArrivals.clear();
			this.arrivalTick = tick;
		}
	}

	boolean arrived(UUID id, int tick)
	{
		return this.arrivalTick == tick && this.portalArrivals.contains(id);
	}

	/** Called on the server thread after both portal positions have been checked. */
	boolean transferTo(BallisticData target, TransportCargo cargo, TransportLocation exit, int tick)
	{
		UUID id = cargo.id();
		if (!this.writable || !target.writable || this.cargoes.get(id) != cargo || this.waiting.containsKey(id) ||
				arrived(id, tick) || !(cargo.movement().orElse(null) instanceof BallisticMedium.Flight flight) ||
				!flight.profile().portal() || flight.integrity() <= 0 || flight.age() >= BallisticMedium.MAX_AGE ||
				cargo.position().dimension().equals(exit.dimension()) || target.cargoes.containsKey(id) || target.spleens.contains(id) ||
				target.resources() >= MAX_RESOURCES || target.flights() >= BallisticNetwork.MAX_FLIGHTS)
			return false;
		TransportCargo moved = cargo.revise(cargo.resource(), Optional.empty(), exit, cargo.returning(), cargo.movement());
		this.cargoes.remove(id);
		target.cargoes.put(id, moved);
		target.beginTick(tick);
		target.portalArrivals.add(id);
		target.setDirty();
		setDirty();
		return true;
	}

	int resources()
	{
		return this.cargoes.size() + this.spleens.size() + this.occupiedBuffers;
	}

	private LinkedHashSet<BlockPos> phase(long hash)
	{
		return this.phases.get(Math.floorMod(hash, BallisticNetwork.ORGAN_INTERVAL));
	}

	private void index(Organ organ)
	{
		Organ previous = this.byPosition.put(organ.pos(), organ);
		if (previous == null)
			phase(organ.pos().hashCode()).add(organ.pos());
		else
			this.occupiedBuffers -= previous.buffers();
		this.occupiedBuffers += organ.buffers();
	}

	void put(Organ organ)
	{
		if (organ.empty())
			removeOrgan(organ.pos());
		else
		{
			index(organ);
			setDirty();
		}
	}

	@Nullable
	Organ removeOrgan(BlockPos pos)
	{
		Organ removed = this.byPosition.remove(pos);
		if (removed != null)
		{
			phase(pos.hashCode()).remove(pos);
			this.occupiedBuffers -= removed.buffers();
			setDirty();
		}
		return removed;
	}

	/** Take a bounded snapshot before capabilities can add or remove organs. */
	List<BlockPos> serviceBatch(long time)
	{
		LinkedHashSet<BlockPos> due = phase(time);
		if (due.isEmpty())
			return List.of();
		int count = Math.min(due.size(), BallisticNetwork.ORGAN_CHECKS_PER_TICK);
		List<BlockPos> batch = new ArrayList<>(count);
		for (int index = 0; index < count; index++)
		{
			BlockPos pos = due.removeFirst();
			due.addLast(pos);
			batch.add(pos);
		}
		return batch;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		if (!this.writable)
			return this.original.copy();
		CompoundTag encoded = (CompoundTag)CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
				new Contents(List.copyOf(this.organs.values()), List.copyOf(this.cargoes.values()), this.spleens.save(),
						this.waiting.entrySet().stream().map(entry -> new Waiting(entry.getKey(), entry.getValue())).toList())).getOrThrow();
		encoded.putInt("format", 1);
		return encoded;
	}

	public record Organ(BlockPos pos, Optional<BlockPos> receiver, ResourceLocation profile, boolean high, int storedSugar, Optional<TransportResource> items,
				 Optional<TransportResource> fluid, boolean fluidNext, Optional<Vec3> velocity, LaunchSettings settings)
	{
		private static final Codec<Organ> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				BlockPos.CODEC.fieldOf("position").forGetter(Organ :: pos),
				BlockPos.CODEC.optionalFieldOf("receiver").forGetter(Organ :: receiver),
				ResourceLocation.CODEC.optionalFieldOf("profile", ShellProfile.STANDARD).forGetter(Organ :: profile),
				Codec.BOOL.optionalFieldOf("high", false).forGetter(Organ :: high),
				Codec.intRange(0, 64).optionalFieldOf("fuel", 0).forGetter(Organ :: storedSugar),
				TransportResource.CODEC.optionalFieldOf("items").forGetter(Organ :: items),
				TransportResource.CODEC.optionalFieldOf("fluid").forGetter(Organ :: fluid),
				Codec.BOOL.optionalFieldOf("fluid_next", false).forGetter(Organ :: fluidNext),
				Vec3.CODEC.optionalFieldOf("velocity").forGetter(Organ :: velocity),
				LaunchSettings.CODEC.optionalFieldOf("minimum", LaunchSettings.DEFAULT).forGetter(Organ :: settings)).
				apply(instance, Organ :: new));

		public Organ
		{
			if (items.filter(resource -> resource.type() != TransportReg.ITEM.get()).isPresent() ||
					fluid.filter(resource -> resource.type() != TransportReg.FLUID.get()).isPresent())
				throw new IllegalArgumentException("Wrong ballistic buffer resource type");
			if (velocity.isPresent() && (receiver.isPresent() || !BallisticMedium.validVelocity(velocity.get())))
				throw new IllegalArgumentException("Invalid manual launch settings");
		}

		public Organ(BlockPos pos)
		{
			this(pos.immutable(), Optional.empty(), ShellProfile.STANDARD, false, 0, Optional.empty(), Optional.empty(), false, Optional.empty(), LaunchSettings.DEFAULT);
		}

		Optional<TransportResource> resource(boolean liquid)
		{
			return liquid ? this.fluid : this.items;
		}

		Organ withResource(boolean liquid, Optional<TransportResource> resource)
		{
			return new Organ(this.pos, this.receiver, this.profile, this.high, this.storedSugar, liquid ? this.items : resource,
					liquid ? resource : this.fluid, this.fluidNext, this.velocity, this.settings);
		}

		Organ configured(BlockPos target, ResourceLocation profile, boolean high)
		{
			return new Organ(this.pos, Optional.of(target.immutable()), profile, high, this.storedSugar, this.items, this.fluid, this.fluidNext, Optional.empty(), this.settings);
		}

		Organ aimed(Vec3 velocity, ResourceLocation profile)
		{
			return new Organ(this.pos, Optional.empty(), profile, false, this.storedSugar, this.items, this.fluid, this.fluidNext, Optional.of(velocity), this.settings);
		}

		Organ launched(boolean liquid, Optional<TransportResource> remainder)
		{
			return new Organ(this.pos, this.receiver, this.profile, this.high, this.storedSugar, liquid ? this.items : remainder,
					liquid ? remainder : this.fluid, !liquid, this.velocity, this.settings);
		}

		Organ withSettings(LaunchSettings settings)
		{
			return new Organ(this.pos, this.receiver, this.profile, this.high, this.storedSugar, this.items, this.fluid,
					this.fluidNext, this.velocity, settings);
		}

		private int buffers()
		{
			return (this.items.isPresent() ? 1 : 0) + (this.fluid.isPresent() ? 1 : 0);
		}

		boolean empty()
		{
			return this.settings.equals(LaunchSettings.DEFAULT) && this.velocity.isEmpty() && this.receiver.isEmpty() &&
					this.storedSugar == 0 && this.items.isEmpty() && this.fluid.isEmpty();
		}
	}

	private record Waiting(UUID id, long chunk)
	{
		private static final Codec<Waiting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Waiting :: id),
				Codec.LONG.fieldOf("chunk").forGetter(Waiting :: chunk)).
				apply(instance, Waiting :: new));
	}

	private record Contents(List<Organ> organs, List<TransportCargo> cargoes, List<CargoRecovery.Entry> spleens,
							List<Waiting> waiting)
	{
	}
}
