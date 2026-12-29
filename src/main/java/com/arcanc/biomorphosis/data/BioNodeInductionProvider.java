/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.transport.vessel.NodeInduction;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

public final class BioNodeInductionProvider extends BioRegistryData
{
	private final Entries<NodeInduction> inductions = entries(NodeInduction.KEY);

	@Override
	protected void addContent()
	{
		this.inductions.add(NodeInduction.SPLEEN, new NodeInduction(Ingredient.of(Items.CHEST), NodeInduction.SPLEEN));
	}
}
