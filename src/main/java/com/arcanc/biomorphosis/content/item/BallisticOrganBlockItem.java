/**
 * @author ArcAnc
 * Created at: 18.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.animatable.PItemAnimatable;
import com.arcanc.pulselib.content.animatable.singleton.SingletonAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.content.renderer.PItemRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.util.PRenderTypes;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public abstract class BallisticOrganBlockItem extends BioBaseBlockItem implements PItemAnimatable<BallisticOrganBlockItem>
{
	private final PRawAnimation idle;

	protected BallisticOrganBlockItem(Block block, Properties properties, boolean addToCreative, PRawAnimation idle)
	{
		super(block, properties, addToCreative);
		this.idle = idle;
	}

	@OnlyIn(Dist.CLIENT)
	protected abstract PModelData model();

	@Override
	@OnlyIn(Dist.CLIENT)
	public BlockEntityWithoutLevelRenderer getPulseItemRenderer()
	{
		return new PItemRenderer<BallisticOrganBlockItem>(model(),
				PRenderTypes.RenderTypeProvider :: trianglesCutout,
				RenderHelper.mc().getBlockEntityRenderDispatcher(),
				RenderHelper.mc().getEntityModels())
		{
		};
	}

	@Override
	public PAnimationManager<BallisticOrganBlockItem> getAnimationManager(AnimManagerKey key)
	{
		return SingletonAnimationManager.getManager(key, this);
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<BallisticOrganBlockItem> registrar)
	{
		registrar.add(() -> state ->
		{
			state.controller().play(this.idle);
			return state.controller().getState();
		});
	}
}
