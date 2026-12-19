/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.UUID;

public final class PeristalticEvents
{
	private PeristalticEvents()
	{
	}

	public static void register(final IEventBus modEventBus)
	{
		NeoForge.EVENT_BUS.addListener(PeristalticEvents :: tick);
		NeoForge.EVENT_BUS.addListener(PeristalticEvents :: unload);
		NeoForge.EVENT_BUS.addListener(PeristalticEvents :: chunkLoad);
		NeoForge.EVENT_BUS.addListener(PeristalticEvents :: chunkUnload);
	}
	
	private static void tick(LevelTickEvent.Post event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			PeristalticNetwork.get(level).tick();
	}

	private static void unload(LevelEvent.Unload event)
	{
		if (event.getLevel() instanceof ServerLevel level)
			PeristalticNetwork.unload(level);
	}

	private static void chunkLoad(ChunkEvent.Load event)
	{
		changeChunk(event, true);
	}

	private static void chunkUnload(ChunkEvent.Unload event)
	{
		changeChunk(event, false);
	}

	private static void changeChunk(ChunkEvent event, boolean load)
	{
		if (event.getLevel() instanceof ServerLevel level)
		{
			long chunk = event.getChunk().getPos().toLong();
			level.getServer().execute(() -> PeristalticNetwork.chunkChanged(level, chunk, load));
		}
	}

	public static void commands(RegisterCommandsEvent event)
	{
		event.getDispatcher().register(Commands.literal(Database.Transport.PERISTALTIC_COMMAND).
				requires(source -> source.hasPermission(2)).
				then(Commands.literal("orders").executes(context -> inspectOrders(context.getSource()))).
				then(Commands.literal("held").executes(context -> inspectHeld(context.getSource()))).
				then(Commands.literal("remove").then(Commands.argument("order", UuidArgument.uuid()).executes(context ->
				{
					UUID id = UuidArgument.getUuid(context, "order");
					CommandSourceStack source = context.getSource();
					return result(source, id, PeristalticNetwork.get(source.getLevel()).removeOrder(id));
				}))).
				then(Commands.literal("recover").then(Commands.argument("cargo", UuidArgument.uuid()).
						then(Commands.argument("position", BlockPosArgument.blockPos()).
								then(Commands.argument("face", StringArgumentType.word()).executes(context ->
										recover(context.getSource(), UuidArgument.getUuid(context, "cargo"),
												BlockPosArgument.getLoadedBlockPos(context, "position"),
												StringArgumentType.getString(context, "face"))))))));
	}

	private static int inspectOrders(CommandSourceStack source)
	{
		var orders = PeristalticNetwork.get(source.getLevel()).orders();
		source.sendSuccess(() -> Component.translatable(Database.GUI.Peristalsis.COUNT, orders.size()), false);
		for (var order : orders)
			source.sendSuccess(() -> Component.translatable(Database.GUI.Peristalsis.ORDER, order.id().toString(), describe(order.source()),
					describe(order.destination()), order.paused(), order.shipments()), false);
		return orders.size();
	}

	private static String describe(BlockTransportEndpoint endpoint)
	{
		return endpoint.block().pos().toShortString() + " " + endpoint.side().getName();
	}

	private static int inspectHeld(CommandSourceStack source)
	{
		var cargoes = PeristalticNetwork.get(source.getLevel()).heldCargo();
		source.sendSuccess(() -> Component.translatable(Database.GUI.Peristalsis.COUNT, cargoes.size()), false);
		for (var cargo : cargoes)
			source.sendSuccess(() -> Component.translatable(Database.GUI.Peristalsis.HELD, cargo.id().toString(), cargo.resource().amount(),
					cargo.resource().variant().toString(), BlockPos.containing(cargo.position().position()).toShortString()), false);
		return cargoes.size();
	}

	private static int recover(CommandSourceStack source, UUID id, BlockPos pos, String side)
	{
		Direction face = Direction.byName(side);
		var network = PeristalticNetwork.get(source.getLevel());
		var cargo = network.cargo(id);
		if (face == null || cargo.isEmpty())
			return result(source, id, false);
		GlobalPos block = GlobalPos.of(source.getLevel().dimension(), pos);
		var type = cargo.get().resource().type();
		if (type == TransportRegistries.ITEM.get())
			return result(source, id, network.recover(id, BlockTransportEndpoint.items(block, face)));
		if (type == TransportRegistries.FLUID.get())
			return result(source, id, network.recover(id, BlockTransportEndpoint.fluids(block, face)));
		return result(source, id, false);
	}

	private static int result(CommandSourceStack source, UUID id, boolean success)
	{
		if (success)
			source.sendSuccess(() -> Component.translatable(Database.GUI.Peristalsis.CHANGE_RESULT, id.toString()), true);
		else
			source.sendFailure(Component.translatable(Database.GUI.Peristalsis.CHANGE_FAILED, id.toString()));
		return success ? 1 : 0;
	}
}
