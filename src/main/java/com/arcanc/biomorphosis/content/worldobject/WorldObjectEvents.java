/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;

public final class WorldObjectEvents
{
	private WorldObjectEvents()
	{
	}

	public static void register(final IEventBus bus)
	{
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: levelLoad);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: levelUnload);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: tick);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: chunkLoad);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: chunkUnload);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: sent);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: unwatch);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: logout);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: changeDimension);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: respawn);
	}
	
	private static void levelLoad(LevelEvent.Load event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			WorldObjectManager.get(level);
	}

	private static void levelUnload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			WorldObjectManager.unload(level);
	}

	private static void tick(LevelTickEvent.Post event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			WorldObjectManager.get(level).tick();
	}

	private static void chunkLoad(ChunkEvent.Load event)
	{
		if (event.getLevel() instanceof ServerLevel level)
		{
			long chunk = event.getChunk().getPos().toLong();
			level.getServer().execute(() ->
			{
				WorldObjectManager manager = WorldObjectManager.existing(level);
				if (manager != null)
					manager.chunkLoading(chunk);
			});
		}
	}

	private static void chunkUnload(ChunkEvent.Unload event)
	{
		if (event.getLevel() instanceof ServerLevel level)
		{
			long chunk = event.getChunk().getPos().toLong();
			level.getServer().execute(() ->
			{
				WorldObjectManager manager = WorldObjectManager.existing(level);
				if (manager != null)
					manager.chunkUnloading(chunk);
			});
		}
	}

	public static void blockChanged(ServerLevel level, BlockPos position)
	{
		WorldObjectManager manager = WorldObjectManager.existing(level);
		if (manager != null)
			manager.supportChanged(position);
	}

	private static void sent(ChunkWatchEvent.Sent event)
	{
		WorldObjectManager.get(event.getLevel()).watch(event.getPlayer(), event.getPos().toLong());
	}

	private static void unwatch(ChunkWatchEvent.UnWatch event)
	{
		WorldObjectManager manager = WorldObjectManager.existing(event.getLevel());
		if (manager != null)
			manager.unwatch(event.getPlayer(), event.getPos().toLong());
	}

	private static void logout(PlayerEvent.PlayerLoggedOutEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
			forget(player.serverLevel(), player);
	}

	private static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			ServerLevel previous = player.getServer().getLevel(event.getFrom());
			if (previous != null)
				forget(previous, player);
		}
	}

	private static void respawn(PlayerEvent.Clone event)
	{
		if (event.getOriginal() instanceof ServerPlayer original)
			forget(original.serverLevel(), original);
	}

	private static void forget(ServerLevel level, ServerPlayer player)
	{
		WorldObjectManager manager = WorldObjectManager.existing(level);
		if (manager != null)
			manager.forget(player);
	}

	public static void commands(RegisterCommandsEvent event)
	{
		event.getDispatcher().register(Commands.literal(Database.WorldObjects.COMMAND).
				requires(source -> source.hasPermission(2)).
				then(Commands.literal("inspect").
						then(Commands.argument("position", Vec3Argument.vec3()).executes(WorldObjectEvents :: inspect))));
	}

	private static int inspect(CommandContext<CommandSourceStack> context)
	{
		CommandSourceStack source = context.getSource();
		Vec3 position = Vec3Argument.getVec3(context, "position");
		List<WorldObjectSnapshot> matches = WorldObjectManager.get(source.getLevel()).query(new AABB(position, position).inflate(1));
		source.sendSuccess(() -> Component.translatable(Database.GUI.WorldObjects.INSPECT_COUNT, matches.size()), false);
		for (WorldObjectSnapshot snapshot : matches)
			source.sendSuccess(() -> Component.translatable(Database.GUI.WorldObjects.INSPECT_ENTRY, snapshot.id().toString(), snapshot.revision()), false);
		return matches.size();
	}
}
