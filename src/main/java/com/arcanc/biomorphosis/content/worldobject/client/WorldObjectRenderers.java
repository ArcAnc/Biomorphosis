/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject.client;

import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class WorldObjectRenderers
{
	private static final Map<WorldObjectType<?>, Renderer<WorldObject>> RENDERERS = new HashMap<>();

	private WorldObjectRenderers()
	{
	}

	/** Register during enqueued client setup work. */
	public static <T extends WorldObject> void register(WorldObjectType<T> type, Class<T> objectClass, Renderer<T> renderer)
	{
		if (RENDERERS.putIfAbsent(type, (object, context) -> renderer.render(objectClass.cast(object), context)) != null)
			throw new IllegalStateException("Duplicate world object renderer");
	}

	static void render(WorldObject object, Context context)
	{
		Renderer<WorldObject> renderer = RENDERERS.get(object.type());
		if (renderer != null)
			renderer.render(object, context);
	}

	@FunctionalInterface
	public interface Renderer<T extends WorldObject>
	{
		void render(T object, Context context);
	}

	public record Context(PoseStack poses, MultiBufferSource buffers, Vec3 cameraPosition, boolean targeted, float partialTick)
	{
	}
}
