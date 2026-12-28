/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.network.packets.S2CVesselFlow.Appearance;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.MathHelper.ColorHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashMap;
import java.util.Map;

final class VesselResourceColors
{
	private static final TagKey<Item> LUMINOUS = TagKey.create(Registries.ITEM, Database.rl("transport/luminous"));
	private static final int WHITE = 0xffffffff;
	private static final int SAMPLES_PER_AXIS = 32;
	private static final Map<Appearance, Vector3fc> COLORS = new HashMap<>();

	private VesselResourceColors()
	{
	}

	static boolean luminous(Appearance appearance)
	{
		return appearance.type().equals(Database.Transport.ITEM) &&
				BuiltInRegistries.ITEM.get(appearance.variant()).builtInRegistryHolder().is(LUMINOUS);
	}

	static Vector3fc get(Appearance appearance)
	{
		return COLORS.computeIfAbsent(appearance, key ->
		{
			int color = color(key);
			return new Vector3f(linear(ColorHelper.red(color)), linear(ColorHelper.green(color)), linear(ColorHelper.blue(color)));
		});
	}

	static void clear()
	{
		COLORS.clear();
	}

	private static int color(Appearance appearance)
	{
		Minecraft game = RenderHelper.mc();
		if (appearance.type().equals(Database.Transport.ITEM))
		{
			ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(appearance.variant()));
			if (stack.isEmpty())
				return WHITE;

			BakedModel model = game.getItemRenderer().getItemModelShaper().getItemModel(stack);
			int tint = ColorHelper.opaque(game.getItemColors().getColor(stack, 0));
			return ColorHelper.multiply(average(model.getParticleIcon()), tint);
		}
		if (appearance.type().equals(Database.Transport.FLUID))
		{
			Fluid fluid = BuiltInRegistries.FLUID.get(appearance.variant());
			if (fluid == Fluids.EMPTY)
				return WHITE;

			FluidStack stack = new FluidStack(fluid, 1000);
			IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid);
			int tint = ColorHelper.opaque(extensions.getTintColor(stack));
			if (tint != WHITE)
				return tint;

			ResourceLocation texture = extensions.getStillTexture(stack);
			if (texture != null)
				return average(game.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture));
		}
		return WHITE;
	}

	private static int average(TextureAtlasSprite sprite)
	{
		SpriteContents contents = sprite.contents();
		if (contents.name().equals(MissingTextureAtlasSprite.getLocation()))
			return WHITE;

		NativeImage image = contents.getOriginalImage();
		int width = contents.width();
		int height = contents.height();
		int columns = image.getWidth() / width;
		int frame = contents.getUniqueFrames().findFirst().orElse(0);
		if (frame >= columns * (image.getHeight() / height))
			frame = 0;
		int startX = (frame % columns) * width;
		int startY = (frame / columns) * height;
		int strideX = Math.ceilDiv(width, SAMPLES_PER_AXIS);
		int strideY = Math.ceilDiv(height, SAMPLES_PER_AXIS);
		int red = 0;
		int green = 0;
		int blue = 0;
		int opacity = 0;
		for (int y = 0; y < height; y += strideY)
			for (int x = 0; x < width; x += strideX)
			{
				int pixel = image.getPixelRGBA(startX + x, startY + y);
				int alpha = FastColor.ABGR32.alpha(pixel);
				red += FastColor.ABGR32.red(pixel) * alpha;
				green += FastColor.ABGR32.green(pixel) * alpha;
				blue += FastColor.ABGR32.blue(pixel) * alpha;
				opacity += alpha;
			}
		return opacity == 0 ? WHITE : ColorHelper.color(red / opacity, green / opacity, blue / opacity);
	}

	private static float linear(int channel)
	{
		float value = channel / 255f;
		return value <= 0.04045f ? value / 12.92f : (float)Math.pow((value + 0.055f) / 1.055f, 2.4);
	}
}
