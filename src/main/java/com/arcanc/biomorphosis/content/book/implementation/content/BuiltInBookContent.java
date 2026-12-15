/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.implementation.content;

import com.arcanc.biomorphosis.content.book.api.content.BookContentType;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.registry.BookContentRegistry;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

public final class BuiltInBookContent
{
	public static final BookContentType<BookTextContent> TEXT = new BookContentType<>(BookTextContent.TYPE, BookTextContent.class,
			args -> new BookTextContent(Component.literal(arguments(args, 1).getFirst())));
	public static final BookContentType<Item> ITEM = descriptor("item", Item.class, Item :: new);
	public static final BookContentType<Block> BLOCK = descriptor("block", Block.class, Block :: new);
	public static final BookContentType<Entity> ENTITY = descriptor("entity", Entity.class, Entity :: new);
	public static final BookContentType<Multiblock> MULTIBLOCK = descriptor("multiblock", Multiblock.class, Multiblock :: new);
	public static final BookContentType<Tag> TAG = new BookContentType<>(Database.rl("tag"), Tag.class, args ->
	{
		arguments(args, 2);
		return new Tag(args.getFirst(), id(args.get(1)));
	});
	public static final BookContentType<Recipe> RECIPE = new BookContentType<>(Database.rl("recipe"), Recipe.class, args ->
	{
		arguments(args, 2);
		return new Recipe(id(args.getFirst()), id(args.get(1)));
	});
	public static final BookContentType<Link> LINK = new BookContentType<>(Database.rl("link"), Link.class, args ->
	{
		if (args.size() != 2 && args.size() != 3)
			throw new IllegalArgumentException("Expected a destination kind, ID and optional label");
		boolean chapter = switch (args.getFirst())
		{
			case "chapter" -> true;
			case "entry" -> false;
			default -> throw new IllegalArgumentException("Unknown link destination " + args.getFirst());
		};
		ResourceLocation target = id(args.get(1));
		return new Link(chapter, target, Component.literal(args.size() == 3 && !args.get(2).isBlank() ? args.get(2) : target.toString()));
	});

	private BuiltInBookContent()
	{
	}

	public static void register(BookContentRegistry registry)
	{
		List.of(TEXT, ITEM, BLOCK, ENTITY, MULTIBLOCK, TAG, RECIPE, LINK).forEach(registry :: register);
	}

	private static <T extends IBookContent> BookContentType<T> descriptor(String path, Class<T> dataClass,
																		 Function<ResourceLocation, T> constructor)
	{
		return new BookContentType<>(Database.rl(path), dataClass, args -> constructor.apply(id(arguments(args, 1).getFirst())));
	}

	private static List<String> arguments(List<String> args, int count)
	{
		if (args.size() != count)
			throw new IllegalArgumentException("Expected " + count + " markup arguments");
		return args;
	}

	private static ResourceLocation id(String value)
	{
		ResourceLocation id = ResourceLocation.parse(value);
		if (id.getPath().isEmpty())
			throw new IllegalArgumentException("Empty resource ID");
		return id;
	}

	public record Item(ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return ITEM.id();
		}
	}

	public record Block(ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return BLOCK.id();
		}
	}

	public record Entity(ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return ENTITY.id();
		}
	}

	public record Multiblock(ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return MULTIBLOCK.id();
		}
	}

	public record Tag(String registry, ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return TAG.id();
		}
	}

	public record Recipe(ResourceLocation recipeType, ResourceLocation id) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return RECIPE.id();
		}
	}

	public record Link(boolean chapter, ResourceLocation target, Component label) implements IBookContent
	{
		@Override
		public ResourceLocation type()
		{
			return LINK.id();
		}

		@Override
		public List<Component> searchableText()
		{
			return List.of(this.label);
		}
	}
}
