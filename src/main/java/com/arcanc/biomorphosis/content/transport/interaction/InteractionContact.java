/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** The medium supplies only local candidates exposed to one another at this position. */
public record InteractionContact(UUID space, TransportLocation location, TransportMedium<?> medium, Vec3 axis,
								 Environment environment, List<InteractionParticipant> participants, VesselProfiles.Exchange exchange)
{
	public static final int MAX_PARTICIPANTS = 16;

	public InteractionContact
	{
		participants = List.copyOf(participants);
		if (participants.isEmpty() || participants.size() > MAX_PARTICIPANTS ||
				participants.stream().map(InteractionParticipant :: key).distinct().count() != participants.size() ||
				!TransportLocation.valid(axis))
			throw new IllegalArgumentException("Invalid local interaction contact");
	}

	public record Environment(long gameTime, boolean raining, boolean thundering, int light, boolean daylight)
	{
	}
}
