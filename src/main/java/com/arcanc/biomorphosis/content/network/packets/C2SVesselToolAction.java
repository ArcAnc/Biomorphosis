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
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SVesselToolAction(byte action) implements IPacket
{
	public static final Type<C2SVesselToolAction> TYPE = new Type<>(Database.Network.C2S_VESSEL_TOOL_ACTION);
	public static final StreamCodec<ByteBuf, C2SVesselToolAction> STREAM_CODEC = ByteBufCodecs.BYTE.map(C2SVesselToolAction :: new, C2SVesselToolAction :: action);

	@Override
	public Type<C2SVesselToolAction> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player)
				VesselTool.handle(player, this.action);
		});
	}
}
