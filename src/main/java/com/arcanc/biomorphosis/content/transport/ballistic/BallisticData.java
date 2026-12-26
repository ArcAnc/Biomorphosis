/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

final class BallisticData extends SavedData
{
	static final int MAX_ORGANS = 1024;
	static final int MAX_RESOURCES = 1024;
	private static final String NAME = Database.MOD_ID + "_ballistics";
	private static final Factory<BallisticData> FACTORY = new Factory<>(BallisticData :: new, BallisticData :: load);
	private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Organ.CODEC.sizeLimitedListOf(MAX_ORGANS).fieldOf("organs").forGetter(Contents :: organs),
			TransportCargo.CODEC.sizeLimitedListOf(MAX_RESOURCES).fieldOf("cargoes").forGetter(Contents :: cargoes),
			CargoRecovery.Entry.CODEC.sizeLimitedListOf(MAX_RESOURCES).optionalFieldOf("spleens", List.of()).forGetter(Contents :: spleens)).
			apply(instance, Contents :: new));

	final Map<BlockPos, Organ> organs = new LinkedHashMap<>();
	final Map<UUID, TransportCargo> cargoes = new LinkedHashMap<>();
	boolean writable = true;
	final CargoRecovery spleens = new CargoRecovery(this, () -> this.writable);

	static BallisticData get(ServerLevel level)
	{
		return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
	}

	static BallisticData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		var data = new BallisticData();
		try
		{
			var contents = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
			for (var organ : contents.organs())
				if (data.organs.putIfAbsent(organ.pos(), organ) != null)
					throw new IllegalArgumentException("Duplicate ballistic organ at " + organ.pos());
			for (var cargo : contents.cargoes())
				if (data.cargoes.putIfAbsent(cargo.id(), cargo) != null)
					throw new IllegalArgumentException("Duplicate ballistic cargo " + cargo.id());
			data.spleens.load(contents.spleens(), data.cargoes.keySet(),
					cargo -> data.cargoes.put(cargo.id(), cargo));
			if (data.resources() > MAX_RESOURCES)
				throw new IllegalArgumentException("Too many ballistic resources");
		}
		catch (RuntimeException error)
		{
			data.writable = false;
			Database.LOGGER.error("Cannot load {}. Ballistic transport is read-only.", NAME, error);
		}
		return data;
	}

	int resources()
	{
		int count = this.cargoes.size() + this.spleens.size();
		for (var organ : this.organs.values())
		{
			if (organ.items().isPresent())
				count++;
			if (organ.fluid().isPresent())
				count++;
		}
		return count;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		return (CompoundTag)CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
				new Contents(List.copyOf(this.organs.values()), List.copyOf(this.cargoes.values()), this.spleens.save())).getOrThrow();
	}

	public record Organ(BlockPos pos, Optional<BlockPos> receiver, ResourceLocation profile, boolean high, int storedSugar, Optional<TransportResource> items,
				 Optional<TransportResource> fluid, boolean fluidNext, Optional<Vec3> velocity)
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
				Vec3.CODEC.optionalFieldOf("velocity").forGetter(Organ :: velocity)).
				apply(instance, Organ :: new));

		public Organ
		{
			if (velocity.isPresent() && (receiver.isPresent() || !BallisticMedium.validVelocity(velocity.get())))
				throw new IllegalArgumentException("Invalid manual launch settings");
		}

		public Organ(BlockPos pos)
		{
			this(pos.immutable(), Optional.empty(), ShellProfile.STANDARD, false, 0, Optional.empty(), Optional.empty(), false, Optional.empty());
		}

		Optional<TransportResource> resource(boolean liquid)
		{
			return liquid ? this.fluid : this.items;
		}

		Organ withResource(boolean liquid, Optional<TransportResource> resource)
		{
			return new Organ(this.pos, this.receiver, this.profile, this.high, this.storedSugar, liquid ? this.items : resource,
					liquid ? resource : this.fluid, this.fluidNext, this.velocity);
		}

		Organ configured(BlockPos target, ResourceLocation profile, boolean high)
		{
			return new Organ(this.pos, Optional.of(target.immutable()), profile, high, this.storedSugar, this.items, this.fluid, this.fluidNext, Optional.empty());
		}

		Organ aimed(Vec3 velocity, ResourceLocation profile)
		{
			return new Organ(this.pos, Optional.empty(), profile, false, this.storedSugar, this.items, this.fluid, this.fluidNext, Optional.of(velocity));
		}

		Organ launched(boolean liquid, Optional<TransportResource> remainder)
		{
			return new Organ(this.pos, this.receiver, this.profile, this.high, this.storedSugar, liquid ? this.items : remainder,
					liquid ? remainder : this.fluid, !liquid, this.velocity);
		}

		boolean empty()
		{
			return this.velocity.isEmpty() && this.receiver.isEmpty() && this.storedSugar == 0 && this.items.isEmpty() && this.fluid.isEmpty();
		}
	}

	private record Contents(List<Organ> organs, List<TransportCargo> cargoes, List<CargoRecovery.Entry> spleens)
	{
	}
}
