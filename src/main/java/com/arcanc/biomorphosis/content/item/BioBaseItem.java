/**
 * @author ArcAnc
 * Created at: 28.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.content.gui.component.tooltip.ICustomTooltip;
import com.arcanc.biomorphosis.content.gui.component.tooltip.StyleData;
import com.arcanc.biomorphosis.content.gui.component.tooltip.TooltipData;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.world.item.Item;

public class BioBaseItem extends Item implements ItemInterfaces.IMustAddToCreativeTab, ICustomTooltip
{
    public static final StyleData STYLE = new StyleData(true, (player, stack) -> new TooltipData(
            true,
            Database.GUI.Textures.Tooltip.TOOLTIP_BACKGROUND,
            Database.GUI.Textures.Tooltip.TOOLTIP_DECORATIONS,
            true));

    public BioBaseItem(Properties properties)
    {
        super(properties);
    }

	@Override
	protected String getOrCreateDescriptionId()
	{
		if (this.descriptionId == null)
			this.descriptionId = Database.itemDescriptionKey(this);
		return this.descriptionId;
	}

    @Override
    public StyleData getStyle()
    {
        return STYLE;
    }
}
