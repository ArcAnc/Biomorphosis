/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SwarmSquadCommands
{
	private SwarmSquadCommands()
	{
	}

	public static void register(RegisterCommandsEvent event)
	{
		event.getDispatcher().register(Commands.literal("squad").
				requires(source -> source.getEntity() instanceof ServerPlayer).
				then(Commands.literal("control").executes(SwarmSquadCommands :: showControl)));
	}

	private static int showControl(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		CommandSourceStack source = context.getSource();
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.serverLevel();
		SwarmArmy.Budget budget = SwarmArmy.get(level).budget(level, player.getUUID());
		source.sendSuccess(() -> Component.translatable(
				budget.overLimit() ? Database.SquadControl.CONTROL_OVER_LIMIT : Database.SquadControl.CONTROL,
				budget.used(), budget.limit()), false);
		return 1;
	}
}
