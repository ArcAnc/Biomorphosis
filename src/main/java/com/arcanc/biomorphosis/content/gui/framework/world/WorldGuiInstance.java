/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.AnimatedValue;
import com.arcanc.biomorphosis.content.gui.framework.animation.AnimationController;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.world.render.GuiRenderTarget;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.CurvedSurface;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.GuiSurface;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.SurfaceMesh;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;


public final class WorldGuiInstance implements AutoCloseable
{
	private final ResourceKey<Level> dimension;
	private final GuiDocument document;
	private final GuiRenderTarget target;
	private final WorldGuiTransform transform = new WorldGuiTransform();
	private final WorldGuiEffects effects = new WorldGuiEffects();
	private final AnimatedValue opacity = new AnimatedValue(1);
	private @Nullable WorldGuiMembrane membrane;
	private GuiSurface surface;
	private WorldGuiAnchor anchor;
	private boolean visible = true, anchorAvailable = true, closed;
	private double renderDistance = 32;
	private double interactionDistance = 6;
	private boolean interactive = true, twoSidedInteraction;
	private @Nullable AABB worldBounds, localBounds;
	private long boundsPoseRevision, idleSince;
	private float boundsPadding;
	private boolean idle;

	public AABB bounds()
	{
		SurfaceMesh geometry = this.surface.visualGeometry();
		AABB local = geometry.bounds();
		float padding = this.effects.relief() * Math.min(geometry.width(), geometry.height());
		if (this.worldBounds == null || this.localBounds != local || this.boundsPoseRevision != this.transform.revision() || this.boundsPadding != padding)
		{
			this.worldBounds = this.transform.bounds(local, padding);
			this.localBounds = local;
			this.boundsPoseRevision = this.transform.revision();
			this.boundsPadding = padding;
		}
		return this.worldBounds;
	}

	public boolean withinRenderDistance(Vec3 camera)
	{
		return bounds().distanceToSqr(camera) <= this.renderDistance * this.renderDistance;
	}

	void presentationVisible(boolean visible, long now)
	{
		if (visible)
			this.idle = false;
		else
		{
			if (! this.idle)
			{
				this.idle = true;
				this.idleSince = now;
			}
			if (now - this.idleSince >= 2_000_000_000L)
				this.target.release();
		}
	}

	boolean attachedToChunk(ChunkPos chunk)
	{
		return this.anchor.attachedToChunk(chunk);
	}

	boolean expired(ClientLevel level)
	{
		return this.anchor.expired(level);
	}

	public boolean interactive()
	{
		return this.interactive && (this.membrane == null || this.membrane.permitsInteraction());
	}

	boolean raycastEnabled()
	{
		return this.interactive;
	}

	public void interactive(boolean interactive)
	{
		this.interactive = interactive;
		if (! interactive)
			this.document.cancelPointer();
	}

	public WorldGuiEffects effects()
	{
		return this.effects;
	}

	public float opacity()
	{
		return (float) Math.clamp(this.opacity.get(), 0, 1);
	}

	public AnimatedValue opacityProperty()
	{
		return this.opacity;
	}

	@Nullable
	public WorldGuiMembrane membrane()
	{
		return this.membrane;
	}

	public WorldGuiMembrane membrane(CurvedSurface surface, GuiContainer content)
	{
		Objects.requireNonNull(surface);
		if (this.closed || this.document.closed() || ! content.attachedTo(this.document))
			throw new IllegalArgumentException("Membrane content must belong to a live world GUI document");
		if (this.membrane != null)
			this.membrane.dispose();
		this.surface = surface;
		this.membrane = new WorldGuiMembrane(this, surface, content);
		return this.membrane;
	}

	public double interactionDistance()
	{
		return this.interactionDistance;
	}

	public void interactionDistance(double blocks)
	{
		if (! Double.isFinite(blocks) || blocks <= 0)
			throw new IllegalArgumentException("Invalid interaction distance");
		this.interactionDistance = blocks;
	}

	public boolean twoSidedInteraction()
	{
		return this.twoSidedInteraction;
	}

	public void twoSidedInteraction(boolean enabled)
	{
		this.twoSidedInteraction = enabled;
	}

	public WorldGuiInstance(ResourceKey<Level> dimension, GuiDocument document, GuiSurface surface, WorldGuiAnchor anchor, int textureWidth, int textureHeight)
	{
		this.dimension = Objects.requireNonNull(dimension);
		this.document = Objects.requireNonNull(document);
		this.surface = Objects.requireNonNull(surface);
		this.anchor = Objects.requireNonNull(anchor);
		this.target = new GuiRenderTarget(textureWidth, textureHeight);
	}

	public ResourceKey<Level> dimension()
	{
		return this.dimension;
	}

	public GuiDocument document()
	{
		return this.document;
	}

	public GuiRenderTarget presentation()
	{
		return this.target;
	}

	public WorldGuiTransform transform()
	{
		return this.transform;
	}

	public GuiSurface surface()
	{
		return this.surface;
	}

	public void surface(GuiSurface surface)
	{
		Objects.requireNonNull(surface);
		if (this.surface != surface && this.membrane != null)
		{
			this.membrane.dispose();
			this.membrane = null;
		}
		this.surface = surface;
	}

	public void anchor(WorldGuiAnchor anchor)
	{
		this.anchor = Objects.requireNonNull(anchor);
	}

	public boolean visible()
	{
		return this.visible && this.anchorAvailable && ! this.closed && this.document.enabled();
	}

	public void visible(boolean visible)
	{
		this.visible = visible;
	}

	public boolean closed()
	{
		return this.closed;
	}

	public double renderDistance()
	{
		return this.renderDistance;
	}

	public void renderDistance(double blocks)
	{
		if (! Double.isFinite(blocks) || blocks <= 0)
			throw new IllegalArgumentException("Invalid render distance");
		this.renderDistance = blocks;
	}

	double update(ClientLevel level, float partialTick, long nowNanos)
	{
		if (this.closed || ! this.dimension.equals(level.dimension()))
			return 0;
		double delta = this.document.update(nowNanos, false);
		if (this.closed)
			return delta;
		this.anchorAvailable = this.anchor.update(level, partialTick, this.transform);
		advance(delta);
		return delta;
	}

	public void update(double seconds)
	{
		if (this.closed)
			return;
		this.document.update(seconds);
		advance(Math.min(seconds, AnimationController.MAX_FRAME_SECONDS));
	}

	private void advance(double delta)
	{
		if (this.document.enabled() && ! this.closed)
			this.effects.update(delta, this.document.frameId());
	}

	@Override
	public void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		if (this.membrane != null)
			this.membrane.dispose();
		this.effects.close();
		this.target.close();
		this.document.close();
	}
}
