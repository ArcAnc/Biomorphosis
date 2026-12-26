/**
 * @author ArcAnc
 * Created at: 21.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.client.VesselFlowClient;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record S2CVesselContents(ResourceLocation dimension, UUID vessel, List<Entry> entries, int omittedShipments,
								 List<Condition> conditions) implements IPacket
{
	public static final int MAX_ENTRIES = 8;
	public static final Type<S2CVesselContents> TYPE = new Type<>(Database.Network.S2C_VESSEL_CONTENTS);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CVesselContents> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CVesselContents :: dimension,
			UUIDUtil.STREAM_CODEC, S2CVesselContents :: vessel,
			Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)), S2CVesselContents :: entries,
			ByteBufCodecs.VAR_INT, S2CVesselContents :: omittedShipments,
			ByteBufCodecs.VAR_INT.map(index -> Condition.values()[index], Condition :: ordinal).
					apply(ByteBufCodecs.list(Condition.values().length)), S2CVesselContents :: conditions,
			S2CVesselContents :: new);

	public S2CVesselContents
	{
		entries = List.copyOf(entries);
		conditions = List.copyOf(conditions);
	}

	public enum Condition
	{
		HEATED, CHILLED, WET, STIMULATED, SLOWED
	}

	@Override
	public Type<S2CVesselContents> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> VesselFlowClient.receive(this));
	}

	public record Progress(ResourceLocation reaction, int percent)
	{
		private static final StreamCodec<RegistryFriendlyByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
				ResourceLocation.STREAM_CODEC, Progress :: reaction,
				ByteBufCodecs.VAR_INT, Progress :: percent,
				Progress :: new);
	}

	public record Entry(Component name, long amount, boolean fluid, Optional<Progress> progress)
	{
		public Entry(Component name, long amount, boolean fluid)
		{
			this(name, amount, fluid, Optional.empty());
		}

		private static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
				ComponentSerialization.STREAM_CODEC, Entry :: name,
				ByteBufCodecs.VAR_LONG, Entry :: amount,
				ByteBufCodecs.BOOL, Entry :: fluid,
				Progress.STREAM_CODEC.apply(ByteBufCodecs :: optional), Entry :: progress,
				Entry :: new);
	}
}
