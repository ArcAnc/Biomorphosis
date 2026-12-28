/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BioCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SBallisticAim(ResourceLocation dimension, BlockPos launcher, Vec3 velocity) implements IPacket
{
	public static final Type<C2SBallisticAim> TYPE = new Type<>(Database.Network.C2S_BALLISTIC_AIM);
	public static final StreamCodec<FriendlyByteBuf, C2SBallisticAim> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SBallisticAim :: dimension,
			BlockPos.STREAM_CODEC, C2SBallisticAim :: launcher,
			BioCodecs.VEC_3_STREAM_CODEC, C2SBallisticAim :: velocity,
			C2SBallisticAim :: new);

	@Override
	public Type<C2SBallisticAim> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player)
				player.displayClientMessage(BioBallisticOrganBlock.message(apply(player) ? "aim_saved" : "aim_failed"), true);
		});
	}

	public boolean apply(ServerPlayer player)
	{
		ServerLevel level = player.serverLevel();
		if (!this.dimension.equals(level.dimension().location()) || !player.isAlive() || player.isSpectator() ||
				!BallisticMedium.validVelocity(this.velocity) || !player.canInteractWithBlock(this.launcher, 0) ||
				!level.hasChunkAt(this.launcher) || !level.mayInteract(player, this.launcher))
			return false;
		if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit) ||
				hit.getType() != HitResult.Type.BLOCK || !this.launcher.equals(hit.getBlockPos()))
			return false;
		for (ItemStack stack : player.getHandSlots())
			if (VesselTool.isWrench(stack) && VesselTool.mode(stack) == VesselTool.Mode.NORMAL &&
					player.mayUseItemAt(this.launcher, hit.getDirection(), stack))
				return BallisticNetwork.get(level).aim(this.launcher, this.velocity);
		return false;
	}
}
