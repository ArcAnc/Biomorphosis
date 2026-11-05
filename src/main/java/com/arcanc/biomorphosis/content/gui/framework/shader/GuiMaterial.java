/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */
package com.arcanc.biomorphosis.content.gui.framework.shader;

import com.arcanc.biomorphosis.content.gui.framework.effect.EffectParameters;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public interface GuiMaterial
{
	int BREATHING = 1, MUSCLE = 2, RIPPLE = 4, ALL_EFFECTS = 7;

	enum Blend
	{
		TRANSLUCENT, OPAQUE, ADDITIVE
	}

	ResourceLocation texture();

	@Nullable
	ShaderInstance shader();

	default Blend blend()
	{
		return Blend.TRANSLUCENT;
	}

	default int supportedEffects()
	{
		return ALL_EFFECTS;
	}

	default VertexFormat format()
	{
		return DefaultVertexFormat.POSITION_TEX_COLOR;
	}

	default void upload(ShaderInstance shader, EffectParameters parameters)
	{
	}
}
