/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.transport.vessel.NodeInduction;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectTypes;
import com.arcanc.biomorphosis.util.Database;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class VesselTypeReg
{
	private static final DeferredRegister<WorldObjectType<?>> TYPES = DeferredRegister.create(WorldObjectTypes.KEY, Database.MOD_ID);
	public static final DeferredHolder<WorldObjectType<?>, WorldObjectType<VesselObject>> VESSEL =
			TYPES.register(Database.Vessels.VESSEL.getPath(), () -> new WorldObjectType<>(VesselObject.CODEC));
	public static final DeferredHolder<WorldObjectType<?>, WorldObjectType<TrophicNodeObject>> TROPHIC_NODE =
			TYPES.register(Database.Vessels.TROPHIC_NODE.getPath(), () -> new WorldObjectType<>(TrophicNodeObject.CODEC));

	private VesselTypeReg()
	{
	}

	private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
	{
		event.dataPackRegistry(NodeInduction.KEY, NodeInduction.CODEC, NodeInduction.CODEC);
	}

	static void init(final IEventBus bus)
	{
		TYPES.register(bus);
		bus.addListener(VesselTypeReg :: registerDataPackRegistry);
	}
}
