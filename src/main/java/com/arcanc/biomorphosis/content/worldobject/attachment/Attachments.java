/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject.attachment;

import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

public final class Attachments
{
	private static final double SURFACE_TOLERANCE = 0.015625;
	private static final Codec<Vec3> OFFSET = Vec3.CODEC.validate(point ->
			Math.abs(point.x) <= 64 && Math.abs(point.y) <= 64 && Math.abs(point.z) <= 64
					? DataResult.success(point) : DataResult.error(() -> "Attachment offset out of range"));

	private static final Codec<Vec3> SURFACE_POINT = Vec3.CODEC.validate(point ->
			inSurfaceRange(point.x) && inSurfaceRange(point.y) && inSurfaceRange(point.z)
					? DataResult.success(point) : DataResult.error(() -> "Local surface point out of range"));

	private Attachments()
	{
	}

	private static boolean inSurfaceRange(double coordinate)
	{
		return coordinate >= -1 && coordinate <= 2;
	}

	public record Block(BlockPos block) implements SpatialAttachment
	{
		public static final MapCodec<Block> CODEC = BlockPos.CODEC.fieldOf("block").xmap(Block :: new, Block :: block);

		@Override
		public AttachmentTypes.Type<Block> type()
		{
			return AttachmentTypes.BLOCK.get();
		}

		@Override
		public Optional<Frame> frame(ServerLevel level)
		{
			return LoadedBlockShapes.loaded(level, this.block) ? Optional.of(Frame.oriented(Vec3.atCenterOf(this.block), new Vec3(0, 1, 0), 0)) : Optional.empty();
		}
	}

	public record Surface(BlockPos block, Direction face, Vec3 localPoint) implements SpatialAttachment
	{
		public static final MapCodec<Surface> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				BlockPos.CODEC.fieldOf("block").forGetter(Surface :: block),
				Direction.CODEC.fieldOf("face").forGetter(Surface :: face),
				SURFACE_POINT.fieldOf("point").forGetter(Surface :: localPoint)).
				apply(instance, Surface :: new));

		@Override
		public AttachmentTypes.Type<Surface> type()
		{
			return AttachmentTypes.SURFACE.get();
		}

		@Override
		public Optional<Frame> frame(ServerLevel level)
		{
			Vec3 point = Vec3.atLowerCornerOf(this.block).add(this.localPoint);
			Vec3 normal = Vec3.atLowerCornerOf(this.face.getNormal());
			Vec3 offset = normal.scale(SURFACE_TOLERANCE);
			return LoadedBlockShapes.collision(level, this.block).
					map(shape -> shape.clip(point.add(offset), point.subtract(offset), this.block)).
					filter(hit -> hit.getDirection() == this.face).
					map(hit -> Frame.oriented(hit.getLocation(), normal, 0));
		}
	}

	public record ObjectOffset(UUID object, Vec3 offset) implements SpatialAttachment
	{
		public static final MapCodec<ObjectOffset> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("object").forGetter(ObjectOffset :: object),
				OFFSET.fieldOf("offset").forGetter(ObjectOffset :: offset)).
				apply(instance, ObjectOffset :: new));

		@Override
		public AttachmentTypes.Type<ObjectOffset> type()
		{
			return AttachmentTypes.OBJECT.get();
		}

		@Override
		public Optional<UUID> parent()
		{
			return Optional.of(this.object);
		}

		@Override
		public Optional<Frame> frame(ServerLevel level)
		{
			return WorldObjectManager.get(level).find(this.object).map(snapshot ->
					Frame.oriented(snapshot.object().bounds().getCenter().add(this.offset), new Vec3(0, 1, 0), 0));
		}
	}

	public record Port(UUID object, int index, int geometryVersion, double clearance) implements SpatialAttachment
	{
		public static final MapCodec<Port> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("object").forGetter(Port :: object),
				Codec.intRange(0, 255).fieldOf("port").forGetter(Port :: index),
				Codec.intRange(1, Integer.MAX_VALUE).fieldOf("geometry_version").forGetter(Port :: geometryVersion),
				Codec.doubleRange(0, 1).fieldOf("clearance").forGetter(Port :: clearance)).
				apply(instance, Port :: new));

		@Override
		public AttachmentTypes.Type<Port> type()
		{
			return AttachmentTypes.PORT.get();
		}

		@Override
		public Optional<UUID> parent()
		{
			return Optional.of(this.object);
		}

		@Override
		public Optional<Frame> frame(ServerLevel level)
		{
			return WorldObjectManager.get(level).find(this.object).
					map(WorldObjectSnapshot :: object).
					filter(object -> object instanceof PortHost host && host.geometryVersion() == this.geometryVersion).
					flatMap(object -> ((PortHost)object).port(this.index, this.clearance));
		}
	}

	public record Along(UUID object, double distance, double roll, int geometryVersion) implements SpatialAttachment
	{
		public static final MapCodec<Along> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("object").forGetter(Along :: object),
				Codec.doubleRange(0, 1024).fieldOf("distance").forGetter(Along :: distance),
				Codec.doubleRange(-Math.PI, Math.PI).fieldOf("roll").forGetter(Along :: roll),
				Codec.intRange(1, Integer.MAX_VALUE).fieldOf("geometry_version").forGetter(Along :: geometryVersion)).
				apply(instance, Along :: new));

		@Override
		public AttachmentTypes.Type<Along> type()
		{
			return AttachmentTypes.ALONG.get();
		}

		@Override
		public Optional<UUID> parent()
		{
			return Optional.of(this.object);
		}

		@Override
		public Optional<Frame> frame(ServerLevel level)
		{
			return WorldObjectManager.get(level).find(this.object).
					map(WorldObjectSnapshot :: object).
					filter(object -> object instanceof PathHost host && host.geometryVersion() == this.geometryVersion).
					flatMap(object -> ((PathHost)object).along(this.distance, this.roll));
		}
	}
}
