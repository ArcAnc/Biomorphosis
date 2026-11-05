/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.shader;

import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class GuiMaterials
{
	private GuiMaterials()
	{
	}

	public static GuiMaterial organic(ResourceLocation texture)
	{
		return new Material(texture, GuiShaders :: organic, GuiMaterial.ALL_EFFECTS);
	}

	public static GuiMaterial breathing(ResourceLocation texture)
	{
		return new Material(texture, GuiShaders :: breathing, GuiMaterial.BREATHING);
	}

	public static GuiMaterial flat(ResourceLocation texture)
	{
		return new Material(texture, () -> null, 0);
	}

	private record Material(ResourceLocation texture, Supplier<@Nullable ShaderInstance> program,
			int supportedEffects) implements GuiMaterial
	{
		@Override
		@Nullable
		public ShaderInstance shader()
		{
			return this.program.get();
		}
	}
}
