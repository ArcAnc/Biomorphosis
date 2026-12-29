/**
 * @author ArcAnc
 * Created at: 12.06.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ParticleReg
{
	public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, Database.MOD_ID);

	public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HIVE_DECO =
			TYPES.register("hive_deco", () -> new SimpleParticleType(false));

	static void init(IEventBus bus)
	{
		TYPES.register(bus);
	}
}
