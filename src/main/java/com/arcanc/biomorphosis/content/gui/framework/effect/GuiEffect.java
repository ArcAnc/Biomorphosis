/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.effect;

public abstract class GuiEffect
{
	private boolean enabled = true;
	private long lastFrame = Long.MIN_VALUE;

	public final boolean enabled()
	{
		return this.enabled;
	}

	public final GuiEffect enabled(boolean enabled)
	{
		this.enabled = enabled;
		return this;
	}

	public final void advance(double delta, long frame)
	{
		if (this.lastFrame != frame)
		{
			this.lastFrame = frame;
			update(delta);
		}
	}

	protected abstract void update(double delta);

	/**
	 * Custom effects may override this and explicitly invalidate their component for static changes.
	 */
	public boolean animated()
	{
		return true;
	}

	public abstract void apply(EffectParameters parameters);
}
