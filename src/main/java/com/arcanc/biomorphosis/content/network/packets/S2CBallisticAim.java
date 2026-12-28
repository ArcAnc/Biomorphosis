/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.transport.ballistic.LaunchSettings;
import com.arcanc.biomorphosis.content.transport.ballistic.client.BallisticAimScreen;
import com.arcanc.biomorphosis.content.transport.ballistic.client.LaunchSettingsScreen;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BioCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CBallisticAim(ResourceLocation dimension, BlockPos launcher, Vec3 velocity, boolean phase,
							  LaunchSettings.Snapshot snapshot, Mode mode) implements IPacket
{
	public enum Mode
	{
		AIM, CONFIGURE, REFRESH
	}

	private static final StreamCodec<RegistryFriendlyByteBuf, Mode> MODE_CODEC = StreamCodec.of(
			(buffer, mode) -> buffer.writeEnum(mode), buffer -> buffer.readEnum(Mode.class));
	public static final Type<S2CBallisticAim> TYPE = new Type<>(Database.Network.S2C_BALLISTIC_AIM);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CBallisticAim> STREAM_CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, S2CBallisticAim :: dimension,
			BlockPos.STREAM_CODEC, S2CBallisticAim :: launcher,
			BioCodecs.VEC_3_STREAM_CODEC, S2CBallisticAim :: velocity,
			ByteBufCodecs.BOOL, S2CBallisticAim :: phase,
			LaunchSettings.Snapshot.STREAM_CODEC, S2CBallisticAim :: snapshot,
			MODE_CODEC, S2CBallisticAim :: mode,
			S2CBallisticAim :: new);

	@Override
	public Type<S2CBallisticAim> type()
	{
		return TYPE;
	}

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			switch (this.mode)
			{
				case CONFIGURE -> LaunchSettingsScreen.open(this);
				case AIM -> BallisticAimScreen.open(this);
				case REFRESH -> LaunchSettingsScreen.refresh(this);
			}
		});
	}
}
