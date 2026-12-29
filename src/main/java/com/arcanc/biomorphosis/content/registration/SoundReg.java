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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class SoundReg
{
	public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Database.MOD_ID);

	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_DESTROY = variable("block_destroy");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_PLACE = variable("block_place");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_NORMAL = variable("block_step");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_TRAMPLED = variable("block_step_trampled");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_LEAF = variable("block_step_leaf");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_MORPH_COMPLETE = variable("block_morph_complete");

	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_CHEST_OPEN = variable("block_chest_open");
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_CHEST_CLOSE = variable("block_chest_close");

	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_HIVE = variable("block_hive_deco");

	public static final DeferredHolder<SoundEvent, SoundEvent> ADVANCEMENT = variable("advancement");
	public static final DeferredHolder<SoundEvent, SoundEvent> WINGS_FLYING = variable("wings_flying");
	public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_CAST = variable("wave_cast");
	public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_TRAVEL = variable("wave_travel");
	public static final DeferredHolder<SoundEvent, SoundEvent> HOOK_FLY = variable("hook_fly");
	public static final DeferredHolder<SoundEvent, SoundEvent> HOOK_GET_OVER_HERE = variable("hook_get_over_here");
	public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_START = variable("spike_start");

	public static final DeferredSoundType BLOCK_SOUNDS = new DeferredSoundType(1.0f, 1.0f, BLOCK_DESTROY, BLOCK_STEP_NORMAL, BLOCK_PLACE, () -> SoundEvents.GRAVEL_HIT, () -> SoundEvents.GRAVEL_FALL);

	static DeferredHolder<SoundEvent, SoundEvent> variable(String name)
	{
		return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Database.rl(name)));
	}

	private static DeferredHolder<SoundEvent, SoundEvent> fixed(String name, float range)
	{
		return SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(Database.rl(name), range));
	}

	static void init (final IEventBus bus)
	{
		SOUNDS.register(bus);
	}
}
