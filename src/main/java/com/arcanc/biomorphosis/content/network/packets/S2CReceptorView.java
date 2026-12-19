/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorConfiguration;
import com.arcanc.biomorphosis.content.transport.receptor.client.ReceptorScreen;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record S2CReceptorView(ResourceLocation dimension, UUID id, long revision, ReceptorConfiguration configuration,
							 Optional<UUID> network, boolean powered, boolean paused, List<BlockTransportEndpoint> endpoints) implements IPacket
{
	public static final Type<S2CReceptorView> TYPE = new Type<>(Database.Network.S2C_RECEPTOR_VIEW);
	private static final Codec<BlockTransportEndpoint> ENDPOINT = TransportEndpoint.CODEC.comapFlatMap(endpoint ->
			endpoint instanceof BlockTransportEndpoint block ? DataResult.success(block) :
					DataResult.error(() -> "Invalid receptor terminal"), endpoint -> endpoint);
	private static final Codec<S2CReceptorView> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("dimension").forGetter(S2CReceptorView :: dimension),
			UUIDUtil.CODEC.fieldOf("id").forGetter(S2CReceptorView :: id),
			Codec.LONG.fieldOf("revision").forGetter(S2CReceptorView :: revision),
			ReceptorConfiguration.CODEC.fieldOf("configuration").forGetter(S2CReceptorView :: configuration),
			UUIDUtil.CODEC.optionalFieldOf("network").forGetter(S2CReceptorView :: network),
			Codec.BOOL.fieldOf("powered").forGetter(S2CReceptorView :: powered),
			Codec.BOOL.fieldOf("paused").forGetter(S2CReceptorView :: paused),
			ENDPOINT.sizeLimitedListOf(64).fieldOf("endpoints").forGetter(S2CReceptorView :: endpoints)).
			apply(instance, S2CReceptorView :: new));
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CReceptorView> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

	@Override
	public Type<S2CReceptorView> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> ReceptorScreen.open(this));
	}
}
