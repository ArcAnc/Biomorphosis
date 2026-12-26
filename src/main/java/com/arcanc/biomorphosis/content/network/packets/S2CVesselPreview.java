/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.client.VesselToolClient;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BioCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

public record S2CVesselPreview(ResourceLocation dimension, List<Vec3> points, double radius,
							   List<Vec3> waypoints, Optional<Vec3> blocked) implements IPacket
{
	public static final Type<S2CVesselPreview> TYPE = new Type<>(Database.Network.S2C_VESSEL_PREVIEW);
	public static final StreamCodec<FriendlyByteBuf, S2CVesselPreview> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CVesselPreview :: dimension,
			ByteBufCodecs.<ByteBuf, Vec3>list(VesselPath.MAX_POINTS).apply(BioCodecs.VEC_3_STREAM_CODEC), S2CVesselPreview :: points,
			ByteBufCodecs.DOUBLE, S2CVesselPreview :: radius,
			ByteBufCodecs.<ByteBuf, Vec3>list(VesselObject.MAX_ANCHORS).apply(BioCodecs.VEC_3_STREAM_CODEC), S2CVesselPreview :: waypoints,
			ByteBufCodecs.optional(BioCodecs.VEC_3_STREAM_CODEC), S2CVesselPreview :: blocked,
			S2CVesselPreview :: new);

	public boolean live()
	{
		return !this.waypoints.isEmpty();
	}

	@Override
	public Type<S2CVesselPreview> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> VesselToolClient.receive(this));
	}
}
