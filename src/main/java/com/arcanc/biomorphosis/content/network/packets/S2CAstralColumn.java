/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.network.packets;

import com.arcanc.biomorphosis.content.ability.client.AstralVisuals;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BioCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CAstralColumn(Vec3 position) implements IPacket
{
	public static final Type<S2CAstralColumn> TYPE = new Type<>(Database.Network.S2C_ASTRAL_COLUMN);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CAstralColumn> STREAM_CODEC = StreamCodec.composite(
			BioCodecs.VEC_3_STREAM_CODEC, S2CAstralColumn :: position,
			S2CAstralColumn :: new);

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> AstralVisuals.column(this.position));
	}

	@Override
	public Type<S2CAstralColumn> type()
	{
		return TYPE;
	}
}
