/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.util.Database;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record C2SWorldObjectAction(ResourceLocation dimension, UUID id, long revision, WorldObject.Action action) implements IPacket
{
	private static final WorldObject.Action[] ACTIONS = WorldObject.Action.values();
	private static final StreamCodec<ByteBuf, WorldObject.Action> ACTION_CODEC = ByteBufCodecs.BYTE.map(value ->
	{
		if (value < 0 || value >= ACTIONS.length)
			throw new DecoderException("Invalid world object action " + value);
		return ACTIONS[value];
	}, action -> (byte)action.ordinal());

	public static final Type<C2SWorldObjectAction> TYPE = new Type<>(Database.Network.C2S_WORLD_OBJECT_ACTION);
	public static final StreamCodec<FriendlyByteBuf, C2SWorldObjectAction> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SWorldObjectAction :: dimension,
			UUIDUtil.STREAM_CODEC, C2SWorldObjectAction :: id,
			ByteBufCodecs.VAR_LONG, C2SWorldObjectAction :: revision,
			ACTION_CODEC, C2SWorldObjectAction :: action,
			C2SWorldObjectAction :: new);

	@Override
	public Type<C2SWorldObjectAction> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player && this.revision > 0 &&
					player.serverLevel().dimension().location().equals(this.dimension))
				WorldObjectManager.get(player.serverLevel()).interact(player, this.id, this.revision, this.action);
		});
	}
}
