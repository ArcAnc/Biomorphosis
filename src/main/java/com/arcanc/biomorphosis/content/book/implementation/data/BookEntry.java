/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.data;

import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.data.IBookEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public record BookEntry(ResourceLocation id, ResourceLocation chapterId, Component title, Optional<Component> icon,
						List<? extends IBookContent> content, List<String> tags, String author, int weight) implements IBookEntry
{
	public BookEntry
	{
		content = List.copyOf(content);
		tags = List.copyOf(tags);
	}
}
