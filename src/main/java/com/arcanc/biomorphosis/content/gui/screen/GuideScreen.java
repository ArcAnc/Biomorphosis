/**
 * @author ArcAnc
 * Created at: 26.01.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.screen;

import com.arcanc.biomorphosis.content.book.api.navigation.BookPosition;
import com.arcanc.biomorphosis.content.book.api.navigation.IBookSession;
import com.arcanc.biomorphosis.content.book.biomorphosis.BiomorphosisWiki;
import com.arcanc.biomorphosis.content.book.integration.client.BookContentPresentation;
import com.arcanc.biomorphosis.content.book.integration.client.ScreenBookHost;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.RegistryAccess;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class GuideScreen extends ScreenBookHost
{
	private static final Map<ClientPacketListener, BookPosition> BOOKMARKS = new WeakHashMap<>();

	public GuideScreen()
	{
		this(RenderHelper.mc().getConnection());
	}

	private GuideScreen(@Nullable ClientPacketListener connection)
	{
		this(connection, BiomorphosisWiki.session(connection == null ? RegistryAccess.EMPTY : connection.registryAccess(),
				Optional.ofNullable(connection == null ? null : BOOKMARKS.get(connection))));
	}

	private GuideScreen(@Nullable ClientPacketListener connection, IBookSession session)
	{
		super(session, BiomorphosisWiki.presentation(RenderHelper.mc().font, new BookContentPresentation()));
		if (connection != null)
			document().onClose(() -> session.position().ifPresent(position -> BOOKMARKS.put(connection, position)));
	}
}
