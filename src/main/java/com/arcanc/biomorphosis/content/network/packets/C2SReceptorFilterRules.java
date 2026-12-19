/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterMenu;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SReceptorFilterRules(int menuId, ReceptorFilterRules rules) implements IPacket
{
	public static final Type<C2SReceptorFilterRules> TYPE = new Type<>(Database.Network.C2S_RECEPTOR_FILTER_RULES);
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SReceptorFilterRules> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, C2SReceptorFilterRules :: menuId,
			ReceptorFilterRules.STREAM_CODEC, C2SReceptorFilterRules :: rules,
			C2SReceptorFilterRules :: new);

	@Override
	public Type<C2SReceptorFilterRules> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof ReceptorFilterMenu menu &&
					menu.containerId == this.menuId)
				menu.updateRules(player, this.rules);
		});
	}
}
