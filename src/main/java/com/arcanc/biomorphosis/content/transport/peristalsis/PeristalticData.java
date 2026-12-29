/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class PeristalticData extends SavedData
{
	static final int MAX_SHIPMENTS = 2048;
	private static final Factory<PeristalticData> FACTORY = new Factory<>(PeristalticData :: new, PeristalticData :: load);
	private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Shipment.CODEC.sizeLimitedListOf(MAX_SHIPMENTS).fieldOf("shipments").forGetter(Contents :: shipments),
			UUIDUtil.CODEC.sizeLimitedListOf(32768).optionalFieldOf("paused_receptors", List.of()).forGetter(Contents :: paused),
			CargoRecovery.Entry.CODEC.sizeLimitedListOf(MAX_SHIPMENTS).optionalFieldOf("spleens", List.of()).forGetter(Contents :: spleens)).
			apply(instance, Contents :: new));

	final Map<UUID, Shipment> shipments = new LinkedHashMap<>();
	final Set<UUID> pausedReceptors = new HashSet<>();
	private CompoundTag original = new CompoundTag();
	private boolean writable = true;
	final CargoRecovery spleens = new CargoRecovery(this, () -> this.writable);

	static PeristalticData get(ServerLevel level)
	{
		return level.getDataStorage().computeIfAbsent(FACTORY, Database.Transport.PERISTALTIC_DATA);
	}

	static PeristalticData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		PeristalticData data = new PeristalticData();
		try
		{
			if (tag.contains("format") && (!tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != 1))
				throw new IllegalArgumentException("Unsupported peristaltic save format");
			Contents contents = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
			for (Shipment shipment : contents.shipments)
				if (shipment.cargo().movement().isPresent() && !(shipment.cargo().movement().get() instanceof PeristalticMedium.State) ||
						shipment.awaitingReceiver() && (!shipment.reactionProduct() || shipment.cargo().returning() ||
								shipment.cargo().movement().isEmpty() || shipment.cargo().recipient().isPresent()))
					throw new IllegalArgumentException("Invalid shipment " + shipment.cargo().id());
				else if (data.shipments.putIfAbsent(shipment.cargo.id(), shipment) != null)
					throw new IllegalArgumentException("Duplicate cargo " + shipment.cargo.id());
			data.pausedReceptors.addAll(contents.paused);
			data.spleens.load(contents.spleens(), data.shipments.keySet());
			if (data.resources() > MAX_SHIPMENTS)
				throw new IllegalArgumentException("Too many peristaltic resources");
			return data;
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.error("Cannot load {}. Peristaltic transport is read-only.", Database.Transport.PERISTALTIC_DATA, exception);
			data = new PeristalticData();
			data.original = tag.copy();
			data.writable = false;
			return data;
		}
	}

	int resources()
	{
		return this.shipments.size() + this.spleens.size();
	}

	boolean writable()
	{
		return this.writable;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		if (!this.writable)
			return this.original.copy();
		CompoundTag encoded = (CompoundTag)CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
				new Contents(List.copyOf(this.shipments.values()), List.copyOf(this.pausedReceptors), this.spleens.save())).getOrThrow();
		encoded.putInt("format", 1);
		return encoded;
	}

	/** Heat is evaluated lazily. Repeated samples in a tick contribute only the strongest source. */
	record Heat(double stored, long tick, double rate)
	{
		static final Heat COLD = new Heat(0, -1, 0);
		static final double REQUIRED = 12;
		private static final double COOLING = 0.25;
		private static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.doubleRange(0, REQUIRED).fieldOf("stored").forGetter(Heat :: stored),
				Codec.LONG.fieldOf("tick").forGetter(Heat :: tick),
				Codec.doubleRange(0, 64).fieldOf("rate").forGetter(Heat :: rate)).
				apply(instance, Heat :: new));

		double remaining(long now)
		{
			return Math.max(0, this.stored - COOLING * Math.max(0L, now - this.tick));
		}

		Heat expose(long now, double power)
		{
			if (now == this.tick && power <= this.rate)
				return this;
			double previous = now == this.tick ? this.stored - this.rate : remaining(now - 1);
			return new Heat(Math.min(REQUIRED, previous + power), now, power);
		}
	}

	record Shipment(Optional<UUID> receptor, TransportCargo cargo, long expires,
					boolean reactionProduct, boolean awaitingReceiver, Heat heat)
	{
		private static final Codec<Shipment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.optionalFieldOf("receptor").forGetter(Shipment :: receptor),
				TransportCargo.CODEC.fieldOf("cargo").forGetter(Shipment :: cargo),
				Codec.LONG.optionalFieldOf("expires", 0L).forGetter(Shipment :: expires),
				Codec.BOOL.optionalFieldOf("reaction_product", false).forGetter(Shipment :: reactionProduct),
				Codec.BOOL.optionalFieldOf("awaiting_receiver", false).forGetter(Shipment :: awaitingReceiver),
				Heat.CODEC.optionalFieldOf("heat", Heat.COLD).forGetter(Shipment :: heat)).
				apply(instance, Shipment :: new));

		Shipment(Optional<UUID> receptor, TransportCargo cargo, long expires)
		{
			this(receptor, cargo, expires, false, false, Heat.COLD);
		}

		Shipment withHeat(Heat heat)
		{
			return new Shipment(this.receptor, this.cargo, this.expires,
					this.reactionProduct, this.awaitingReceiver, heat);
		}

		Shipment withCargo(TransportCargo cargo)
		{
			return new Shipment(this.receptor, cargo, this.expires, this.reactionProduct,
					this.awaitingReceiver && cargo.recipient().isEmpty() && !cargo.returning(),
					this.heat == Heat.COLD || this.cargo.resource() == cargo.resource() ||
							this.cargo.resource().sameVariant(cargo.resource()) ? this.heat : Heat.COLD);
		}

		Shipment resolvedReceiver()
		{
			return new Shipment(this.receptor, this.cargo, this.expires,
					this.reactionProduct, false, this.heat);
		}
	}

	private record Contents(List<Shipment> shipments, List<UUID> paused, List<CargoRecovery.Entry> spleens)
	{
	}
}
