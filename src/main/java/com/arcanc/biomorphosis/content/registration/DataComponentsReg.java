/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.item.ReceptorFilterItem;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class DataComponentsReg
{
	public static final DeferredRegister.DataComponents TYPES = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Database.MOD_ID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> RECEPTOR_FILTER_SAMPLES =
			TYPES.registerComponentType(Database.DataComponents.RECEPTOR_FILTER_SAMPLES, builder -> builder.
					persistent(ReceptorFilterItem.SAMPLES_CODEC).
					networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ReceptorFilterItem.SAMPLES_CODEC)));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<ReceptorFilterRules>> RECEPTOR_FILTER_RULES =
			TYPES.registerComponentType(Database.DataComponents.RECEPTOR_FILTER_RULES, builder -> builder.
					persistent(ReceptorFilterRules.CODEC).networkSynchronized(ReceptorFilterRules.STREAM_CODEC));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<VesselTool.Mode>> VESSEL_TOOL_MODE =
			TYPES.registerComponentType(Database.DataComponents.VESSEL_TOOL_MODE, builder -> builder.
					persistent(VesselTool.Mode.CODEC).
					networkSynchronized(ByteBufCodecs.fromCodec(VesselTool.Mode.CODEC)));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<FluidCapsuleItem.CapsuleContainer>> FLUID_CAPSULE = TYPES.registerComponentType(
			Database.DataComponents.FLUID_CAPSULE,
			builder -> builder.
					persistent(FluidCapsuleItem.CapsuleContainer.CODEC).
					networkSynchronized(FluidCapsuleItem.CapsuleContainer.STREAM_CODEC));

	static void init (final IEventBus bus)
	{
		TYPES.register(bus);
	}
}
