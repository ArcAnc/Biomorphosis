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
			Vec3 forward = unit(direction);
			Vec3 reference = Math.abs(forward.y) <= Math.abs(forward.x) && Math.abs(forward.y) <= Math.abs(forward.z) ?
					new Vec3(0, 1, 0) : Math.abs(forward.x) <= Math.abs(forward.z) ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1);
			return new Frame(position, forward, perpendicular(reference, forward)).rolled(roll);
		}

		private static Vec3 unit(Vec3 vector)
		{
			double length = vector.length();
			if (!(length > 0) || !Double.isFinite(length))
				throw new IllegalArgumentException("Invalid frame direction");
			return vector.scale(1 / length);
		}

		private static Vec3 perpendicular(Vec3 up, Vec3 forward)
		{
			return unit(up.subtract(forward.scale(up.dot(forward))));
		}

		/** Minimal rotation between tangents. At a reversal keep the previous normal as the rotation axis. */
		public Frame transport(Vec3 position, Vec3 direction)
		{
			Vec3 tangent = unit(direction);
			double denominator = 1 + this.forward.dot(tangent);
			Vec3 normal = denominator < 1e-8 ? this.up :
					this.up.subtract(this.forward.add(tangent).scale(this.up.dot(tangent) / denominator));
			return new Frame(position, tangent, perpendicular(normal, tangent));
		}

		public Frame rolled(double roll)
		{
			if (roll == 0)
				return this;
			return new Frame(this.position, this.forward,
					this.up.scale(Math.cos(roll)).add(this.forward.cross(this.up).scale(Math.sin(roll))));
		}
	}
}
