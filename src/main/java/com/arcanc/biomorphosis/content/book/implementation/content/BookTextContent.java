/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.content;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record BookTextContent(Component text, boolean markup) implements IBookContent
{
	public static final ResourceLocation TYPE = Database.rl("text");

	public BookTextContent(Component text)
	{
		this(text, false);
	}

	@Override
	public ResourceLocation type()
	{
		return TYPE;
	}

	@Override
	public List<Component> searchableText()
	{
		return List.of(this.text);
	}
}
