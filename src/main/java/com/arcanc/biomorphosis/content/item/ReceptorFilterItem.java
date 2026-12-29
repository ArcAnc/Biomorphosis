/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.item;

import com.arcanc.biomorphosis.content.registration.DataComponentsReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterMenu;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

public final class ReceptorFilterItem extends BioBaseItem
{
	public static final Codec<ItemContainerContents> SAMPLES_CODEC = ItemContainerContents.CODEC.validate(contents ->
			contents.stream().count() <= ReceptorSettings.MAX_SAMPLES ? DataResult.success(contents) :
					DataResult.error(() -> "Too many receptor filter samples"));

	public ReceptorFilterItem(Properties properties)
	{
		super(properties);
	}

	public static ItemContainerContents samples(ItemStack stack)
	{
		return stack.getOrDefault(DataComponentsReg.RECEPTOR_FILTER_SAMPLES, ItemContainerContents.EMPTY);
	}

	public static ReceptorFilterRules rules(ItemStack stack)
	{
		return stack.is(ItemReg.RECEPTOR_FILTER) ?
				stack.getOrDefault(DataComponentsReg.RECEPTOR_FILTER_RULES, ReceptorFilterRules.EMPTY) : ReceptorFilterRules.EMPTY;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
	{
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer server && !player.isSpectator())
		{
			int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
			server.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new ReceptorFilterMenu(id, inventory, slot),
					stack.getHoverName()), data ->
			{
				data.writeVarInt(slot);
				ReceptorFilterRules.STREAM_CODEC.encode(data, rules(stack));
			});
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}
}
