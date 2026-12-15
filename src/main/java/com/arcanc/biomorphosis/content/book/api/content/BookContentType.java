/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.api.content;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

public record BookContentType<T extends IBookContent>(ResourceLocation id, Class<T> dataClass,
													 Function<List<String>, T> decoder)
{
	public T decode(List<String> arguments)
	{
		T content = this.decoder.apply(arguments);
		if (!this.id.equals(content.type()))
			throw new IllegalArgumentException("Decoder returned " + content.type() + " for type " + this.id);
		return content;
	}
}
