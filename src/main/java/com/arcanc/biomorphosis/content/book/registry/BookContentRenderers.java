/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.registry;

import com.arcanc.biomorphosis.content.book.api.content.BookContentContext;
import com.arcanc.biomorphosis.content.book.api.content.BookContentType;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.content.IBookContentRenderer;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Resolves content factories for one representation, such as a GUI document. */
public final class BookContentRenderers<V>
{
	private final Map<ResourceLocation, Binding<?, V>> renderers = new HashMap<>();
	private final Function<Component, V> fallback;

	public BookContentRenderers(Function<Component, V> fallback)
	{
		this.fallback = fallback;
	}

	public <T extends IBookContent> void register(BookContentType<T> type, IBookContentRenderer<T, V> renderer)
	{
		if (this.renderers.putIfAbsent(type.id(), new Binding<>(type.dataClass(), renderer)) != null)
			throw new IllegalArgumentException("Book content renderer already registered: " + type.id());
	}

	public V create(IBookContent content, BookContentContext context)
	{
		Binding<?, V> binding = this.renderers.get(content.type());
		try
		{
			if (binding == null)
				throw new IllegalArgumentException("No renderer registered");
			return binding.create(content, context);
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.warn("Cannot display book content {}: {}", content, exception.toString());
			return this.fallback.apply(Component.literal("[Unavailable: " + content.type().getPath() + "]"));
		}
	}

	private record Binding<T extends IBookContent, V>(Class<T> dataClass, IBookContentRenderer<T, V> renderer)
	{
		private V create(IBookContent content, BookContentContext context)
		{
			return this.renderer.create(this.dataClass.cast(content), context);
		}
	}
}
