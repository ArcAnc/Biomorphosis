/**
 * @author ArcAnc
 * Created at: 22.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.organic_armor.AcidOrganicArmorEffect;
import com.arcanc.biomorphosis.content.organic_armor.AdrenalineOrganicArmorEffect;
import com.arcanc.biomorphosis.content.organic_armor.BiomassOrganicArmorEffect;
import com.arcanc.biomorphosis.content.organic_armor.IOrganicArmorEffect;
import com.arcanc.biomorphosis.content.organic_armor.OrganicArmorFluidEffect;
import com.arcanc.biomorphosis.content.organic_armor.OrganicArmorType;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class OrganicArmorReg
{
	public static final ResourceKey<Registry<IOrganicArmorEffect>> EFFECT_KEY = ResourceKey.createRegistryKey(Database.rl("organic_armor_effect"));
	public static final ResourceKey<Registry<OrganicArmorType>> TYPE_KEY = ResourceKey.createRegistryKey(Database.mineRl("organic_armor/type"));
	public static final ResourceKey<Registry<OrganicArmorFluidEffect>> EFFECT_DATA_KEY = ResourceKey.createRegistryKey(Database.mineRl("organic_armor/effect"));

	public static final DeferredRegister<IOrganicArmorEffect> EFFECTS = DeferredRegister.create(EFFECT_KEY, Database.MOD_ID);
	public static Registry<IOrganicArmorEffect> EFFECT_REGISTRY;

	public static final DeferredHolder<IOrganicArmorEffect, AcidOrganicArmorEffect> ACID = EFFECTS.register("acid", AcidOrganicArmorEffect :: new);
	public static final DeferredHolder<IOrganicArmorEffect, AdrenalineOrganicArmorEffect> ADRENALINE = EFFECTS.register("adrenaline", AdrenalineOrganicArmorEffect :: new);
	public static final DeferredHolder<IOrganicArmorEffect, BiomassOrganicArmorEffect> BIOMASS = EFFECTS.register("biomass", BiomassOrganicArmorEffect :: new);

	private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(TYPE_KEY, OrganicArmorType.CODEC, OrganicArmorType.CODEC, regBuilder -> Registration.makeRegistry(regBuilder, TYPE_KEY));
		event.dataPackRegistry(EFFECT_DATA_KEY, OrganicArmorFluidEffect.CODEC, OrganicArmorFluidEffect.CODEC, regBuilder -> Registration.makeRegistry(regBuilder, EFFECT_DATA_KEY));
	}

	public static void init(final IEventBus modEventBus)
	{
		EFFECT_REGISTRY = EFFECTS.makeRegistry(builder -> Registration.makeRegistry(builder, EFFECT_KEY));
		EFFECTS.register(modEventBus);
		modEventBus.addListener(OrganicArmorReg :: registerDataPackRegister);
	}
}
