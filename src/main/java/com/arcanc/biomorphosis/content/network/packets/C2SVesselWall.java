/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record C2SVesselWall(ResourceLocation dimension, UUID id, long revision, double distance, VesselWall wall) implements IPacket
{
	public static final Type<C2SVesselWall> TYPE = new Type<>(Database.Network.C2S_VESSEL_WALL);
	public static final StreamCodec<FriendlyByteBuf, C2SVesselWall> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, C2SVesselWall :: dimension,
			UUIDUtil.STREAM_CODEC, C2SVesselWall :: id,
			ByteBufCodecs.VAR_LONG, C2SVesselWall :: revision,
			ByteBufCodecs.DOUBLE, C2SVesselWall :: distance,
			ByteBufCodecs.fromCodec(VesselWall.CODEC), C2SVesselWall :: wall,
			C2SVesselWall :: new);

	@Override
	public Type<C2SVesselWall> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			if (context.player() instanceof ServerPlayer player && !apply(player))
				player.displayClientMessage(Component.translatable(Database.GUI.WorldObjects.WALL + ".failed"), true);
		});
	}

	public boolean apply(ServerPlayer player)
	{
		ServerLevel level = player.serverLevel();
		if (!this.dimension.equals(level.dimension().location()) || !player.isAlive() || player.isSpectator() || !player.mayBuild())
			return false;
		WorldObjectManager objects = WorldObjectManager.get(level);
		WorldObjectSnapshot snapshot = objects.find(this.id).orElse(null);
		if (snapshot == null || snapshot.revision() != this.revision || !objects.isActive(this.id) ||
				!(snapshot.object() instanceof VesselObject vessel) || !vessel.accepts(WorldObject.Action.EDIT, player.getMainHandItem()) ||
				!(this.distance >= 0 && this.distance <= vessel.path().length()) ||
				!InteractionCatalog.get(level).wallGroups().containsAll(this.wall.groups()))
			return false;
		Vec3 point = vessel.path().position(this.distance);
		Vec3 eye = player.getEyePosition();
		WorldObject.PlayerInteraction interaction = new WorldObject.PlayerInteraction(new WorldObject.ObjectContext(objects, level, this.revision), player, point);
		if (!vessel.canInteract(WorldObject.Action.EDIT, interaction) || !level.mayInteract(player, BlockPos.containing(point)) ||
				eye.distanceTo(point) > Math.min(16, player.blockInteractionRange()) + vessel.path().radius())
			return false;
		ClipContext ray = new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
		if (LoadedBlockShapes.clip(level, ray).filter(hit -> hit.getType() == HitResult.Type.MISS).isEmpty())
			return false;
		return vessel.wall().equals(this.wall) || objects.replace(vessel.withWall(this.wall), this.revision).isPresent();
	}
}
