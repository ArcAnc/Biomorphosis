/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Leg;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.State;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium.Turn;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;

import java.util.ArrayList;
import java.util.Optional;
import static com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap.physical;

record VesselSplice(VesselObject original, VesselObject first, VesselObject second, double firstEnd, double secondStart)
{
	private boolean changes(Leg leg)
	{
		return leg.vessel().equals(this.original.id()) && leg.topologyVersion() == this.original.topologyVersion();
	}

	Optional<State> remap(State state)
	{
		ArrayList<PeristalticMedium.Leg> legs = new ArrayList<Leg>();
		ArrayList<PeristalticMedium.Turn> turns = new ArrayList<Turn>();
		int cursor = state.cursor();
		double distance = state.distance();
		double entry = state.entryDistance();
		double originalLength = this.original.path().length();
		for (int index = 0; index < state.legs().size(); index++)
		{
			PeristalticMedium.Leg leg = state.legs().get(index);
			Optional<PeristalticMedium.Turn> turn = state.turn(index);
			int startIndex = legs.size();
			if (!changes(leg))
			{
				legs.add(leg);
				if (index == state.cursor())
					cursor = startIndex;
				if (turn.isPresent())
					turns.add(new Turn(startIndex, turn.get().distance()));
				continue;
			}

			boolean forward = leg.forward();
			double start = physical(state.legStart(index, originalLength), originalLength, forward);
			double end = physical(state.legEnd(index, originalLength), originalLength, forward);
			VesselObject from = section(start);
			VesselObject to = section(end);
			legs.add(new Leg(from.id(), from.topologyVersion(), forward));
			if (from != to)
				legs.add(new Leg(to.id(), to.topologyVersion(), forward));
			if (index == 0)
				entry = remapDistance(start, from, forward);
			if (index == state.cursor())
			{
				double along = physical(state.distance(), originalLength, forward);
				VesselObject current = section(along);
				cursor = startIndex + (current == from ? 0 : 1);
				distance = remapDistance(along, current, forward);
			}
			if (turn.isPresent())
				turns.add(new Turn(legs.size() - 1, remapDistance(end, to, forward)));
		}
		if (legs.size() > VesselTopology.MAX_ROUTE_EDGES)
			return Optional.empty();
		return Optional.of(new State(legs, cursor, distance, entry, turns));
	}

	private VesselObject section(double along)
	{
		return along <= middle() ? this.first : this.second;
	}

	private double middle()
	{
		return (this.firstEnd + this.secondStart) * 0.5;
	}

	private double remapDistance(double along, VesselObject section, boolean forward)
	{
		double length = section.path().length();
		double position;
		if (section == this.first)
		{
			double transition = Math.max(0, (along - this.firstEnd) / (middle() - this.firstEnd));
			position = Math.min(along, this.firstEnd) + transition * (length - this.firstEnd);
		}
		else
		{
			double prefix = length - (this.original.path().length() - this.secondStart);
			double transition = Math.max(0, (this.secondStart - along) / (this.secondStart - middle()));
			position = prefix + Math.max(0, along - this.secondStart) - transition * prefix;
		}
		return physical(Math.clamp(position, 0, length), length, forward);
	}
}
