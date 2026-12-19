/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block;

import com.arcanc.biomorphosis.util.Database;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

public class BioStairBlock extends StairBlock
{
	public BioStairBlock(BlockState baseState, Properties properties)
	{
		super(baseState, properties);
	}


	@Override
	public String getDescriptionId()
	{
		if (this.descriptionId == null)
			this.descriptionId = Database.blockDescriptionKey(this);
		return this.descriptionId;
	}
}
