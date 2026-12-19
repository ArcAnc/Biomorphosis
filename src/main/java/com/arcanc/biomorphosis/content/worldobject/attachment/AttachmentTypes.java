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
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AttachmentTypes
{
	public static final ResourceKey<Registry<Type<?>>> KEY = ResourceKey.createRegistryKey(Database.SpatialAttachments.REGISTRY);
	public static final ResourceKey<Registry<Policy>> POLICY_KEY = ResourceKey.createRegistryKey(Database.SpatialAttachments.POLICY_REGISTRY);
	private static final DeferredRegister<Type<?>> TYPES = DeferredRegister.create(KEY, Database.MOD_ID);
	private static final DeferredRegister<Policy> POLICIES = DeferredRegister.create(POLICY_KEY, Database.MOD_ID);
	public static final Registry<Type<?>> REGISTRY = TYPES.makeRegistry(builder -> builder.sync(true));
	public static final Registry<Policy> POLICY_REGISTRY = POLICIES.makeRegistry(builder -> builder.sync(true));

	public static final DeferredHolder<Type<?>, Type<Attachments.Block>> BLOCK = TYPES.register(Database.SpatialAttachments.BLOCK.getPath(), () -> new Type<>(Attachments.Block.CODEC));
	public static final DeferredHolder<Type<?>, Type<Attachments.Surface>> SURFACE = TYPES.register(Database.SpatialAttachments.SURFACE.getPath(), () -> new Type<>(Attachments.Surface.CODEC));
	public static final DeferredHolder<Type<?>, Type<Attachments.ObjectOffset>> OBJECT = TYPES.register(Database.SpatialAttachments.OBJECT.getPath(), () -> new Type<>(Attachments.ObjectOffset.CODEC));
	public static final DeferredHolder<Type<?>, Type<Attachments.Port>> PORT = TYPES.register(Database.SpatialAttachments.PORT.getPath(), () -> new Type<>(Attachments.Port.CODEC));
	public static final DeferredHolder<Type<?>, Type<Attachments.Along>> ALONG = TYPES.register(Database.SpatialAttachments.ALONG.getPath(), () -> new Type<>(Attachments.Along.CODEC));

	public static final DeferredHolder<Policy, Policy> REMOVE_INVALID = POLICIES.register(Database.SpatialAttachments.REMOVE_INVALID.getPath(), () -> (child, context) ->
	{
		for (WorldObject.Attachment attachment : child.attachments())
			if (attachment.parent().isPresent() && attachment.resolve(context.level()).isEmpty())
			{
				context.objects().remove(child.id(), context.revision());
				return;
			}
	});

	private AttachmentTypes()
	{
	}

	public static void register(IEventBus bus)
	{
		TYPES.register(bus);
		POLICIES.register(bus);
	}

	public record Type<T extends SpatialAttachment>(MapCodec<T> codec)
	{
	}

	@FunctionalInterface
	public interface Policy
	{
		void parentChanged(WorldObject.Attachable child, WorldObject.ObjectContext context);
	}
}
