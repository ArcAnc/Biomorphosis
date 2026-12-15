/**
 * @author ArcAnc
 * Created at: 02.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book_data.page.component.recipes;

import com.arcanc.biomorphosis.api.book.recipe.RecipeRenderer;
import com.arcanc.biomorphosis.content.book_data.page.component.AbstractPageComponent;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SRecipeRequest;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

import java.awt.*;
import java.util.*;

public class AbstractRecipeComponent extends AbstractPageComponent
{
	private static final long REQUEST_TIMEOUT_MS = 5_000;

	private final ResourceLocation location;
	private final RecipeType<?> expectedType;
	private long requestDeadline;
	private @Nullable RecipeRenderer renderer;
	private @Nullable Recipe<?> recipe;
	private boolean warnedMissing;
	private boolean rendererResolved;

	private AbstractRecipeComponent(ResourceLocation recipeType, ResourceLocation location)
	{
		super(0, 0, 107, 11, Component.empty());
		this.location = location;
		ResourceLocation registeredType = recipeType.equals(Database.mineRl("crafting_shaped")) ||
				recipeType.equals(Database.mineRl("crafting_shapeless")) ? Database.mineRl("crafting") : recipeType;
		ClientPacketListener connection = RenderHelper.mc().getConnection();
		if (connection == null)
			throw new IllegalStateException("Recipe preview requires a client connection");

		this.expectedType = connection.registryAccess().
				lookupOrThrow(Registries.RECIPE_TYPE).
				getOrThrow(ResourceKey.create(Registries.RECIPE_TYPE, registeredType)).
				value();
		RecipeRenderer layout = RecipeRenderCache.getRenderer(this.expectedType).orElseThrow(
				() -> new IllegalArgumentException("No renderer for recipe type " + registeredType));
		setSize(layout.getWidth(), layout.getHeight());

		this.recipe = connection.getRecipeManager().byKey(location).map(RecipeHolder :: value).orElse(null);
		if (this.recipe == null)
			this.recipe = RecipeCache.getRecipe(location).orElse(null);
	}

	public static AbstractRecipeComponent createRecipeComponent(ResourceLocation recipeType, ResourceLocation location)
	{
		return new AbstractRecipeComponent(recipeType, location);
	}

	@Override
	public boolean updatesContinuously()
	{
		return !this.warnedMissing || this.renderer != null ||
				this.recipe == null && RecipeCache.getRecipe(this.location).isPresent();
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks)
	{
		if (this.recipe == null)
			this.recipe = RecipeCache.getRecipe(this.location).orElse(null);
		if (this.recipe == null)
		{
			long now = Util.getMillis();
			if (this.requestDeadline == 0)
			{
				this.requestDeadline = now;
				if (RenderHelper.mc().getConnection() != null)
				{
					NetworkEngine.sendToServer(new C2SRecipeRequest(this.location));
					this.requestDeadline += REQUEST_TIMEOUT_MS;
				}
			}
			if (now < this.requestDeadline)
				renderStatus(graphics, "Loading recipe…");
			else
				renderUnavailable(graphics);
			return;
		}
		renderRecipe(graphics, mouseX, mouseY, partialTicks);
	}

	protected void renderRecipe(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks)
	{
		if (!this.rendererResolved)
		{
			this.rendererResolved = true;
			if (this.recipe != null && this.recipe.getType() == this.expectedType)
				this.renderer = RecipeRenderCache.getRenderer(this.expectedType).map(RecipeRenderer :: createForComponent).orElse(null);
		}
		if (this.renderer != null && this.recipe != null)
			this.renderer.renderRecipe(this.recipe, getX(), getY(), graphics, mouseX, mouseY, partialTicks);
		else
			renderUnavailable(graphics);
	}

	private void renderUnavailable(GuiGraphics graphics)
	{
		if (!this.warnedMissing)
		{
			Database.LOGGER.warn("Book recipe preview unavailable: {}", this.location);
			this.warnedMissing = true;
		}
		renderStatus(graphics, "Recipe unavailable");
	}

	private void renderStatus(GuiGraphics graphics, String label)
	{
		graphics.drawWordWrap(RenderHelper.mc().font, Component.literal(label), getX(), getY(), getWidth(), Color.black.getRGB());
	}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput)
    {

    }

    public static final class RecipeCache
    {
		private static final Map<Connection, Map<ResourceLocation, Recipe<?>>> CACHED_RECIPES = new WeakHashMap<>();

		public static void storeRecipe(Connection connection, ResourceLocation id, Recipe<?> recipe)
		{
			Map<ResourceLocation, Recipe<?>> recipes = CACHED_RECIPES.computeIfAbsent(connection, key -> new LinkedHashMap<>(16, 0.75f, true));
			recipes.put(id, recipe);
			if (recipes.size() > 256)
				recipes.remove(recipes.keySet().iterator().next());
		}

		public static void invalidate()
		{
			CACHED_RECIPES.clear();
		}

		public static Optional<Recipe<?>> getRecipe(ResourceLocation id)
		{
			ClientPacketListener connection = RenderHelper.mc().getConnection();
			if (connection == null)
				return Optional.empty();
			return Optional.ofNullable(CACHED_RECIPES.getOrDefault(connection.getConnection(), Map.of()).get(id));
		}
	}

    public static final class RecipeRenderCache
    {
        private final static Map<RecipeType<?>, RecipeRenderer> CACHED_RENDERERS = new HashMap<>();

        public static void addNewRenderer(RecipeType<?> type, RecipeRenderer renderer)
        {
            CACHED_RENDERERS.putIfAbsent(type, renderer);
        }

        public static Optional<RecipeRenderer> getRenderer(RecipeType<?> type)
        {
            return Optional.ofNullable(CACHED_RENDERERS.get(type));
        }
    }
}
