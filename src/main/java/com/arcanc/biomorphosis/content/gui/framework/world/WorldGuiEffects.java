/**
 * @author ArcAnc
 * Created at: 03.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.world;

import com.arcanc.biomorphosis.content.gui.framework.effect.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class WorldGuiEffects implements AutoCloseable
{
	public static final float MAX_RELIEF = 0.02f;
	private final List<GuiEffect> effects = new ArrayList<>();
	private final EffectParameters parameters = new EffectParameters();
	private float relief = 0.012f;
	private boolean closed;

	public <T extends GuiEffect> T add(T effect)
	{
		Objects.requireNonNull(effect);
		if (this.closed)
			throw new IllegalStateException("World GUI effects are closed");
		if (this.effects.contains(effect))
			return effect;
		int limit = effect instanceof BreathingEffect ? EffectParameters.MAX_BREATHING : effect instanceof MuscleContractionEffect ? EffectParameters.MAX_MUSCLES : effect instanceof RippleEffect ? EffectParameters.MAX_RIPPLES / 4 : 0;
		int count = 0;
		for (GuiEffect existing : this.effects)
			if (existing.getClass() == effect.getClass())
				count++;
		if (count >= limit)
			throw new IllegalArgumentException("Unsupported effect or world material effect capacity exceeded");
		this.effects.add(effect);
		return effect;
	}

	public void remove(GuiEffect effect)
	{
		this.effects.remove(effect);
	}

	public float relief()
	{
		return this.relief;
	}

	public void relief(float fraction)
	{
		if (! Float.isFinite(fraction) || fraction < 0 || fraction > MAX_RELIEF)
			throw new IllegalArgumentException("Normal relief must be in [0, 0.02]");
		this.relief = fraction;
	}

	void update(double delta, long frame)
	{
		for (GuiEffect effect : this.effects)
			if (effect.enabled())
				effect.advance(delta, frame);
	}

	public EffectParameters parameters()
	{
		this.parameters.clear();
		for (GuiEffect effect : this.effects)
			if (effect.enabled())
				effect.apply(this.parameters);
		return this.parameters;
	}

	@Override
	public void close()
	{
		this.closed = true;
		this.effects.clear();
		this.parameters.clear();
	}
}
