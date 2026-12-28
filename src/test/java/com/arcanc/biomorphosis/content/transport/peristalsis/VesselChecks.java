/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorBloom;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class VesselChecks
{
	public static void main(String[] args)
	{
		checkReceptorBloom();
		Vec3 a = new Vec3(1, 0, 0);
		Vec3 b = new Vec3(2, 0, 0);
		Vec3 c = new Vec3(3, 0, 0);
		VesselPath original = new VesselPath(List.of(Vec3.ZERO, a, b, c), 0.05);
		VesselPath changed = new VesselPath(List.of(Vec3.ZERO, a, a.add(0, 1, 0), b.add(0, 1, 0), b, c), 0.05);
		VesselPathRemap map = new VesselPathRemap(original, changed);
		check(map.distance(0.5, true), 0.5);
		check(map.distance(2.5, true), 4.5);
		check(map.distance(0.5, false), 0.5);
		UUID id = UUID.randomUUID();
		List<PeristalticMedium.Leg> legs = List.of(new PeristalticMedium.Leg(id, 3, true), new PeristalticMedium.Leg(id, 3, false));
		PeristalticMedium.State state = new PeristalticMedium.State(legs, 1, 1.5, 0.5, List.of(new PeristalticMedium.Turn(0, 2.5)));
		PeristalticMedium.State moved = state.remap(id, 3, map);
		check(moved.distance(), 2.5);
		check(moved.entryDistance(), 0.5);
		check(moved.legStart(1, 5), 0.5);
		check(moved.turns().getFirst().distance(), 4.5);
		check(state.remap(id, 4, map).distance(), state.distance());
		Codec<PeristalticMedium.State> codec = new PeristalticMedium().stateCodec().codec();
		JsonElement encoded = codec.encodeStart(JsonOps.INSTANCE, moved).getOrThrow();
		if (!moved.equals(codec.parse(JsonOps.INSTANCE, encoded).getOrThrow()))
			throw new AssertionError("Movement round trip failed");
		JsonElement path = VesselPath.CODEC.encodeStart(JsonOps.INSTANCE, changed).getOrThrow();
		check(VesselPath.CODEC.parse(JsonOps.INSTANCE, path).getOrThrow().length(), changed.length());
		power(id);
		frames();
	}

	private static void frames()
	{
		VesselPath path = new VesselPath(List.of(Vec3.ZERO, new Vec3(1e-7, 0, 0), new Vec3(1, 0, 0),
				new Vec3(1.4, 1, 0), new Vec3(1.6, 2, 0), new Vec3(1.6, 3, 0), new Vec3(1.6, 4, 0.1)), 0.05);
		SpatialAttachment.Frame previous = path.frame(0);
		for (int i = 0; i <= 100; i++)
		{
			double distance = path.length() * (i / 100d);
			SpatialAttachment.Frame frame = path.along(distance, 0).orElseThrow();
			check(frame.forward().length(), 1);
			check(frame.up().length(), 1);
			check(frame.forward().dot(frame.up()), 0);
			check(frame.position().distanceTo(path.position(distance)), 0);
			check(frame.up().dot(path.along(distance, Math.PI / 2).orElseThrow().up()), 0);
			if (previous.up().dot(frame.up()) < 0)
				throw new AssertionError("Frame flipped");
			previous = frame;
		}
		VesselPath reverse = new VesselPath(List.of(Vec3.ZERO, new Vec3(1, 0, 0), Vec3.ZERO), 0.05);
		SpatialAttachment.Frame middle = reverse.along(0.5, 0).orElseThrow();
		check(middle.forward().length(), 1);
		check(middle.up().dot(reverse.frame(0).up()), 1);
	}

	private static void power(UUID id)
	{
		VesselTopology.Component a = new VesselTopology.Component(1);
		VesselTopology.Component b = new VesselTopology.Component(2);
		a.account(id, 2);
		a.account(id, 2);
		check(a.maintenance, 2);
		a.organs.add(BlockPos.ZERO);
		b.organs.add(BlockPos.ZERO.above());
		HashSet<BlockPos> credited = new HashSet<BlockPos>();
		check(a.generation(10, credited, pos -> true), 10);
		a.organs.addAll(b.organs);
		check(a.generation(10, credited, pos -> true), 10);
		check(b.generation(10, credited, pos -> true), 0);
		credited.clear();
		check(a.generation(10, credited, pos -> false), 0);
		check(a.generation(10, credited, pos -> true), 20);
	}

	private static void checkReceptorBloom()
	{
		ReceptorBloom bloom = new ReceptorBloom();
		check(bloom.openness(0, 1), 0);
		for (int tick = 0; tick < 4; tick++)
			bloom.tick(true);
		check(bloom.openness(0, 0.5f), 0.5);
		double before = bloom.openness(0, 1);
		bloom.tick(false);
		check(bloom.openness(0, 0), before);
		check(bloom.openness(0, 0.5f), 0.5);
		for (int tick = 0; tick < 10; tick++)
			bloom.tick(true);
		check(bloom.openness(25, 1), 1);
		check(bloom.openness(49, 1), 0.5);
		check(bloom.openness(81, 1), 0);
		bloom.clear();
		check(bloom.openness(0, 0), 0);
		check(bloom.openness(0, 1), 0);
	}

	private static void check(double actual, double expected)
	{
		if (!(Math.abs(actual - expected) < 1e-8))
			throw new AssertionError(actual + " != " + expected);
	}
}
