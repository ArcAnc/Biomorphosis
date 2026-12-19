/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class VesselChecks
{
	public static void main(String[] args)
	{
		var a = new Vec3(1, 0, 0);
		var b = new Vec3(2, 0, 0);
		var c = new Vec3(3, 0, 0);
		var original = new VesselPath(List.of(Vec3.ZERO, a, b, c), 0.05);
		var changed = new VesselPath(List.of(Vec3.ZERO, a, a.add(0, 1, 0), b.add(0, 1, 0), b, c), 0.05);
		var map = new VesselPathRemap(original, changed);
		check(map.distance(0.5, true), 0.5);
		check(map.distance(2.5, true), 4.5);
		check(map.distance(0.5, false), 0.5);
		var id = UUID.randomUUID();
		var legs = List.of(new PeristalticMedium.Leg(id, 3, true), new PeristalticMedium.Leg(id, 3, false));
		var state = new PeristalticMedium.State(legs, 1, 1.5, 0.5, List.of(new PeristalticMedium.Turn(0, 2.5)));
		var moved = state.remap(id, 3, map);
		check(moved.distance(), 2.5);
		check(moved.entryDistance(), 0.5);
		check(moved.legStart(1, 5), 0.5);
		check(moved.turns().getFirst().distance(), 4.5);
		check(state.remap(id, 4, map).distance(), state.distance());
		power(id);
	}

	private static void power(UUID id)
	{
		var a = new VesselTopology.Component(1);
		var b = new VesselTopology.Component(2);
		a.account(id, 2);
		a.account(id, 2);
		check(a.maintenance, 2);
		a.organs.add(BlockPos.ZERO);
		b.organs.add(BlockPos.ZERO.above());
		var credited = new HashSet<BlockPos>();
		check(a.generation(10, credited, pos -> true), 10);
		a.organs.addAll(b.organs);
		check(a.generation(10, credited, pos -> true), 10);
		check(b.generation(10, credited, pos -> true), 0);
		credited.clear();
		check(a.generation(10, credited, pos -> false), 0);
		check(a.generation(10, credited, pos -> true), 20);
	}

	private static void check(double actual, double expected)
	{
		if (!(Math.abs(actual - expected) < 1e-8))
			throw new AssertionError(actual + " != " + expected);
	}
}
