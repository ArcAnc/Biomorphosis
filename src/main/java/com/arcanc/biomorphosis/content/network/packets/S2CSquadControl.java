/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.entity.squad.SquadFormation;
import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import com.arcanc.biomorphosis.content.gui.screen.SquadCommandScreen;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public record S2CSquadControl(boolean open, int selected, List<Slot> slots) implements IPacket
{
	public static final Type<S2CSquadControl> TYPE = new Type<>(Database.Network.S2C_SQUAD_CONTROL);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CSquadControl> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, S2CSquadControl :: open,
			ByteBufCodecs.VAR_INT, S2CSquadControl :: selected,
			Slot.STREAM_CODEC.apply(ByteBufCodecs.list(SwarmSquads.MAX_SQUADS)), S2CSquadControl :: slots,
			S2CSquadControl :: new);

	public static void send(ServerPlayer player)
	{
		send(player, true);
	}

	public static void send(ServerPlayer player, boolean open)
	{
		ServerLevel level = player.serverLevel();
		SquadOrders orders = SquadOrders.get(level);
		SwarmSquads data = SwarmSquads.get(level);
		Map<Integer, Integer> counts = data.counts(player.serverLevel(), player.getUUID());
		List<Slot> slots = IntStream.rangeClosed(1, SwarmSquads.MAX_SQUADS).
				mapToObj(slot -> new Slot(counts.getOrDefault(slot, 0), orders.current(level, player.getUUID(), slot), data.formation(player.getUUID(), slot))).
				toList();
		NetworkEngine.sendToPlayer(player, new S2CSquadControl(open, orders.selected(player), slots));
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> SquadCommandScreen.receive(this));
	}

	@Override
	public Type<S2CSquadControl> type()
	{
		return TYPE;
	}

	public record Slot(int count, SquadOrders.Kind order, SquadFormation formation)
	{
		private static final StreamCodec<RegistryFriendlyByteBuf, Slot> STREAM_CODEC = StreamCodec.of(
				(buffer, slot) ->
				{
					buffer.writeVarInt(slot.count);
					buffer.writeEnum(slot.order);
					buffer.writeEnum(slot.formation);
				},
				buffer -> new Slot(buffer.readVarInt(), buffer.readEnum(SquadOrders.Kind.class), buffer.readEnum(SquadFormation.class)));
	}
}
