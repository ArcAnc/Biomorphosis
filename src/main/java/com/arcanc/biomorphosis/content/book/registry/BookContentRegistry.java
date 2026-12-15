/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.registry;

import com.arcanc.biomorphosis.content.book.api.content.BookContentType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class BookContentRegistry
{
	private final Map<ResourceLocation, BookContentType<?>> types = new HashMap<>();

	public void register(BookContentType<?> type)
	{
		if (this.types.putIfAbsent(type.id(), type) != null)
			throw new IllegalArgumentException("Book content type already registered: " + type.id());
	}

	public @Nullable BookContentType<?> find(ResourceLocation id)
	{
		return this.types.get(id);
	}
}
