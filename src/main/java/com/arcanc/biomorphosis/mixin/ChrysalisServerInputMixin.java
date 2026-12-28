/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ChrysalisServerInputMixin
{
	@Shadow
	public ServerPlayer player;

	@Shadow
	private boolean clientIsFloating;

	@Shadow
	private boolean updateAwaitingTeleport()
	{
		throw new AssertionError();
	}

	@Shadow
	public abstract void ackBlockChangesUpTo(int sequence);

	@Inject(method = "tick", at = @At("HEAD"))
	private void biomorphosis$keepChrysalisConnectionActive(CallbackInfo ci)
	{
		if (ChrysalisOccupant.isLocked(this.player))
			this.clientIsFloating = false;
	}

	@Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;updateAwaitingTeleport()Z"),
			cancellable = true)
	private void biomorphosis$ignoreChrysalisMovement(CallbackInfo ci)
	{
		if (!ChrysalisOccupant.isLocked(this.player))
			return;

		updateAwaitingTeleport();
		ci.cancel();
	}

	@Inject(method =
	{
			"handlePlayerInput", "handleMoveVehicle", "handlePlayerCommand", "handlePaddleBoat",
			"handlePlayerAbilities", "handleTeleportToEntityPacket", "handleInteract", "handleAnimate",
			"handleSetCarriedItem", "handlePickItem", "handleContainerClick", "handleContainerButtonClick",
			"handleSetCreativeModeSlot", "handlePlaceRecipe"
	}, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
			cancellable = true)
	private void biomorphosis$ignoreChrysalisActions(CallbackInfo ci)
	{
		if (ChrysalisOccupant.isLocked(this.player))
			ci.cancel();
	}

	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
			cancellable = true)
	private void biomorphosis$ignoreChrysalisBlockActions(ServerboundPlayerActionPacket packet, CallbackInfo ci)
	{
		if (!ChrysalisOccupant.isLocked(this.player) || packet.getAction() == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK)
			return;

		ackBlockChangesUpTo(packet.getSequence());
		ci.cancel();
	}

	@Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
			cancellable = true)
	private void biomorphosis$ignoreChrysalisBlockUse(ServerboundUseItemOnPacket packet, CallbackInfo ci)
	{
		if (ChrysalisOccupant.isLocked(this.player))
		{
			ackBlockChangesUpTo(packet.getSequence());
			ci.cancel();
		}
	}

	@Inject(method = "handleUseItem", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
			cancellable = true)
	private void biomorphosis$ignoreChrysalisItemUse(ServerboundUseItemPacket packet, CallbackInfo ci)
	{
		if (ChrysalisOccupant.isLocked(this.player))
		{
			ackBlockChangesUpTo(packet.getSequence());
			ci.cancel();
		}
	}
}
