/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.UUID;

public final class BallisticCommands
{
	private BallisticCommands()
	{
	}

	public static void register(RegisterCommandsEvent event)
	{
		event.getDispatcher().register(Commands.literal("biomorphosis_ballistics").
				requires(source -> source.hasPermission(2)).
				then(Commands.literal("profile").then(Commands.argument("launcher", BlockPosArgument.blockPos()).
						then(Commands.argument("id", ResourceLocationArgument.id()).executes(context ->
						{
							var network = BallisticNetwork.get(context.getSource().getLevel());
							var pos = BlockPosArgument.getLoadedBlockPos(context, "launcher");
							var organ = network.organ(pos);
							var id = ResourceLocationArgument.getId(context, "id");
							if (!organ.velocity().map(velocity -> network.aim(pos, velocity, id)).
									orElseGet(() -> organ.receiver().filter(receiver -> network.configure(pos, receiver, id, organ.high())).isPresent()))
							{
								context.getSource().sendFailure(BioBallisticOrganBlock.message("profile_failed", id.toString()));
								return 0;
							}
							context.getSource().sendSuccess(() -> BioBallisticOrganBlock.message("profile", id.toString()), true);
							return 1;
						})))).
				then(Commands.literal("held").executes(context -> held(context.getSource()))).
				then(Commands.literal("recover").then(Commands.argument("cargo", UuidArgument.uuid()).
						then(Commands.argument("position", BlockPosArgument.blockPos()).
								then(Commands.argument("face", StringArgumentType.word()).executes(context ->
										recover(context.getSource(), UuidArgument.getUuid(context, "cargo"),
												BlockPosArgument.getLoadedBlockPos(context, "position"),
												StringArgumentType.getString(context, "face"))))))));
	}

	private static int held(CommandSourceStack source)
	{
		var cargoes = BallisticNetwork.get(source.getLevel()).held();
		for (var cargo : cargoes)
			source.sendSuccess(() -> BioBallisticOrganBlock.message("held", cargo.id().toString(), cargo.resource().amount(),
					cargo.resource().variant().toString(), BlockPos.containing(cargo.position().position()).toShortString()), false);
		return cargoes.size();
	}

	private static int recover(CommandSourceStack source, UUID id, BlockPos pos, String side)
	{
		var network = BallisticNetwork.get(source.getLevel());
		var cargo = network.data.cargoes.get(id);
		var face = Direction.byName(side);
		if (cargo != null && face != null)
		{
			var block = GlobalPos.of(source.getLevel().dimension(), pos);
			var endpoint = cargo.resource().type() == TransportRegistries.FLUID.get() ? BlockTransportEndpoint.fluids(block, face) :
					BlockTransportEndpoint.items(block, face);
			if (network.recover(id, endpoint))
			{
			source.sendSuccess(() -> BioBallisticOrganBlock.message("recovered", id.toString()), true);
				return 1;
			}
		}
		source.sendFailure(BioBallisticOrganBlock.message("recovery_failed", id.toString()));
		return 0;
	}
}
