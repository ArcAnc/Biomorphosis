/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.integration.client;

import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.book.api.presentation.BookPresentationContext;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookHost;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookPresentation;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiAnchor;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiInstance;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiManager;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.CurvedSurface;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.GuiSurface;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class WorldBookHost implements IBookHost
{
	private final WorldGuiManager manager;
	private final WorldGuiInstance instance;
	private final IBookPresentation presentation;
	private boolean closing;

	private WorldBookHost(WorldGuiManager manager, WorldGuiInstance instance, IBookPresentation presentation)
	{
		this.manager = manager;
		this.instance = instance;
		this.presentation = presentation;
	}

	public static WorldBookHost open(IBookSession session, IBookPresentation presentation, ResourceKey<Level> dimension,
									 WorldGuiAnchor anchor, GuiSurface surface, int width, int height)
	{
		return open(session, presentation, dimension, anchor, surface, width, height, false);
	}

	public static WorldBookHost openMembrane(IBookSession session, IBookPresentation presentation, ResourceKey<Level> dimension,
											 WorldGuiAnchor anchor, CurvedSurface surface, int width, int height)
	{
		return open(session, presentation, dimension, anchor, surface, width, height, true);
	}

	private static WorldBookHost open(IBookSession session, IBookPresentation presentation, ResourceKey<Level> dimension,
									  WorldGuiAnchor anchor, GuiSurface surface, int width, int height, boolean membrane)
	{
		WorldGuiManager manager = WorldGuiManager.get();
		GuiDocument document = createDocument(session, presentation, width, height);
		try
		{
			WorldGuiInstance instance = new WorldGuiInstance(dimension, document, surface, anchor,
					(int) Math.min(2L * width, 4096), (int) Math.min(2L * height, 4096));
			try
			{
				if (membrane && surface instanceof CurvedSurface curved)
					instance.membrane(curved, document.root()).open();
				manager.add(instance);
				return new WorldBookHost(manager, instance, presentation);
			}
			catch (RuntimeException | Error failure)
			{
				instance.close();
				throw failure;
			}
		}
		catch (RuntimeException | Error failure)
		{
			document.close();
			throw failure;
		}
	}

	private static GuiDocument createDocument(IBookSession session, IBookPresentation presentation, int width, int height)
	{
		try
		{
			GuiDocument document = presentation.create(session, new BookPresentationContext(width, height, false));
			document.onClose(session :: close);
			return document;
		}
		catch (RuntimeException | Error failure)
		{
			session.close();
			throw failure;
		}
	}

	public WorldGuiInstance instance()
	{
		return this.instance;
	}

	@Override
	public GuiDocument document()
	{
		return this.instance.document();
	}

	public void dismiss()
	{
		if (this.closing || this.instance.closed())
			return;
		if (!document().enabled())
		{
			close();
			return;
		}
		this.closing = true;
		this.instance.interactive(false);
		this.presentation.closing(document(), this :: close);
	}

	@Override
	public void close()
	{
		this.manager.remove(this.instance);
	}
}
