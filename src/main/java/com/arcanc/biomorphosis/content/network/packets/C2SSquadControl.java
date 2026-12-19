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
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

public record C2SSquadControl(int slot, Optional<SquadOrders.Kind> order, Optional<SquadFormation> formation) implements IPacket
{
	public static final Type<C2SSquadControl> TYPE = new Type<>(Database.Network.C2S_SQUAD_CONTROL);
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SSquadControl> STREAM_CODEC = StreamCodec.of(
			(buffer, packet) ->
			{
				buffer.writeVarInt(packet.slot);
				buffer.writeBoolean(packet.order.isPresent());
				packet.order.ifPresent(buffer :: writeEnum);
				buffer.writeBoolean(packet.formation.isPresent());
				packet.formation.ifPresent(buffer :: writeEnum);
			},
			buffer -> new C2SSquadControl(buffer.readVarInt(),
					buffer.readBoolean() ? Optional.of(buffer.readEnum(SquadOrders.Kind.class)) : Optional.empty(),
					buffer.readBoolean() ? Optional.of(buffer.readEnum(SquadFormation.class)) : Optional.empty()));

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (!(context.player() instanceof ServerPlayer player) || !SquadOrders.holdingTool(player) ||
					this.slot < 1 || this.slot > SwarmSquads.MAX_SQUADS || this.order.isPresent() && this.formation.isPresent())
				return;

			SquadOrders orders = SquadOrders.get(player.serverLevel());
			if (this.order.isPresent())
			{
				if (orders.selected(player) == this.slot)
					orders.issue(player, this.order.get());
			}
			else if (this.formation.isPresent())
			{
				if (orders.selected(player) != this.slot)
					return;
				SwarmSquads.get(player.serverLevel()).setFormation(player.getUUID(), this.slot, this.formation.get());
				S2CSquadControl.send(player, false);
			}
			else
			{
				SwarmSquads.get(player.serverLevel()).create(player.getUUID(), this.slot);
				orders.select(player, this.slot);
				S2CSquadControl.send(player, false);
			}
		});
	}

	@Override
	public Type<C2SSquadControl> type()
	{
		return TYPE;
	}
}
