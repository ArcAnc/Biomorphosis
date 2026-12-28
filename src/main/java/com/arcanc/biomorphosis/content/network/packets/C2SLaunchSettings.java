/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.ballistic.LaunchSettings;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SLaunchSettings(ResourceLocation dimension, BlockPos launcher, int items, int fluid, double mass) implements IPacket
{
	public static final Type<C2SLaunchSettings> TYPE = new Type<>(Database.Network.C2S_LAUNCH_SETTINGS);
	public static final StreamCodec<FriendlyByteBuf, C2SLaunchSettings> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SLaunchSettings :: dimension,
			BlockPos.STREAM_CODEC, C2SLaunchSettings :: launcher,
			ByteBufCodecs.VAR_INT, C2SLaunchSettings :: items,
			ByteBufCodecs.VAR_INT, C2SLaunchSettings :: fluid,
			ByteBufCodecs.DOUBLE, C2SLaunchSettings :: mass,
			C2SLaunchSettings :: new);

	@Override
	public Type<C2SLaunchSettings> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player)
				player.displayClientMessage(BioBallisticOrganBlock.message(apply(player) ? "limits_saved" : "limits_failed"), true);
		});
	}

	public boolean apply(ServerPlayer player)
	{
		return LaunchSettings.valid(this.items, this.fluid, this.mass) && player.getMainHandItem().isEmpty() &&
				new C2SLaunchPreview(this.dimension, this.launcher).accessible(player) &&
				BallisticNetwork.get(player.serverLevel()).settings(this.launcher, new LaunchSettings(this.items, this.fluid, this.mass));
	}
}
