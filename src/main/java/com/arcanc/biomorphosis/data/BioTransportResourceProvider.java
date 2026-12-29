/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import com.arcanc.biomorphosis.util.Database;

import java.util.List;
import java.util.Optional;

public final class BioTransportResourceProvider extends BioRegistryData
{
	private final Entries<TransportDefinitions.VolumeProfile> volumes = entries(TransportProfileReg.VOLUME);
	private final Entries<TransportDefinitions.Mass> masses = entries(TransportProfileReg.MASS);

	@Override
	protected void addContent()
	{
		this.volumes.add(Database.Transport.ITEM, new TransportDefinitions.VolumeProfile(TransportReg.ITEM.get(), Optional.empty(),
				TransportReg.ITEM.get().defaultUnitVolume()));
		this.volumes.add(Database.Transport.FLUID, new TransportDefinitions.VolumeProfile(TransportReg.FLUID.get(), Optional.empty(),
				TransportReg.FLUID.get().defaultUnitVolume()));
		for (TransportDefinitions.Mass mass : List.of(TransportDefinitions.Mass.ITEM, TransportDefinitions.Mass.FLUID, TransportDefinitions.Mass.SHELL))
			this.masses.add(mass.type(), mass);
	}
}
