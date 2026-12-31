/**
 * @author ArcAnc
 * Created at: 06.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import com.arcanc.biomorphosis.content.network.packets.*;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class NetworkEngine
{
	public static void setupMessages(final RegisterPayloadHandlersEvent event)
	{
		final PayloadRegistrar registrar = event.registrar(Database.MOD_ID);

		registerMessage(registrar, S2CVesselWall.STREAM_CODEC, S2CVesselWall.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SVesselWall.STREAM_CODEC, C2SVesselWall.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SVesselToolAction.STREAM_CODEC, C2SVesselToolAction.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SReceptorEdit.STREAM_CODEC, C2SReceptorEdit.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SReceptorFilterRules.STREAM_CODEC, C2SReceptorFilterRules.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, S2CReceptorView.STREAM_CODEC, S2CReceptorView.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CVesselPreview.STREAM_CODEC, S2CVesselPreview.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CBallisticAim.STREAM_CODEC, S2CBallisticAim.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SLaunchPreview.STREAM_CODEC, C2SLaunchPreview.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SLaunchSettings.STREAM_CODEC, C2SLaunchSettings.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SBallisticAim.STREAM_CODEC, C2SBallisticAim.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, S2CBallisticFlight.STREAM_CODEC, S2CBallisticFlight.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SInspectTransport.STREAM_CODEC, C2SInspectTransport.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, S2CReceptorStatus.STREAM_CODEC, S2CReceptorStatus.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CVesselContents.STREAM_CODEC, S2CVesselContents.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CVesselFlow.STREAM_CODEC, S2CVesselFlow.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SWorldObjectAction.STREAM_CODEC, C2SWorldObjectAction.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, S2CWorldObject.STREAM_CODEC, S2CWorldObject.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SSquadAbility.STREAM_CODEC, C2SSquadAbility.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SSquadControl.STREAM_CODEC, C2SSquadControl.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, S2CSquadControl.STREAM_CODEC, S2CSquadControl.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, C2SRecipeRequest.STREAM_CODEC, C2SRecipeRequest.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SGuiData.STREAM_CODEC, C2SGuiData.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SAddUnlockedGenes.STREAM_CODEC, C2SAddUnlockedGenes.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SOpenOrganicArmorInventory.STREAM_CODEC, C2SOpenOrganicArmorInventory.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SWings.STREAM_CODEC, C2SWings.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SWingsFlightInput.STREAM_CODEC, C2SWingsFlightInput.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SLarvaMorphAction.STREAM_CODEC, C2SLarvaMorphAction.TYPE, PacketFlow.SERVERBOUND);
		registerMessage(registrar, C2SActivateAbility.STREAM_CODEC, C2SActivateAbility.TYPE, PacketFlow.SERVERBOUND);

		registerMessage(registrar, S2CRecipeResponse.STREAM_CODEC, S2CRecipeResponse.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CGenomeSync.STREAM_CODEC, S2CGenomeSync.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CGenomeEffectsSync.STREAM_CODEC, S2CGenomeEffectsSync.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2COrganicArmorSync.STREAM_CODEC, S2COrganicArmorSync.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CUnlockedGenomeSync.STREAM_CODEC, S2CUnlockedGenomeSync.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CUnlockedAbilities.STREAM_CODEC, S2CUnlockedAbilities.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CWings.STREAM_CODEC, S2CWings.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CWave.STREAM_CODEC, S2CWave.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CHook.STREAM_CODEC, S2CHook.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CSpike.STREAM_CODEC, S2CSpike.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CAstralColumn.STREAM_CODEC, S2CAstralColumn.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CElusiveStar.STREAM_CODEC, S2CElusiveStar.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CSpikeImpact.STREAM_CODEC, S2CSpikeImpact.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CSpikeBarrageCast.STREAM_CODEC, S2CSpikeBarrageCast.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CAbilityCast.STREAM_CODEC, S2CAbilityCast.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CLarvaMorphView.STREAM_CODEC, S2CLarvaMorphView.TYPE, PacketFlow.CLIENTBOUND);
		registerMessage(registrar, S2CMorpherContents.STREAM_CODEC, S2CMorpherContents.TYPE, PacketFlow.CLIENTBOUND);
	}

	private <T extends IPacket> void registerMessage(
			PayloadRegistrar registrar, StreamCodec<? super RegistryFriendlyByteBuf,T> reader, CustomPacketPayload.Type<T> type
	)
	{
		registerMessage(registrar, reader, type, Optional.empty());
	}

	private static <T extends IPacket> void registerMessage(
			PayloadRegistrar registrar, StreamCodec<? super RegistryFriendlyByteBuf,T> reader, CustomPacketPayload.Type<T> type, PacketFlow direction
	)
	{
		registerMessage(registrar, reader, type, Optional.of(direction));
	}

	@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
	private static <T extends IPacket> void registerMessage(
			PayloadRegistrar registrar, StreamCodec<? super RegistryFriendlyByteBuf, T> reader, CustomPacketPayload.Type<T> type, Optional<PacketFlow> direction
	)
	{
		if (direction.isPresent())
			if (direction.get() == PacketFlow.CLIENTBOUND)
				registrar.playToClient(type, reader, T :: process);
			else
				registrar.playToServer(type, reader, (packet, context) ->
				{
					if (packet instanceof C2SRecipeRequest || !ChrysalisOccupant.isLocked(context.player()))
						packet.process(context);
				});
		else
			registrar.playBidirectional(type, reader, T :: process);

	}

	public static void sendToServer(final IPacket packet)
	{
		PacketDistributor.sendToServer(packet);
	}

	public static void sendToAllClients(final IPacket packet)
	{
		PacketDistributor.sendToAllPlayers(packet);
	}

	public static void sendToPlayer(ServerPlayer player, final IPacket packet)
	{
		PacketDistributor.sendToPlayer(player, packet);
	}

	public static void sendToPlayerNear(ServerLevel level, @Nullable ServerPlayer exclude, Vec3 position, double radius, IPacket packet)
	{
		PacketDistributor.sendToPlayersNear(level, exclude, position.x(), position.y(), position.z(), radius, packet);
	}
}
