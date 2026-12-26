/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.peristalsis.ReceptorStatus;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.client.ReceptorInspection;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record S2CReceptorStatus(ResourceLocation dimension, UUID id, long revision, ReceptorStatus status,
								int active, int limit, int amount, int interval, int target, int stored, int incoming,
								ReceptorSettings.Direction direction, boolean deny, List<Face> sources,
								Optional<Face> destination, List<Leg> route) implements IPacket
{
	public record Face(BlockPos pos, Direction side)
	{
		private static final StreamCodec<FriendlyByteBuf, Face> CODEC = StreamCodec.ofMember(Face :: write,
				buffer -> new Face(buffer.readBlockPos(), buffer.readEnum(Direction.class)));

		public static Face of(BlockTransportEndpoint endpoint)
		{
			return new Face(endpoint.block().pos(), endpoint.side());
		}

		private void write(FriendlyByteBuf buffer)
		{
			buffer.writeBlockPos(this.pos);
			buffer.writeEnum(this.side);
		}
	}

	private static final StreamCodec<FriendlyByteBuf, List<Face>> SOURCES = Face.CODEC.apply(ByteBufCodecs.list(ReceptorSettings.MAX_SOURCES));

	public static final Type<S2CReceptorStatus> TYPE = new Type<>(Database.Network.S2C_RECEPTOR_STATUS);
	public static final StreamCodec<FriendlyByteBuf, S2CReceptorStatus> STREAM_CODEC = StreamCodec.ofMember(
			S2CReceptorStatus :: write, S2CReceptorStatus :: read);

	private void write(FriendlyByteBuf buffer)
	{
		buffer.writeResourceLocation(this.dimension);
		buffer.writeUUID(this.id);
		buffer.writeVarLong(this.revision);
		buffer.writeEnum(this.status);
		buffer.writeVarInt(this.active);
		buffer.writeVarInt(this.limit);
		buffer.writeVarInt(this.amount);
		buffer.writeVarInt(this.interval);
		buffer.writeVarInt(this.target);
		buffer.writeVarInt(this.stored);
		buffer.writeVarInt(this.incoming);
		buffer.writeEnum(this.direction);
		buffer.writeBoolean(this.deny);
		SOURCES.encode(buffer, this.sources);
		buffer.writeOptional(this.destination, Face.CODEC);
		Leg.ROUTE_CODEC.encode(buffer, this.route);
	}

	private static S2CReceptorStatus read(FriendlyByteBuf buffer)
	{
		return new S2CReceptorStatus(buffer.readResourceLocation(), buffer.readUUID(), buffer.readVarLong(),
				buffer.readEnum(ReceptorStatus.class), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
				buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
				buffer.readEnum(ReceptorSettings.Direction.class), buffer.readBoolean(),
				SOURCES.decode(buffer), buffer.readOptional(Face.CODEC), Leg.ROUTE_CODEC.decode(buffer));
	}

	@Override
	public Type<S2CReceptorStatus> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> ReceptorInspection.receive(this));
	}
}
