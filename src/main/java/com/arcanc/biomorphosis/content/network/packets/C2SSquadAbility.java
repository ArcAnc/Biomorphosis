/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SSquadAbility(int slot) implements IPacket
{
	public static final Type<C2SSquadAbility> TYPE = new Type<>(Database.Network.C2S_SQUAD_ABILITY);
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SSquadAbility> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, C2SSquadAbility :: slot, C2SSquadAbility :: new);

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player && this.slot >= 1 && this.slot <= SwarmSquads.MAX_SQUADS)
				SquadOrders.get(player.serverLevel()).activateAbilities(player, this.slot);
		});
	}

	@Override
	public Type<C2SSquadAbility> type()
	{
		return TYPE;
	}
}
