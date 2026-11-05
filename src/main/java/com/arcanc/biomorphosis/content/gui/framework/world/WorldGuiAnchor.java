/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

@FunctionalInterface
public interface WorldGuiAnchor
{
	boolean update(ClientLevel level, float partialTick, WorldGuiTransform pose);

	default boolean expired(ClientLevel level)
	{
		return false;
	}

	default boolean attachedToChunk(ChunkPos chunk)
	{
		return false;
	}

	default WorldGuiAnchor inChunk(ChunkPos owner)
	{
		WorldGuiAnchor source = this;
		return new WorldGuiAnchor()
		{
			@Override
			public boolean update(ClientLevel level, float partialTick, WorldGuiTransform pose)
			{
				return source.update(level, partialTick, pose);
			}

			@Override
			public boolean expired(ClientLevel level)
			{
				return source.expired(level);
			}

			@Override
			public boolean attachedToChunk(ChunkPos chunk)
			{
				return owner.equals(chunk) || source.attachedToChunk(chunk);
			}
		};
	}

	static WorldGuiAnchor fixed(Vec3 position, Quaternionfc orientation)
	{
		Quaternionf rotation = new Quaternionf(orientation);
		ChunkPos chunk = new ChunkPos(BlockPos.containing(position));
		return new WorldGuiAnchor()
		{
			@Override
			public boolean update(ClientLevel level, float partialTick, WorldGuiTransform pose)
			{
				pose.position(position).
						orientation(rotation);
				return true;
			}

			@Override
			public boolean attachedToChunk(ChunkPos unloaded)
			{
				return chunk.equals(unloaded);
			}
		};
	}

	static WorldGuiAnchor block(BlockPos block, Vec3 offset, Quaternionfc orientation)
	{
		BlockPos immutable = block.immutable();
		Quaternionf rotation = new Quaternionf(orientation);
		ChunkPos chunk = new ChunkPos(immutable);
		return new WorldGuiAnchor()
		{
			@Override
			public boolean update(ClientLevel level, float partialTick, WorldGuiTransform pose)
			{
				if (! level.getChunkSource().
						hasChunk(chunk.x, chunk.z))
					return false;
				pose.position(Vec3.atLowerCornerOf(immutable).
								add(offset)).
						orientation(rotation);
				return true;
			}

			@Override
			public boolean attachedToChunk(ChunkPos unloaded)
			{
				return chunk.equals(unloaded);
			}
		};
	}

	static WorldGuiAnchor entity(Entity entity, Vec3 offset)
	{
		return new WorldGuiAnchor()
		{
			@Override
			public boolean update(ClientLevel level, float partialTick, WorldGuiTransform pose)
			{
				if (expired(level))
					return false;
				pose.position(entity.getPosition(partialTick).
						add(offset));
				return true;
			}

			@Override
			public boolean expired(ClientLevel level)
			{
				return entity.isRemoved() || entity.level() != level;
			}

			@Override
			public boolean attachedToChunk(ChunkPos unloaded)
			{
				return entity.chunkPosition().
						equals(unloaded);
			}
		};
	}
}
