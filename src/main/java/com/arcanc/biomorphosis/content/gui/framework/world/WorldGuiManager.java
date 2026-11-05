/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.world.render.WorldGuiRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;

public final class WorldGuiManager implements AutoCloseable
{
	private static final WorldGuiManager INSTANCE = new WorldGuiManager();
	private final Map<ResourceKey<Level>, Set<WorldGuiInstance>> dimensions = new HashMap<>();
	private final List<WorldGuiInstance> visible = new ArrayList<>();
	private final List<WorldGuiInstance> updating = new ArrayList<>();
	private boolean inUpdate;
	private int culled;

	public int culled()
	{
		return this.culled;
	}

	public void invalidateContent()
	{
		for (Set<WorldGuiInstance> group : this.dimensions.values())
			for (WorldGuiInstance instance : group)
				instance.document().
						invalidate();
	}

	public void unloadChunk(ClientLevel level, ChunkPos chunk)
	{
		if (this.level != null && this.level != level)
			return;
		Set<WorldGuiInstance> group = this.dimensions.get(level.dimension());
		if (group != null)
			for (WorldGuiInstance instance : List.copyOf(group))
				if (instance.attachedToChunk(chunk))
					remove(instance);
	}

	private final WorldGuiRenderer renderer = new WorldGuiRenderer();
	private final WorldGuiInteractionManager interaction = new WorldGuiInteractionManager();

	public WorldGuiInteractionManager interaction()
	{
		return this.interaction;
	}

	Collection<WorldGuiInstance> candidates(ResourceKey<Level> dimension)
	{
		return this.dimensions.getOrDefault(dimension, Set.of());
	}

	private Vec3 camera = Vec3.ZERO;
	private final Comparator<WorldGuiInstance> distanceOrder = (a, b) -> Double.compare(b.transform().
			position().
			distanceToSqr(this.camera), a.transform().
			position().
			distanceToSqr(this.camera));
	private @Nullable ClientLevel level;

	public static WorldGuiManager get()
	{
		return INSTANCE;
	}

	public int size(ResourceKey<Level> dimension)
	{
		return this.dimensions.getOrDefault(dimension, Set.of()).
				size();
	}

	public int drawCalls()
	{
		return this.renderer.drawCalls();
	}

	@Unmodifiable
	public List<WorldGuiInstance> instances(ResourceKey<Level> dimension)
	{
		return List.copyOf(this.dimensions.getOrDefault(dimension, Set.of()));
	}

	public WorldGuiInstance add(WorldGuiInstance instance)
	{
		if (instance.closed() || instance.document().
				closed())
			throw new IllegalArgumentException("Disposed GUI");
		for (Set<WorldGuiInstance> group : this.dimensions.values())
			for (WorldGuiInstance existing : group)
				if (existing != instance && existing.document() == instance.document())
					throw new IllegalArgumentException("A world GUI must own its document");
		this.dimensions.computeIfAbsent(instance.dimension(), ignored -> new LinkedHashSet<>()).
				add(instance);
		return instance;
	}

	public void remove(WorldGuiInstance instance)
	{
		this.interaction.forget(instance);
		Set<WorldGuiInstance> group = this.dimensions.get(instance.dimension());
		if (group != null)
		{
			group.remove(instance);
			if (group.isEmpty())
				this.dimensions.remove(instance.dimension());
		}
		instance.close();
	}

	public void clear(ResourceKey<Level> dimension)
	{
		Set<WorldGuiInstance> group = this.dimensions.remove(dimension);
		if (group != null)
			for (WorldGuiInstance instance : group)
			{
				this.interaction.forget(instance);
				instance.close();
			}
		this.visible.clear();
	}

	public void unload(ClientLevel level)
	{
		if (this.level == level)
		{
			close();
			this.level = null;
		}
		else if (this.level == null)
			clear(level.dimension()); // Also covers instances created before their first render frame.
	}

	public void render(ClientLevel level, RenderLevelStageEvent event)
	{
		if (this.level != null && this.level != level)
			close();
		this.level = level;
		this.camera = event.getCamera().
				getPosition();
		this.visible.clear();
		this.culled = 0;
		Set<WorldGuiInstance> group = this.dimensions.get(level.dimension());
		if (group == null)
		{
			this.renderer.render(this.visible, event);
			return;
		}
		long now = System.nanoTime();
		float partialTick = event.getPartialTick().
				getGameTimeDeltaPartialTick(false);
		this.updating.addAll(group);
		this.inUpdate = true;
		try
		{
			// A completion callback may remove/close an instance or clear the registry.
			for (WorldGuiInstance instance : this.updating)
			{
				if (instance.closed() || instance.document().
						closed() || instance.expired(level))
				{
					remove(instance);
					continue;
				}
				double delta = instance.update(level, partialTick, now);
				boolean draw = instance.visible() && instance.withinRenderDistance(this.camera) && event.getFrustum().
						isVisible(instance.bounds());
				instance.presentationVisible(draw, now);
				if (draw)
				{
					instance.document().
							updateVisuals(delta);
					if (instance.visible())
						this.visible.add(instance);
				}
				else
					this.culled++;
			}
		}
		finally
		{
			this.inUpdate = false;
			this.updating.clear();
		}
		this.visible.removeIf(instance -> ! instance.visible());
		this.visible.sort(this.distanceOrder);
		this.renderer.render(this.visible, event);
	}

	@Override
	public void close()
	{
		this.interaction.clear();
		for (Set<WorldGuiInstance> group : this.dimensions.values())
			for (WorldGuiInstance instance : group)
				instance.close();
		this.dimensions.clear();
		this.visible.clear();
		if (! this.inUpdate)
			this.updating.clear();
		this.renderer.close();
		this.level = null;
	}
}
