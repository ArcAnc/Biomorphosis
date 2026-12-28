/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.client.VesselFlowClient;
import com.arcanc.biomorphosis.util.Database;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record S2CVesselFlow(ResourceLocation dimension, List<Appearance> palette, List<Pulse> pulses) implements IPacket
{
	public static final int MAX_PULSES = 64;
	public static final Type<S2CVesselFlow> TYPE = new Type<>(Database.Network.S2C_VESSEL_FLOW);
	public static final StreamCodec<FriendlyByteBuf, S2CVesselFlow> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CVesselFlow :: dimension,
			ByteBufCodecs.<ByteBuf, Appearance>list(MAX_PULSES).apply(Appearance.STREAM_CODEC), S2CVesselFlow :: palette,
			ByteBufCodecs.<ByteBuf, Pulse>list(MAX_PULSES).apply(Pulse.STREAM_CODEC), S2CVesselFlow :: pulses,
			S2CVesselFlow :: new);

	public S2CVesselFlow
	{
		palette = List.copyOf(palette);
		pulses = List.copyOf(pulses);
		for (S2CVesselFlow.Pulse pulse : pulses)
			if (pulse.appearance() < 0 || pulse.appearance() >= palette.size())
				throw new IllegalArgumentException("Invalid vessel flow palette index");
	}

	@Override
	public Type<S2CVesselFlow> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> VesselFlowClient.receive(this));
	}

	public record Appearance(ResourceLocation type, ResourceLocation variant)
	{
		private static final StreamCodec<ByteBuf, Appearance> STREAM_CODEC = StreamCodec.composite(
				ResourceLocation.STREAM_CODEC, Appearance :: type,
				ResourceLocation.STREAM_CODEC, Appearance :: variant,
				Appearance :: new);
	}

	public record Pulse(UUID vessel, int version, Motion motion, byte appearance)
	{
		private static final StreamCodec<ByteBuf, Pulse> STREAM_CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Pulse :: vessel,
				ByteBufCodecs.VAR_INT, Pulse :: version,
				Motion.STREAM_CODEC, Pulse :: motion,
				ByteBufCodecs.BYTE, Pulse :: appearance,
				Pulse :: new);
	}

	/** Distances are measured from the first point of the vessel path. */
	public record Motion(float from, float to, float strength, float volume)
	{
		private static final StreamCodec<ByteBuf, Motion> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.FLOAT, Motion :: from,
				ByteBufCodecs.FLOAT, Motion :: to,
				ByteBufCodecs.FLOAT, Motion :: strength,
				ByteBufCodecs.FLOAT, Motion :: volume,
				Motion :: new);
	}
}
