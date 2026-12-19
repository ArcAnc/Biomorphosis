/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class PeristalticData extends SavedData
{
	static final int MAX_ORDERS = 256;
	static final int MAX_SHIPMENTS = 2048;
	private static final Factory<PeristalticData> FACTORY = new Factory<>(PeristalticData :: new, PeristalticData :: load);
	private static final Codec<BlockTransportEndpoint> ENDPOINT = TransportEndpoint.CODEC.comapFlatMap(endpoint ->
			endpoint instanceof BlockTransportEndpoint block ? DataResult.success(block) :
					DataResult.error(() -> "This peristaltic controller requires a block face"), endpoint -> endpoint);
	private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Order.CODEC.sizeLimitedListOf(MAX_ORDERS).fieldOf("orders").forGetter(Contents :: orders),
			Shipment.CODEC.sizeLimitedListOf(MAX_SHIPMENTS).fieldOf("shipments").forGetter(Contents :: shipments),
			UUIDUtil.CODEC.sizeLimitedListOf(32768).optionalFieldOf("paused_receptors", List.of()).forGetter(Contents :: paused)).
			apply(instance, Contents :: new));

	final Map<UUID, Order> orders = new LinkedHashMap<>();
	final Map<UUID, Shipment> shipments = new LinkedHashMap<>();
	final Set<UUID> pausedReceptors = new HashSet<>();
	private boolean writable = true;

	static PeristalticData get(ServerLevel level)
	{
		return level.getDataStorage().computeIfAbsent(FACTORY, Database.Transport.PERISTALTIC_DATA);
	}

	private static PeristalticData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		PeristalticData data = new PeristalticData();
		try
		{
			Contents contents = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
			for (Order order : contents.orders)
				if (data.orders.putIfAbsent(order.id, order) != null)
					throw new IllegalArgumentException("Duplicate peristaltic order " + order.id);
			for (Shipment shipment : contents.shipments)
				if (data.shipments.putIfAbsent(shipment.cargo.id(), shipment) != null)
					throw new IllegalArgumentException("Duplicate cargo " + shipment.cargo.id());
			data.pausedReceptors.addAll(contents.paused);
			return data;
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.error("Cannot load {}. Peristaltic transport is read-only.", Database.Transport.PERISTALTIC_DATA, exception);
			data.writable = false;
			return data;
		}
	}

	boolean writable()
	{
		return this.writable;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		return (CompoundTag)CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
				new Contents(List.copyOf(this.orders.values()), List.copyOf(this.shipments.values()), List.copyOf(this.pausedReceptors))).getOrThrow();
	}

	record Order(UUID id, UUID owner, BlockTransportEndpoint source, BlockTransportEndpoint destination, ResourcePredicate predicate,
				 int amount, int interval, int priority, boolean paused)
	{
		private static final Codec<Order> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Order :: id),
				UUIDUtil.CODEC.fieldOf("owner").forGetter(Order :: owner),
				ENDPOINT.fieldOf("source").forGetter(Order :: source),
				ENDPOINT.fieldOf("destination").forGetter(Order :: destination),
				ResourcePredicate.CODEC.fieldOf("predicate").forGetter(Order :: predicate),
				Codec.intRange(1, 64000).fieldOf("amount").forGetter(Order :: amount),
				Codec.intRange(1, 1200).fieldOf("interval").forGetter(Order :: interval),
				Codec.intRange(-1000, 1000).fieldOf("priority").forGetter(Order :: priority),
				Codec.BOOL.optionalFieldOf("paused", false).forGetter(Order :: paused)).
				apply(instance, Order :: new));

		Order pause()
		{
			return new Order(this.id, this.owner, this.source, this.destination, this.predicate, this.amount,
					this.interval, this.priority, true);
		}
	}

	record Shipment(UUID order, TransportCargo cargo, double reservedVolume, boolean automatic, Vec3 preferred, long expires,
					boolean reactionProduct, boolean awaitingReceiver)
	{
		private static final Codec<Shipment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("order").forGetter(Shipment :: order),
				TransportCargo.CODEC.fieldOf("cargo").forGetter(Shipment :: cargo),
				Codec.doubleRange(0, 1e16).fieldOf("reserved_volume").forGetter(Shipment :: reservedVolume),
				Codec.BOOL.optionalFieldOf("automatic", false).forGetter(Shipment :: automatic),
				Vec3.CODEC.optionalFieldOf("preferred", Vec3.ZERO).forGetter(Shipment :: preferred),
				Codec.LONG.optionalFieldOf("expires", 0L).forGetter(Shipment :: expires),
				Codec.BOOL.optionalFieldOf("reaction_product", false).forGetter(Shipment :: reactionProduct),
				Codec.BOOL.optionalFieldOf("awaiting_receiver", false).forGetter(Shipment :: awaitingReceiver)).
				apply(instance, Shipment :: new));

		Shipment(UUID order, TransportCargo cargo, double reservedVolume, boolean automatic, Vec3 preferred, long expires)
		{
			this(order, cargo, reservedVolume, automatic, preferred, expires, false, false);
		}

		Shipment withCargo(TransportCargo cargo, double volume)
		{
			return new Shipment(this.order, cargo, volume, this.automatic, this.preferred, this.expires, this.reactionProduct,
					this.awaitingReceiver && cargo.recipient().isEmpty() && !cargo.returning());
		}

		Shipment resolvedReceiver()
		{
			return new Shipment(this.order, this.cargo, this.reservedVolume, this.automatic, this.preferred, this.expires,
					this.reactionProduct, false);
		}
	}

	private record Contents(List<Order> orders, List<Shipment> shipments, List<UUID> paused)
	{
	}
}
