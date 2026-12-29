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
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;

import java.util.List;

public final class BioVesselProfilesProvider extends BioRegistryData
{
	private final Entries<VesselProfiles.Vessel> vessels = entries(TransportProfileReg.VESSEL);
	private final Entries<VesselProfiles.Node> nodes = entries(TransportProfileReg.NODE);
	private final Entries<VesselProfiles.Peristalsis> peristalsis = entries(TransportProfileReg.PERISTALSIS);

	@Override
	protected void addContent()
	{
		VesselProfiles.Animation animation = new VesselProfiles.Animation(0.03f, 0.78f, 0.45f, 0.075f, 0.42f, 0.28f, 0.35f, 0.37f);
		this.vessels.add(VesselProfiles.DEFAULT, new VesselProfiles.Vessel(0.052, 24, VesselProfiles.SOLID_SURFACE,
				0.075, 0.35, 0.2, animation, VesselProfiles.Exchange.STANDARD, List.of()));
		this.nodes.add(VesselProfiles.DEFAULT, new VesselProfiles.Node(0.15625, 36, VesselProfiles.SOLID_SURFACE, 8, 0));
		this.peristalsis.add(VesselProfiles.DEFAULT, new VesselProfiles.Peristalsis(20, 0.25));
	}
}
