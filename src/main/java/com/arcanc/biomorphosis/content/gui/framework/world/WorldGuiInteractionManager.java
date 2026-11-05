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
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WorldGuiInteractionManager
{
	private final WorldGuiRaycast raycast = new WorldGuiRaycast();
	private @Nullable WorldGuiHit target;
	private @Nullable WorldGuiInstance captured;
	private @Nullable GuiDocument hovered;
	private int button = - 1;
	private double lastX, lastY;

	@Nullable
	public WorldGuiHit target()
	{
		return this.target;
	}

	public void update(Iterable<WorldGuiInstance> instances, ResourceKey<Level> dimension, Vec3 origin, Vec3 direction, Vec3 playerEye, double obstacleDistance)
	{
		if (this.captured != null && (! available(this.captured) || ! this.captured.dimension().
				equals(dimension)))
			cancelCapture();
		update(this.raycast.pick(instances, dimension, origin, direction, playerEye, obstacleDistance));
	}

	public void update(@Nullable WorldGuiHit hit)
	{
		releaseCancelledCapture();
		if (this.captured != null && (! available(this.captured) || hit != null && ! this.captured.dimension().
				equals(hit.instance().
						dimension())))
			cancelCapture();
		this.target = hit;
		synchronizeHover();
		if (releaseCancelledCapture())
			synchronizeHover();
		if (this.captured != null && this.target != null && this.target.instance() == this.captured)
		{
			double x = this.target.guiX(), y = this.target.guiY();
			if (x != this.lastX || y != this.lastY)
				this.captured.document().
						mouseDragged(x, y, this.button, x - this.lastX, y - this.lastY);
			this.lastX = x;
			this.lastY = y;
		}
	}

	public boolean press(int button)
	{
		if (releaseCancelledCapture())
			synchronizeHover();
		if (this.captured != null)
			return this.button == button;
		WorldGuiHit hit = this.target;
		if (hit == null || ! available(hit.instance()))
			return false;
		GuiDocument document = hit.instance().
				document();
		if (! document.mouseClicked(hit.guiX(), hit.guiY(), button))
			return false;
		if (available(hit.instance()) && document.hasPointerCapture(button))
		{
			this.captured = hit.instance();
			this.button = button;
			this.lastX = hit.guiX();
			this.lastY = hit.guiY();
		}
		else
			document.cancelPointer();
		return true;
	}

	public boolean release(int button)
	{
		WorldGuiInstance owner = this.captured;
		if (owner == null || this.button != button)
			return false;
		this.captured = null;
		this.button = - 1;
		boolean sameSurface = this.target != null && this.target.instance() == owner;
		if (available(owner))
			owner.document().
					mouseReleased(sameSurface ? this.target.guiX() : - 1, sameSurface ? this.target.guiY() : - 1, button);
		else
			owner.document().
					cancelPointer();
		synchronizeHover();
		return true;
	}

	public boolean scroll(double horizontal, double vertical)
	{
		WorldGuiHit hit = this.target;
		return hit != null && available(hit.instance()) && (this.captured == null || this.captured == hit.instance()) && hit.instance().
				document().
				mouseScrolled(hit.guiX(), hit.guiY(), horizontal, vertical);
	}

	public void forget(WorldGuiInstance instance)
	{
		if (this.target != null && this.target.instance() == instance)
			this.target = null;
		if (this.captured == instance)
			cancelCapture();
		synchronizeHover();
	}

	public void clear()
	{
		this.target = null;
		cancelCapture();
		synchronizeHover();
	}

	private void cancelCapture()
	{
		WorldGuiInstance owner = this.captured;
		this.captured = null;
		this.button = - 1;
		if (owner != null)
			owner.document().
					cancelPointer();
	}

	private boolean releaseCancelledCapture()
	{
		if (this.captured == null || this.captured.document().
				hasPointerCapture(this.button))
			return false;
		this.captured = null;
		this.button = - 1;
		return true;
	}

	private void synchronizeHover()
	{
		WorldGuiHit hit = this.target;
		GuiDocument next = hit != null && available(hit.instance()) && (this.captured == null || this.captured == hit.instance()) ? hit.instance().
				document() : null;
		if (next != this.hovered)
		{
			GuiDocument previous = this.hovered;
			this.hovered = next;
			if (previous != null)
				previous.pointerLeft();
		}
		if (next != null)
			next.mouseMoved(hit.guiX(), hit.guiY());
	}

	private static boolean available(WorldGuiInstance instance)
	{
		return instance.visible() && instance.interactive();
	}
}
