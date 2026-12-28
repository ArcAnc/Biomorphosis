/**
 * @author ArcAnc
 * Created at: 21.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectRaycast;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record C2SInspectTransport(ResourceLocation dimension, UUID object) implements IPacket
{
	public static final Type<C2SInspectTransport> TYPE = new Type<>(Database.Network.C2S_INSPECT_TRANSPORT);
	public static final StreamCodec<FriendlyByteBuf, C2SInspectTransport> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SInspectTransport :: dimension,
			UUIDUtil.STREAM_CODEC, C2SInspectTransport :: object,
			C2SInspectTransport :: new);

	@Override
	public Type<C2SInspectTransport> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (!(context.player() instanceof ServerPlayer player))
				return;
			ServerLevel level = player.serverLevel();
			if (!this.dimension.equals(level.dimension().location()))
				return;
			WorldObjectRaycast.Hit hit = WorldObjectManager.get(level).inspectHit(player, this.object).orElse(null);
			if (hit == null)
				return;
			WorldObjectSnapshot snapshot = hit.snapshot();
			if (snapshot.object() instanceof VesselObject vessel)
				NetworkEngine.sendToPlayer(player, PeristalticNetwork.get(level).contents(vessel, hit.position()));
			else if (snapshot.object() instanceof ReceptorObject receptor && receptor.permitted(player))
				NetworkEngine.sendToPlayer(player, PeristalticNetwork.get(level).inspect(receptor, snapshot.revision()));
		});
	}
}
