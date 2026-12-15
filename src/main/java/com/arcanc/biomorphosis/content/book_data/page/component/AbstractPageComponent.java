/**
 * @author ArcAnc
 * Created at: 02.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

public abstract class AbstractPageComponent extends AbstractWidget
{
	public AbstractPageComponent(int x, int y, int width, int height, Component message)
	{
		super(x, y, width, height, message);
	}

	public boolean acceptsInput()
	{
		return false;
	}

	public boolean updatesContinuously()
	{
		return false;
	}
}
