/**
 * @author ArcAnc
 * Created at: 15.01.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;


import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockChrysalisRenderer;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.animatable.PItemAnimatable;
import com.arcanc.pulselib.content.animatable.singleton.SingletonAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.content.renderer.PItemRenderer;
import com.arcanc.pulselib.util.PRenderTypes;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class MultiblockChrysalisBlockItem extends BioBaseBlockItem implements PItemAnimatable<MultiblockChrysalisBlockItem>
{
	private static final PRawAnimation IDLE = PRawAnimation.begin().thenLoop("idle").build();
	
	public MultiblockChrysalisBlockItem(Block block, Properties properties, boolean addToCreative)
	{
		super(block, properties, addToCreative);
	}
	
	@OnlyIn(Dist.CLIENT)
	@Override
	public BlockEntityWithoutLevelRenderer getPulseItemRenderer()
	{
		return new Renderer(
				RenderHelper.mc().getBlockEntityRenderDispatcher(),
				RenderHelper.mc().getEntityModels());
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<MultiblockChrysalisBlockItem> registrar)
	{
		registrar.add(() -> state ->
		{
			state.controller().play(IDLE);
			return state.controller().getState();
		});
	}
	
	@Override
	public PAnimationManager<MultiblockChrysalisBlockItem> getAnimationManager(AnimManagerKey key)
	{
		return SingletonAnimationManager.getManager(key, this);
	}
	
	private static class Renderer extends PItemRenderer<MultiblockChrysalisBlockItem>
	{
		private Renderer(BlockEntityRenderDispatcher blockEntityRenderDispatcher,
		                EntityModelSet entityModelSet)
		{
			super(MultiblockChrysalisRenderer.MORPHED,
					PRenderTypes.RenderTypeProvider :: trianglesTranslucent,
					blockEntityRenderDispatcher,
					entityModelSet);
		}
	}
}
