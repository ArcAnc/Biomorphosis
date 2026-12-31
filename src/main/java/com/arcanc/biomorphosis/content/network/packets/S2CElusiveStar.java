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

public record S2CElusiveStar(Vec3 start, Vec3 end) implements IPacket
{
	public static final Type<S2CElusiveStar> TYPE = new Type<>(Database.Network.S2C_ELUSIVE_STAR);
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CElusiveStar> STREAM_CODEC = StreamCodec.composite(
			BioCodecs.VEC_3_STREAM_CODEC, S2CElusiveStar :: start,
			BioCodecs.VEC_3_STREAM_CODEC, S2CElusiveStar :: end,
			S2CElusiveStar :: new);

	@Override
	public void process(IPayloadContext context)
	{
		context.enqueueWork(() -> AstralVisuals.escape(this.start, this.end));
	}

	@Override
	public Type<S2CElusiveStar> type()
	{
		return TYPE;
	}
}
