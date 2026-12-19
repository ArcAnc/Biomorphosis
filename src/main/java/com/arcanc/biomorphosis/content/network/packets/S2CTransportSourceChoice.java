/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.client.VesselToolClient;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CTransportSourceChoice(GlobalPos source, Direction face) implements IPacket
{
	public static final Type<S2CTransportSourceChoice> TYPE = new Type<>(Database.Network.S2C_TRANSPORT_SOURCE_CHOICE);
	public static final StreamCodec<FriendlyByteBuf, S2CTransportSourceChoice> STREAM_CODEC = StreamCodec.composite(
			GlobalPos.STREAM_CODEC, S2CTransportSourceChoice :: source,
			Direction.STREAM_CODEC, S2CTransportSourceChoice :: face,
			S2CTransportSourceChoice :: new);

	@Override
	public Type<S2CTransportSourceChoice> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> VesselToolClient.chooseTransportSource(this));
	}
}
