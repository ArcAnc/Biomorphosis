/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject.attachment;

import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** A serializable attachment in the local coordinate system of a dimension. */
public interface SpatialAttachment extends WorldObject.Attachment
{
	Codec<SpatialAttachment> CODEC = Codec.lazyInitialized(() ->
			AttachmentTypes.REGISTRY.byNameCodec().dispatch(SpatialAttachment :: type, AttachmentTypes.Type :: codec));

	AttachmentTypes.Type<?> type();

	Optional<Frame> frame(ServerLevel level);

	@Override
	default Optional<Vec3> resolve(ServerLevel level)
	{
		return frame(level).map(Frame :: position);
	}

	interface PortHost extends WorldObject
	{
		int geometryVersion();

		Optional<Frame> port(int index, double clearance);
	}

	interface PathHost extends WorldObject
	{
		int geometryVersion();

		Optional<Frame> along(double distance, double roll);
	}

	/** A point with forward and up axes. Roll is expressed in radians. */
	record Frame(Vec3 position, Vec3 forward, Vec3 up)
	{
		public static Frame oriented(Vec3 position, Vec3 direction, double roll)
		{
			Vec3 forward = direction.normalize();
			Vec3 reference = Math.abs(forward.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
			Vec3 up = reference.subtract(forward.scale(reference.dot(forward))).normalize();
			return new Frame(position, forward, up.scale(Math.cos(roll)).add(forward.cross(up).scale(Math.sin(roll))));
		}
	}
}
