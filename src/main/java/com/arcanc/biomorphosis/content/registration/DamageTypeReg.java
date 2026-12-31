/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

public class DamageTypeReg
{
	public static final ResourceKey<DamageType> ACID = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("acid"));
	public static final ResourceKey<DamageType> COLLAPSE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("collapse"));
	public static final ResourceKey<DamageType> FORETELLING = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("foretelling"));
	public static final ResourceKey<DamageType> STAR_LANCE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("star_lance"));
	public static final ResourceKey<DamageType> SPIKE_BARRAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("spike_barrage"));
	public static final ResourceKey<DamageType> CAPSULE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("capsule"));
	public static final ResourceKey<DamageType> TURRET_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("turret"));
	public static final ResourceKey<DamageType> IMPOSSIBLE_MUTATION = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("impossible_mutation"));
	public static final ResourceKey<DamageType> INFESTATION = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("infestation"));
}
