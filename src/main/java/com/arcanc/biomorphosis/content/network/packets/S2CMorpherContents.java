/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockMorpher;
import com.arcanc.biomorphosis.content.gui.morpher.client.MorpherGuiClient;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * A bounded snapshot of one nearby preview; never part of the block entity's tracking-chunk update tag.
 */
public record S2CMorpherContents(ResourceKey<Level> dimension, BlockPos position, boolean visible,
                                 List<ItemStack> items) implements IPacket
{
	public static final Type<S2CMorpherContents> TYPE = new Type<>(Database.Network.S2C_MORPHER_CONTENTS);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMorpherContents> STREAM_CODEC = StreamCodec.of((buffer, packet) ->
	{
		buffer.writeResourceLocation(packet.dimension.location());
		buffer.writeBlockPos(packet.position);
		buffer.writeBoolean(packet.visible);
		if (packet.visible)
			for (ItemStack item : packet.items)
				ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, item);
	}, buffer ->
	{
		ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, buffer.readResourceLocation());
		BlockPos position = buffer.readBlockPos();
		boolean visible = buffer.readBoolean();
		List<ItemStack> items = new ArrayList<>(visible ? MultiblockMorpher.INPUT_SLOTS : 0);
		if (visible)
			for (int slot = 0; slot < MultiblockMorpher.INPUT_SLOTS; slot++)
				items.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
		return new S2CMorpherContents(dimension, position, visible, items);
	});

	public S2CMorpherContents
	{
		if (items.size() != (visible ? MultiblockMorpher.INPUT_SLOTS : 0))
			throw new IllegalArgumentException("Unexpected morpher preview slot count");
		position = position.immutable();
		items = List.copyOf(items);
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> MorpherGuiClient.receive(this));
	}

	@Override
	public Type<S2CMorpherContents> type()
	{
		return TYPE;
	}
}
