/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorConfiguration;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTool;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record C2SReceptorEdit(ResourceLocation dimension, UUID id, long revision, ReceptorConfiguration configuration,
							 int sampleSlot, boolean refresh) implements IPacket
{
	public static final Type<C2SReceptorEdit> TYPE = new Type<>(Database.Network.C2S_RECEPTOR_EDIT);
	private static final Codec<C2SReceptorEdit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("dimension").forGetter(C2SReceptorEdit :: dimension),
			UUIDUtil.CODEC.fieldOf("id").forGetter(C2SReceptorEdit :: id),
			Codec.LONG.fieldOf("revision").forGetter(C2SReceptorEdit :: revision),
			ReceptorConfiguration.CODEC.fieldOf("configuration").forGetter(C2SReceptorEdit :: configuration),
			Codec.intRange(ReceptorTool.KEEP_SAMPLE, Inventory.INVENTORY_SIZE - 1).
					optionalFieldOf("sample_slot", ReceptorTool.KEEP_SAMPLE).forGetter(C2SReceptorEdit :: sampleSlot),
			Codec.BOOL.optionalFieldOf("refresh", false).forGetter(C2SReceptorEdit :: refresh)).
			apply(instance, C2SReceptorEdit :: new));
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SReceptorEdit> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

	@Override
	public Type<C2SReceptorEdit> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player)
				ReceptorTool.edit(player, this.dimension, this.id, this.revision, this.configuration, this.sampleSlot, this.refresh);
		});
	}
}
