/**
 * @author ArcAnc
 * Created at: 27.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.effect.AcidEffect;
import com.arcanc.biomorphosis.content.effect.InfestationEffect;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class EffectReg
{
	public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, Database.MOD_ID);

	public static final DeferredHolder<MobEffect, AcidEffect> ACID = EFFECTS.register("acid", AcidEffect :: new);
	public static final DeferredHolder<MobEffect, InfestationEffect> INFESTATION = EFFECTS.register("infestation", InfestationEffect :: new);

	static void init (final IEventBus bus)
	{
		EFFECTS.register(bus);
	}
}
