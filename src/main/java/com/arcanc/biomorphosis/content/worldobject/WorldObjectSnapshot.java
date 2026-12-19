/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

public record WorldObjectSnapshot(WorldObject object, long revision)
{
	static final Codec<Long> COUNTER_CODEC = Codec.LONG.validate(value ->
			value >= 0 && value < Long.MAX_VALUE ? DataResult.success(value) : DataResult.error(() -> "Invalid world object revision"));
	private static final Codec<Long> REVISION_CODEC = COUNTER_CODEC.validate(value ->
			value > 0 ? DataResult.success(value) : DataResult.error(() -> "A world object snapshot requires a positive revision"));
	static final Codec<WorldObjectSnapshot> STORAGE_CODEC = Codec.lazyInitialized(() -> codec(WorldObjectTypes.STORAGE));
	public static final StreamCodec<RegistryFriendlyByteBuf, WorldObjectSnapshot> STREAM_CODEC =
			ByteBufCodecs.fromCodecWithRegistries(Codec.lazyInitialized(() -> codec(WorldObjectTypes.VIEW)));

	private static Codec<WorldObjectSnapshot> codec(Codec<WorldObject> objectCodec)
	{
		return RecordCodecBuilder.create(instance -> instance.group(
				objectCodec.fieldOf("object").forGetter(WorldObjectSnapshot :: object),
				REVISION_CODEC.fieldOf("revision").forGetter(WorldObjectSnapshot :: revision)).
				apply(instance, WorldObjectSnapshot :: new));
	}

	public UUID id()
	{
		return this.object.id();
	}
}
