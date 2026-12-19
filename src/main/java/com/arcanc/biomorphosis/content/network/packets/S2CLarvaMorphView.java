/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.gui.larva.client.LarvaMorphGui;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record S2CLarvaMorphView(int entityId, UUID larva, boolean open, int page, int pages, State state,
							   boolean refundable, Optional<RecipeView> recipe, BlockPos exit, boolean clearance) implements IPacket
{
	public static final Type<S2CLarvaMorphView> TYPE = new Type<>(Database.Network.S2C_LARVA_MORPH_VIEW);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CLarvaMorphView> STREAM_CODEC = StreamCodec.of(
			(buffer, packet) ->
			{
				buffer.writeVarInt(packet.entityId);
				UUIDUtil.STREAM_CODEC.encode(buffer, packet.larva);
				buffer.writeBoolean(packet.open);
				buffer.writeVarInt(packet.page);
				buffer.writeVarInt(packet.pages);
				buffer.writeEnum(packet.state);
				buffer.writeBoolean(packet.refundable);
				ByteBufCodecs.optional(RecipeView.STREAM_CODEC).encode(buffer, packet.recipe);
				buffer.writeBlockPos(packet.exit);
				buffer.writeBoolean(packet.clearance);
			},
			buffer -> new S2CLarvaMorphView(buffer.readVarInt(), UUIDUtil.STREAM_CODEC.decode(buffer), buffer.readBoolean(),
					buffer.readVarInt(), buffer.readVarInt(), buffer.readEnum(State.class), buffer.readBoolean(),
					ByteBufCodecs.optional(RecipeView.STREAM_CODEC).decode(buffer), buffer.readBlockPos(), buffer.readBoolean()));

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> LarvaMorphGui.receive(this));
	}

	@Override
	public Type<S2CLarvaMorphView> type()
	{
		return TYPE;
	}

	public enum State
	{
		BROWSING,
		READY,
		LOCKED,
		MORPHING,
		BLOCKED,
		CONTROL_FULL
	}

	public record RecipeView(ResourceLocation id, EntityType<?> result, int seconds, List<Cost> costs)
	{
		public static final int COSTS_PER_PAGE = 12;
		private static final StreamCodec<RegistryFriendlyByteBuf, RecipeView> STREAM_CODEC = StreamCodec.composite(
				ResourceLocation.STREAM_CODEC, RecipeView :: id,
				ByteBufCodecs.registry(Registries.ENTITY_TYPE), RecipeView :: result,
				ByteBufCodecs.VAR_INT, RecipeView :: seconds,
				Cost.STREAM_CODEC.apply(ByteBufCodecs.list(COSTS_PER_PAGE)), RecipeView :: costs,
				RecipeView :: new);
	}

	public record Cost(int amount, int deposited, List<ItemStack> examples, int alternativeCount)
	{
		public static final int MAX_EXAMPLES = 8;
		private static final StreamCodec<RegistryFriendlyByteBuf, Cost> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Cost :: amount,
				ByteBufCodecs.VAR_INT, Cost :: deposited,
				ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_EXAMPLES)), Cost :: examples,
				ByteBufCodecs.VAR_INT, Cost :: alternativeCount,
				Cost :: new);
	}
}
