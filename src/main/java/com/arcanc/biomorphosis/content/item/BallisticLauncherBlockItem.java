/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BallisticOrganRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public final class BallisticLauncherBlockItem extends TransportOrganBlockItem
{
	public BallisticLauncherBlockItem(Block block, Properties properties, boolean addToCreative)
	{
		super(block, properties, addToCreative, BioBallisticOrganBlockEntity.LAUNCHER_IDLE);
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	protected PModelData model()
	{
		return BallisticOrganRenderer.LAUNCHER;
	}
}
