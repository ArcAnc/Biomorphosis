/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.AnimatedValue;
import com.arcanc.biomorphosis.content.gui.framework.effect.EffectParameters;
import com.arcanc.biomorphosis.content.gui.framework.effect.GuiEffect;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

public class GuiElement implements AutoCloseable
{
	public final AnimatedValue x = new AnimatedValue(0, this :: invalidate), y = new AnimatedValue(0, this :: invalidate);
	public final AnimatedValue width, height;
	public final AnimatedValue scaleX = new AnimatedValue(1, this :: invalidate), scaleY = new AnimatedValue(1, this :: invalidate);
	public final AnimatedValue rotation = new AnimatedValue(0, this :: invalidate), alpha = new AnimatedValue(1, this :: invalidate);
	protected final GuiTransform world = new GuiTransform();
	protected final EffectParameters parameters = new EffectParameters();
	private final List<GuiEffect> effects = new ArrayList<>();
	private GuiEffect @Nullable [] effectSnapshot;
	private final Quaternionf quaternion = new Quaternionf();
	protected @Nullable GuiContainer parent;
	protected @Nullable GuiDocument document;
	private double pivotX = 0.5, pivotY = 0.5, hitPadding;
	private HorizontalAlignment horizontalAlignment = HorizontalAlignment.START;
	private boolean visible = true;
	private int priority;
	private boolean effectsAnimated;
	private boolean closed;

	public GuiElement(double width, double height)
	{
		if (! Double.isFinite(width) || ! Double.isFinite(height) || width < 0 || height < 0)
			throw new IllegalArgumentException("Invalid element size");
		this.width = new AnimatedValue(width, this :: invalidate);
		this.height = new AnimatedValue(height, this :: invalidate);
	}

	public void invalidate()
	{
		if (this.closed)
			return;
		if (this.document != null)
			this.document.validatePointerState();
		for (GuiElement ancestor = this.parent; ancestor != null; ancestor = ancestor.parent)
			if (! ancestor.visible() || ancestor.alpha.get() <= 0)
				return;
		if (this.document != null)
			this.document.invalidate();
	}

	public GuiElement position(double x, double y)
	{
		this.x.set(x);
		this.y.set(y);
		return this;
	}

	public HorizontalAlignment horizontalAlignment()
	{
		return this.horizontalAlignment;
	}

	public GuiElement horizontalAlignment(HorizontalAlignment alignment)
	{
		this.horizontalAlignment = alignment;
		return this;
	}

	public enum HorizontalAlignment
	{
		START, CENTER
	}

	public GuiElement pivot(double x, double y)
	{
		this.pivotX = x;
		this.pivotY = y;
		invalidate();
		return this;
	}

	final boolean topLeftAligned()
	{
		return this.pivotX == 0 && this.pivotY == 0 && this.rotation.get() == 0;
	}

	public GuiElement visible(boolean visible)
	{
		this.visible = visible;
		invalidate();
		return this;
	}

	public boolean visible()
	{
		return this.visible;
	}

	public int priority()
	{
		return this.priority;
	}

	public GuiElement priority(int priority)
	{
		this.priority = priority;
		invalidate();
		if (this.parent != null)
			this.parent.sort();
		return this;
	}

	public GuiElement hitPadding(double pixels)
	{
		if (! Double.isFinite(pixels) || pixels < 0)
			throw new IllegalArgumentException("Invalid hit padding");
		this.hitPadding = pixels;
		return this;
	}

	public <T extends GuiEffect> T addEffect(T effect)
	{
		if (this.closed)
			throw new IllegalStateException("GUI element is closed");
		if (! this.effects.contains(effect))
		{
			this.effects.add(effect);
			this.effectSnapshot = null;
			invalidate();
		}
		return effect;
	}

	public void removeEffect(GuiEffect effect)
	{
		if (this.effects.remove(effect))
			this.effectSnapshot = null;
		invalidate();
	}

	public ComponentAnimation animate()
	{
		return new ComponentAnimation(this);
	}

	public GuiDocument document()
	{
		if (this.closed || this.document == null)
			throw new IllegalStateException("Attach the element to a GuiDocument before playing");
		return this.document;
	}

	public void attach(@Nullable GuiDocument document)
	{
		if (this.closed || document != null && document.closed())
			throw new IllegalStateException("Cannot attach a closed GUI element or document");
		this.document = document;
	}

	public boolean attachedTo(GuiDocument document)
	{
		return ! this.closed && this.document == document;
	}

	public final boolean closed()
	{
		return this.closed;
	}

	public @Nullable GuiContainer parent()
	{
		return this.parent;
	}

	public boolean descendantOf(GuiElement ancestor)
	{
		for (GuiElement current = this; current != null; current = current.parent)
			if (current == ancestor)
				return true;
		return false;
	}

	public boolean transformInvertible()
	{
		return this.world.invertible();
	}

	public final boolean pointerAvailable()
	{
		for (GuiElement current = this; current != null; current = current.parent)
			if (current.closed || ! current.visible() || current.alpha.get() <= 0 || current.width.get() <= 0 || current.height.get() <= 0 || current.scaleX.get() == 0 || current.scaleY.get() == 0)
				return false;
		return this.world.invertible();
	}

	public void update(double delta)
	{
		if (this.closed)
			return;
		boolean moving = false;
		for (GuiEffect effect : effectsSnapshot())
			if (this.effects.contains(effect) && effect.enabled())
			{
				moving |= effect.animated();
				effect.advance(delta, document().frameId());
				moving |= effect.animated();
			}
		if (moving || this.effectsAnimated)
			invalidate();
		this.effectsAnimated = moving;
	}

	private GuiEffect[] effectsSnapshot()
	{
		if (this.effectSnapshot == null)
			this.effectSnapshot = this.effects.toArray(new GuiEffect[this.effects.size()]);
		return this.effectSnapshot;
	}

	public void updateTransform(GuiTransform parentTransform)
	{
		if (this.closed)
			return;
		this.world.compose(parentTransform, this.x.get(), this.y.get(), this.scaleX.get(), this.scaleY.get(), this.rotation.get(), this.pivotX * this.width.get(), this.pivotY * this.height.get());
	}

	public final void render(GuiRenderContext context, GuiGraphics graphics, float inheritedAlpha)
	{
		if (this.closed || ! this.visible || this.width.get() <= 0 || this.height.get() <= 0)
			return;
		float opacity = inheritedAlpha * (float) Math.clamp(this.alpha.get(), 0, 1);
		if (opacity <= 0)
			return;
		PoseStack pose = graphics.pose();
		pose.pushPose();

		try
		{
			float px = (float) (this.pivotX * this.width.get()), py = (float) (this.pivotY * this.height.get());
			pose.translate(this.x.get() + px, this.y.get() + py, 0);
			pose.mulPose(this.quaternion.rotationZ(this.rotation.floatValue()));
			pose.scale(this.scaleX.floatValue(), this.scaleY.floatValue(), 1);
			pose.translate(- px, - py, 0);
			this.parameters.clear();
			for (GuiEffect effect : effectsSnapshot())
				if (this.effects.contains(effect) && effect.enabled())
					effect.apply(this.parameters);
			if (this.closed)
				return;
			draw(context, graphics, opacity);
			if (! this.closed)
				renderChildren(context, graphics, opacity);
		}
		finally
		{
			pose.popPose();
		}
	}

	protected void draw(GuiGraphics graphics, float opacity)
	{
	}

	protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		draw(graphics, opacity);
	}

	protected void renderChildren(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
	}

	@Nullable
	public GuiElement hit(double globalX, double globalY)
	{
		return containsPoint(globalX, globalY) && interactive() ? this : null;
	}

	@Nullable
	public GuiElement hoverHit(double globalX, double globalY)
	{
		return hit(globalX, globalY);
	}

	protected final boolean containsPoint(double globalX, double globalY)
	{
		if (this.closed || ! this.visible || this.width.get() <= 0 || this.height.get() <= 0 || this.alpha.get() <= 0 || ! this.world.invertible())
			return false;
		double lx = this.world.localX(globalX, globalY), ly = this.world.localY(globalX, globalY);
		return lx >= - this.hitPadding && ly >= - this.hitPadding && lx < this.width.get() + this.hitPadding && ly < this.height.get() + this.hitPadding;
	}

	protected boolean interactive()
	{
		return false;
	}

	public boolean mousePressed(double localX, double localY, int button)
	{
		return false;
	}

	public boolean mouseReleased(double localX, double localY, int button)
	{
		return false;
	}

	public boolean mouseDragged(double localX, double localY, int button, double dx, double dy)
	{
		return false;
	}

	public boolean mouseScrolled(double localX, double localY, double horizontal, double vertical)
	{
		return false;
	}

	public void hover(boolean hovered)
	{
	}

	public void pointerCancelled(int button)
	{
	}

	public double localX(double globalX, double globalY)
	{
		return this.world.localX(globalX, globalY);
	}

	public double localY(double globalX, double globalY)
	{
		return this.world.localY(globalX, globalY);
	}

	public double globalX(double localX, double localY)
	{
		return this.world.globalX(localX, localY);
	}

	public double globalY(double localX, double localY)
	{
		return this.world.globalY(localX, localY);
	}

	@Override
	public final void close()
	{
		if (this.closed)
			return;
		this.closed = true;
		@Nullable GuiDocument owner = this.document;
		this.document = null;
		if (owner != null)
		{
			owner.invalidate();
			owner.animations().
					cancel(this.x, this.y, this.width, this.height, this.scaleX, this.scaleY, this.rotation, this.alpha);
		}
		this.x.cancelAnimation();
		this.y.cancelAnimation();
		this.width.cancelAnimation();
		this.height.cancelAnimation();
		this.scaleX.cancelAnimation();
		this.scaleY.cancelAnimation();
		this.rotation.cancelAnimation();
		this.alpha.cancelAnimation();
		this.effects.clear();
		this.effectSnapshot = null;
		try
		{
			if (this.parent != null)
				this.parent.remove(this);
		}
		finally
		{
			try
			{
				if (owner != null)
					owner.validatePointerState();
			}
			finally
			{
				onClose();
			}
		}
	}

	protected void onClose()
	{
	}
}
