/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.model;

import com.arcanc.biomorphosis.content.registration.ItemReg;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import org.jetbrains.annotations.Nullable;

public final class ResidueCapsuleModel extends BakedModelWrapper<BakedModel>
{
	private static final DynamicFluidContainerModel.Colors COLORS = new DynamicFluidContainerModel.Colors();
	private final ItemOverrides overrides;

	public ResidueCapsuleModel(BakedModel model)
	{
		super(model);
		this.overrides = new ItemOverrides()
		{
			@Override
			@Nullable
			public BakedModel resolve(BakedModel original, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed)
			{
				return model.getOverrides().resolve(model, renderStack(stack), level, entity, seed);
			}
		};
	}

	private static ItemStack renderStack(ItemStack stack)
	{
		return stack.transmuteCopy(ItemReg.FLUID_CAPSULE.get(), 1);
	}

	public static int color(ItemStack stack, int tintIndex)
	{
		return tintIndex == 1 ? COLORS.getColor(renderStack(stack), tintIndex) : 0xFFFFFFFF;
	}

	@Override
	public ItemOverrides getOverrides()
	{
		return this.overrides;
	}
}
