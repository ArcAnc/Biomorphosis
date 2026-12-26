/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.transport.vessel.client.VesselWallScreen;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record S2CVesselWall(ResourceLocation dimension, UUID id, long revision, double distance, VesselWall wall,
							List<ResourceLocation> groups) implements IPacket
{
	public static final Type<S2CVesselWall> TYPE = new Type<>(Database.Network.S2C_VESSEL_WALL);
	public static final StreamCodec<FriendlyByteBuf, S2CVesselWall> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CVesselWall :: dimension,
			UUIDUtil.STREAM_CODEC, S2CVesselWall :: id,
			ByteBufCodecs.VAR_LONG, S2CVesselWall :: revision,
			ByteBufCodecs.DOUBLE, S2CVesselWall :: distance,
			ByteBufCodecs.fromCodec(VesselWall.CODEC), S2CVesselWall :: wall,
			ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(VesselWall.MAX_GROUPS)), S2CVesselWall :: groups,
			S2CVesselWall :: new);

	@Override
	public Type<S2CVesselWall> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> VesselWallScreen.open(this));
	}
}
