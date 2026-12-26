/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.ballistic.client.BallisticFlightRenderer;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BioCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Vector3f;

import java.util.List;

public record S2CBallisticFlight(ResourceLocation dimension, List<Segment> segments) implements IPacket
{
	public static final Type<S2CBallisticFlight> TYPE = new Type<>(Database.Network.S2C_BALLISTIC_FLIGHT);
	public static final StreamCodec<FriendlyByteBuf, S2CBallisticFlight> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CBallisticFlight :: dimension,
			ByteBufCodecs.<ByteBuf, Segment>list(BallisticNetwork.MAX_FLIGHTS).apply(Segment.STREAM_CODEC), S2CBallisticFlight :: segments,
			S2CBallisticFlight :: new);

	@Override
	public Type<S2CBallisticFlight> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> BallisticFlightRenderer.receive(this));
	}

	public record Segment(Vec3 start, Vector3f delta, int age)
	{
		private static final StreamCodec<ByteBuf, Segment> STREAM_CODEC = StreamCodec.composite(
				BioCodecs.VEC_3_STREAM_CODEC, Segment :: start,
				ByteBufCodecs.VECTOR3F, Segment :: delta,
				ByteBufCodecs.VAR_INT, Segment :: age,
				Segment :: new);
	}
}
