/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jade;

import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork.PowerStatus;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.Database.Integration.JadeInfo.Translations;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

enum TransmitterInfo implements IBlockComponentProvider, IServerDataProvider<BlockAccessor>
{
	INSTANCE;

	private static final ResourceLocation ID = Database.rl("network_power");
	private static final String KEY = ID.toString();

	@Override
	public ResourceLocation getUid()
	{
		return ID;
	}

	@Override
	public void appendServerData(CompoundTag data, BlockAccessor accessor)
	{
		if (!(accessor.getLevel() instanceof ServerLevel level) || !(accessor.getBlockEntity() instanceof BioFluidTransmitter))
			return;
		CompoundTag network = new CompoundTag();
		PeristalticNetwork.get(level).powerAt(accessor.getPosition()).ifPresent(status ->
		{
			network.putDouble("generated", status.generated());
			network.putDouble("maintenance", status.maintenance());
			network.putDouble("remaining", status.remaining());
		});
		data.put(KEY, network);
	}

	@Override
	public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
	{
		CompoundTag data = accessor.getServerData();
		if (!data.contains(KEY))
			return;
		CompoundTag network = data.getCompound(KEY);
		if (!network.contains("generated"))
		{
			tooltip.add(Component.translatable(Translations.NETWORK_UNAVAILABLE).withStyle(ChatFormatting.GRAY));
			return;
		}
		PeristalticNetwork.PowerStatus status = new PowerStatus(network.getDouble("generated"), network.getDouble("maintenance"), network.getDouble("remaining"));
		tooltip.add(Component.translatable(Translations.NETWORK_GENERATION, number(status.generated())));
		tooltip.add(Component.translatable(Translations.NETWORK_LOAD, number(status.load())));
		if (accessor.showDetails())
		{
			tooltip.add(Component.translatable(Translations.NETWORK_MAINTENANCE, number(status.maintenance())).withStyle(ChatFormatting.GRAY));
			tooltip.add(Component.translatable(Translations.NETWORK_MOVEMENT, number(status.movement())).withStyle(ChatFormatting.GRAY));
		}
		if (status.maintenance() > status.generated())
			tooltip.add(Component.translatable(Translations.NETWORK_DEFICIT, number(status.maintenance() - status.generated())).
					withStyle(ChatFormatting.RED));
		else
			tooltip.add(Component.translatable(Translations.NETWORK_FREE, number(status.remaining())).
					withStyle(status.remaining() > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
	}

	private static String number(double value)
	{
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
