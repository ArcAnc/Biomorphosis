/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.WeakHashMap;

public record C2SLaunchPreview(ResourceLocation dimension, BlockPos launcher) implements IPacket
{
	public static final Type<C2SLaunchPreview> TYPE = new Type<>(Database.Network.C2S_LAUNCH_PREVIEW);
	public static final StreamCodec<FriendlyByteBuf, C2SLaunchPreview> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SLaunchPreview :: dimension,
			BlockPos.STREAM_CODEC, C2SLaunchPreview :: launcher,
			C2SLaunchPreview :: new);
	private static final Map<ServerPlayer, Integer> LAST_REQUEST = new WeakHashMap<>();

	@Override
	public Type<C2SLaunchPreview> type()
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
			int now = player.tickCount;
			if (now - LAST_REQUEST.getOrDefault(player, now - 10) < 10)
				return;
			LAST_REQUEST.put(player, now);
			if (!accessible(player))
				return;
			BallisticNetwork network = BallisticNetwork.get(player.serverLevel());
			NetworkEngine.sendToPlayer(player, new S2CBallisticAim(this.dimension, this.launcher, Vec3.ZERO,
					network.phase(this.launcher), network.snapshot(this.launcher), S2CBallisticAim.Mode.REFRESH));
		});
	}

	boolean accessible(ServerPlayer player)
	{
		ServerLevel level = player.serverLevel();
		return this.dimension.equals(level.dimension().location()) && player.isAlive() && !player.isSpectator() &&
				player.canInteractWithBlock(this.launcher, 0) && level.hasChunkAt(this.launcher) && level.mayInteract(player, this.launcher) &&
				BallisticNetwork.get(level).live(this.launcher, true) &&
				player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit &&
				hit.getType() == HitResult.Type.BLOCK && this.launcher.equals(hit.getBlockPos()) &&
				player.mayUseItemAt(this.launcher, hit.getDirection(), player.getMainHandItem());
	}
}
