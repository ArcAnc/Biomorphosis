/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2STransportSourceChoice(GlobalPos source, Direction face, boolean fluid) implements IPacket
{
	public static final Type<C2STransportSourceChoice> TYPE = new Type<>(Database.Network.C2S_TRANSPORT_SOURCE_CHOICE);
	public static final StreamCodec<FriendlyByteBuf, C2STransportSourceChoice> STREAM_CODEC = StreamCodec.composite(
			GlobalPos.STREAM_CODEC, C2STransportSourceChoice :: source,
			Direction.STREAM_CODEC, C2STransportSourceChoice :: face,
			ByteBufCodecs.BOOL, C2STransportSourceChoice :: fluid,
			C2STransportSourceChoice :: new);

	@Override
	public Type<C2STransportSourceChoice> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player)
				VesselTool.chooseTransportSource(player, this.source, this.face, this.fluid);
		});
	}
}
