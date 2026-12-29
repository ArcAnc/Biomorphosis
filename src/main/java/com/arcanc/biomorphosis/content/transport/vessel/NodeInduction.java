/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Optional;

public record NodeInduction(Ingredient ingredient, ResourceLocation result)
{
	public static final ResourceKey<Registry<NodeInduction>> KEY = ResourceKey.createRegistryKey(Database.mineRl("node_inductions"));
	public static final ResourceLocation SPLEEN = Database.rl("spleen");
	public static final Codec<NodeInduction> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(NodeInduction :: ingredient),
			ResourceLocation.CODEC.fieldOf("result").forGetter(NodeInduction :: result)).
			apply(instance, NodeInduction :: new));

	public static boolean matches(RegistryAccess registries, ItemStack stack)
	{
		return !stack.isEmpty() && registries.registryOrThrow(KEY).stream().
				anyMatch(rule -> SPLEEN.equals(rule.result) && rule.ingredient.test(stack));
	}

	public record State(Optional<ItemStack> refund)
	{
		public static final Codec<State> CODEC = ItemStack.SINGLE_ITEM_CODEC.optionalFieldOf("refund").
				xmap(State :: new, State :: refund).codec();
	}
}
