/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record TransportLocation(ResourceKey<Level> dimension, Vec3 position)
{
	static final Codec<Vec3> POSITION_CODEC = Vec3.CODEC.validate(position -> valid(position) ?
			DataResult.success(position) : DataResult.error(() -> "Invalid transport position " + position));
	public static final Codec<TransportLocation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(TransportLocation :: dimension),
			POSITION_CODEC.fieldOf("position").forGetter(TransportLocation :: position)).
			apply(instance, TransportLocation :: new));

	public TransportLocation
	{
		if (!valid(position))
			throw new IllegalArgumentException("Invalid transport position " + position);
	}

	public static boolean valid(Vec3 position)
	{
		return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z);
	}

	/** Checks availability without requesting a chunk ticket. */
	public boolean isAvailable(ServerLevel level)
	{
		if (!level.getServer().isSameThread())
			throw new IllegalStateException("Transport world access requires the server thread");
		if (!this.dimension.equals(level.dimension()))
			return false;
		BlockPos block = BlockPos.containing(this.position);
		return level.isInWorldBounds(block) && level.getWorldBorder().isWithinBounds(block) &&
				level.getChunkSource().getChunkNow(block.getX() >> 4, block.getZ() >> 4) != null;
	}
}
