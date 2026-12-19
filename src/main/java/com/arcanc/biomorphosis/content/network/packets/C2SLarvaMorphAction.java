/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;
import java.util.UUID;

public record C2SLarvaMorphAction(UUID larva, int page, Action action, Optional<ResourceLocation> recipe) implements IPacket
{
	public static final Type<C2SLarvaMorphAction> TYPE = new Type<>(Database.Network.C2S_LARVA_MORPH_ACTION);
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SLarvaMorphAction> STREAM_CODEC = StreamCodec.of(
			(buffer, packet) ->
			{
				UUIDUtil.STREAM_CODEC.encode(buffer, packet.larva);
				buffer.writeVarInt(packet.page);
				buffer.writeEnum(packet.action);
				ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).encode(buffer, packet.recipe);
			},
			buffer -> new C2SLarvaMorphAction(UUIDUtil.STREAM_CODEC.decode(buffer), buffer.readVarInt(),
					buffer.readEnum(Action.class), ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).decode(buffer)));

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player && player.serverLevel().getEntity(this.larva) instanceof Larva target)
				target.handleMorphGuiAction(player, this);
		});
	}

	@Override
	public Type<C2SLarvaMorphAction> type()
	{
		return TYPE;
	}

	public enum Action
	{
		VIEW,
		START,
		REFUND
	}
}
