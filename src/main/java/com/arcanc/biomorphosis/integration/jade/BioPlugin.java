/**
 * @author ArcAnc
 * Created at: 22.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jade;

import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

@WailaPlugin(value = Database.MOD_ID)
public class BioPlugin implements IWailaPlugin
{
	@Override
	public void register(IWailaCommonRegistration registration)
	{
		registration.registerBlockDataProvider(TransmitterInfo.INSTANCE, BioFluidTransmitter.class);
		registration.registerItemStorage(new BallisticStorageRequest<>(Database.rl("ballistic_items")), BioBallisticOrganBlockEntity.class);
		registration.registerFluidStorage(new BallisticStorageRequest<>(Database.rl("ballistic_fluids")), BioBallisticOrganBlockEntity.class);
	}

	@Override
	public void registerClient(IWailaClientRegistration registration)
	{
		registration.registerBlockComponent(TransmitterInfo.INSTANCE, BioFluidTransmitterBlock.class);
		VesselInfo.register(registration);
	}

	private record BallisticStorageRequest<T>(ResourceLocation uid) implements IServerExtensionProvider<T>
	{
		@Override
		public ResourceLocation getUid()
		{
			return this.uid;
		}

		@Override
		public @Nullable List<ViewGroup<T>> getGroups(Accessor<?> accessor)
		{
			return null;
		}
	}
}
