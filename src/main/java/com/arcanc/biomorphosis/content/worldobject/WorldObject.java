/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.content.worldobject.attachment.AttachmentTypes;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable, dimension-local state. Publish a replacement through the manager to change an object.
 */
public interface WorldObject
{
	UUID id();

	WorldObjectType<?> type();

	AABB bounds();

	interface Raytraceable extends WorldObject
	{
		ObjectGeometry geometry();

		@Override
		default AABB bounds()
		{
			return geometry().bounds();
		}
	}

	interface Interactable extends Raytraceable
	{
		/**
		 * Client-side input hint shared with the server. Authorization belongs in `canInteract`.
		 */
		boolean accepts(Action action);

		default boolean accepts(Action action, ItemStack held)
		{
			return accepts(action);
		}

		default boolean accepts(Action action, ItemStack held, RegistryAccess registries)
		{
			return accepts(action, held);
		}

		boolean canInteract(Action action, PlayerInteraction interaction);

		void interact(Action action, PlayerInteraction interaction);
	}

	interface Attachable extends WorldObject
	{
		List<? extends Attachment> attachments();

		default Optional<AttachmentTypes.Policy> attachmentPolicy()
		{
			return Optional.empty();
		}
	}

	@FunctionalInterface
	interface Attachment
	{
		Optional<Vec3> resolve(ServerLevel level);

		default Optional<UUID> parent()
		{
			return Optional.empty();
		}
	}

	interface SupportDependent extends WorldObject
	{
		Set<BlockPos> supports();

		boolean isSupported(ServerLevel level, BlockPos support);

		default void onSupportLost(ObjectContext context, BlockPos support)
		{
			context.objects().remove(id(), context.revision());
		}
	}

	/** Repairs are coalesced and run on the level thread outside block change callbacks. */
	interface Adaptive extends SupportDependent
	{
		boolean intersects(AABB box);

		/** Return false for a delayed retry, or register a chunk wait and return true. */
		boolean repair(ObjectContext context);

		@Override
		default void onSupportLost(ObjectContext context, BlockPos support)
		{
			context.objects().requestRepair(id());
		}
	}

	interface Damageable extends WorldObject
	{
		void damage(ObjectContext context, DamageSource source, float amount);
	}

	interface Tickable extends WorldObject
	{
		void tick(ObjectContext context);
	}

	enum Action
	{
		USE, SELECT, EDIT, DESTROY
	}

	record ObjectContext(WorldObjectManager objects, ServerLevel level, long revision)
	{
	}

	record PlayerInteraction(ObjectContext context, ServerPlayer player, Vec3 hit)
	{
	}
}
