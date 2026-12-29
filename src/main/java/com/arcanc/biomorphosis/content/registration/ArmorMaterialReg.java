/**
 * @author ArcAnc
 * Created at: 22.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.util.Database;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ArmorMaterialReg
{
	public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(BuiltInRegistries.ARMOR_MATERIAL, Database.MOD_ID);

	public static final DeferredHolder<ArmorMaterial, ArmorMaterial> LIFELESS = register("lifeless",
			Util.make(new EnumMap<>(ArmorItem.Type.class), map ->
					{
						map.put(ArmorItem.Type.BOOTS, 1);
						map.put(ArmorItem.Type.LEGGINGS, 2);
						map.put(ArmorItem.Type.CHESTPLATE, 3);
						map.put(ArmorItem.Type.HELMET, 1);
						map.put(ArmorItem.Type.BODY, 3);
					}),
			SoundEvents.ARMOR_EQUIP_LEATHER,
			() -> Ingredient.of(ItemReg.FLESH_PIECE.get()),
			0,
			0,
			0);

	private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(
			String name,
			Map<ArmorItem.Type, Integer> map,
			Holder<SoundEvent> sound,
			Supplier<Ingredient> repairIngredient,
			int enchantmentValue,
			float toughness,
			float knockbackResistance)
	{
		return register(name,
						map,
						sound,
						repairIngredient,
						List.of(new ArmorMaterial.Layer(Database.rl(name))),
						enchantmentValue,
						toughness,
						knockbackResistance);
	}

	private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(
			String name,
			Map<ArmorItem.Type, Integer> map,
			Holder<SoundEvent> sound,
			Supplier<Ingredient> repairIngredient,
			List<ArmorMaterial.Layer> layers,
			int enchantmentValue,
			float toughness,
			float knockbackResistance)
	{
		return MATERIALS.register(name, () ->
				new ArmorMaterial(map,
						enchantmentValue,
						sound,
						repairIngredient,
						layers,
						toughness,
						knockbackResistance));
	}

	static void init (final IEventBus bus)
	{
		MATERIALS.register(bus);
	}
}
