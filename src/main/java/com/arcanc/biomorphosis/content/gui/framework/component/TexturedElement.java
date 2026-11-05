/**
 * @author ArcAnc
 * Created at: 04.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import com.arcanc.biomorphosis.content.gui.framework.effect.DeformationSpace;
import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiMaterial;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiMaterials;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;


public class TexturedElement extends GuiContainer
{
	private GuiMaterial material;
	private GuiMesh.Resolution resolution = GuiMesh.Resolution.MEDIUM;
	private GuiMesh.Uv uv = GuiMesh.Uv.FULL;
	private @Nullable DeformationSpace space;
	private float offsetX, offsetY;
	private int tint = - 1;

	public TexturedElement(ResourceLocation texture, double width, double height)
	{
		super(width, height);
		this.material = GuiMaterials.organic(texture);
	}

	public TexturedElement material(GuiMaterial material)
	{
		this.material = Objects.requireNonNull(material);
		invalidate();
		return this;
	}

	public TexturedElement meshResolution(int horizontal, int vertical)
	{
		return meshResolution(new GuiMesh.Resolution(horizontal, vertical));
	}

	public TexturedElement meshResolution(GuiMesh.Resolution resolution)
	{
		this.resolution = Objects.requireNonNull(resolution);
		invalidate();
		return this;
	}

	public TexturedElement uv(GuiMesh.Uv uv)
	{
		this.uv = Objects.requireNonNull(uv);
		invalidate();
		return this;
	}

	public TexturedElement tint(int argb)
	{
		this.tint = argb;
		invalidate();
		return this;
	}

	public TexturedElement deformationSpace(@Nullable DeformationSpace space, float offsetX, float offsetY)
	{
		if (! Float.isFinite(offsetX) || ! Float.isFinite(offsetY))
			throw new IllegalArgumentException("Invalid domain offset");
		this.space = space;
		this.offsetX = offsetX;
		this.offsetY = offsetY;
		invalidate();
		return this;
	}

	@Override
	protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
	{
		context.renderer().
				draw(graphics, this.material, this.resolution, this.uv, this.width.floatValue(), this.height.floatValue(), this.tint, opacity, this.parameters, this.offsetX, this.offsetY, this.space == null ? this.width.floatValue() : this.space.width(), this.space == null ? this.height.floatValue() : this.space.height());
	}
}
