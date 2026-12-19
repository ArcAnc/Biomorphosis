/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectClient;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;
import java.util.UUID;

public record S2CWorldObject(ResourceLocation dimension, UUID id, Optional<WorldObjectSnapshot> snapshot) implements IPacket
{
	public static final Type<S2CWorldObject> TYPE = new Type<>(Database.Network.S2C_WORLD_OBJECT);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CWorldObject> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CWorldObject :: dimension,
			UUIDUtil.STREAM_CODEC, S2CWorldObject :: id,
			ByteBufCodecs.optional(WorldObjectSnapshot.STREAM_CODEC), S2CWorldObject :: snapshot,
			S2CWorldObject :: new);

	@Override
	public Type<S2CWorldObject> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> WorldObjectClient.receive(this.dimension, this.id, this.snapshot));
	}
}
