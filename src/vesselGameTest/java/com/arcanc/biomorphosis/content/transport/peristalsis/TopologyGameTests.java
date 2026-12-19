/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.vessel.VesselConstruction;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class TopologyGameTests
{
	/** Synthetic edges isolate graph changes from surface placement and support checks. */
	@GameTest(template = "vessel")
	public static void connectivity(GameTestHelper test)
	{
		var level = test.getLevel();
		var objects = WorldObjectManager.get(level);
		var graph = new VesselTopology(level);
		var start = test.absolutePos(new BlockPos(1, 2, 3));
		var center = Vec3.atCenterOf(start);
		var tissue = VesselProfiles.vessel(level, VesselProfiles.DEFAULT).orElseThrow();
		var node = VesselProfiles.node(level, VesselProfiles.DEFAULT).orElseThrow();
		var a = UUID.randomUUID();
		var b = UUID.randomUUID();
		var source = new Attachments.Surface(start, Direction.UP, new Vec3(0.5, 1, 0.5));
		var target = new Attachments.Surface(start.east(8), Direction.UP, source.localPoint());
		objects.add(new TrophicNodeObject(a, a, center, source, VesselProfiles.DEFAULT, node, node.integrity(), 1)).orElseThrow();
		objects.add(new TrophicNodeObject(b, b, center.add(4, 0, 0), target, VesselProfiles.DEFAULT, node, node.integrity(), 1)).orElseThrow();
		var left = edge(tissue, center, source, new Attachments.Port(a, 0, 1, 0), 1);
		var right = edge(tissue, center, new Attachments.Port(b, 0, 1, 0), target, 1);
		var separate = edge(tissue, center, source, target, 1);
		objects.add(left).orElseThrow();
		objects.add(right).orElseThrow();
		objects.add(separate).orElseThrow();
		graph.update();
		var from = new VesselTopology.End(left.id(), false);
		var to = new VesselTopology.End(right.id(), true);
		var other = new VesselTopology.End(separate.id(), false);
		var end = new VesselTopology.End(separate.id(), true);
		graph.route(from, to);
		graph.route(other, end);
		graph.update();
		graph.route(other, end);
		graph.update();
		var isolated = graph.route(other, end).orElseThrow();
		test.assertTrue(graph.component(graph.edge(left.id())) != graph.component(graph.edge(right.id())), "Premature merge");
		var bridge = edge(tissue, center, new Attachments.Port(a, 1, 1, 0), new Attachments.Port(b, 1, 1, 0), 2);
		var alternate = edge(tissue, center, new Attachments.Port(a, 2, 1, 0), new Attachments.Port(b, 2, 1, 0), 3);
		var initial = objects.add(bridge).orElseThrow();
		var extra = objects.add(alternate).orElseThrow();
		graph.update();
		test.assertTrue(graph.route(other, end).orElseThrow() == isolated, "Unrelated cache discarded");
		graph.route(from, to);
		graph.update();
		graph.route(from, to);
		graph.update();
		test.assertTrue(graph.route(from, to).orElseThrow().get(1).vessel().equals(bridge.id()), "Shortest route missing");
		var longer = new VesselObject(bridge.id(), bridge.owner(), bridge.profile(), tissue,
				new VesselPath(List.of(center, center.add(5, 0, 0)), tissue.radius()), bridge.anchors(), List.of(), tissue.integrity(), 1, 2, Optional.empty());
		var updated = objects.replace(longer, initial.revision()).orElseThrow();
		graph.update();
		graph.route(from, to);
		graph.update();
		test.assertTrue(graph.route(from, to).orElseThrow().get(1).vessel().equals(alternate.id()), "Route cost stale");
		objects.remove(extra.id(), extra.revision());
		graph.update();
		graph.route(from, to);
		graph.update();
		test.assertTrue(graph.component(graph.edge(left.id())) == graph.component(graph.edge(right.id())), "Alternative path lost");
		objects.remove(updated.id(), updated.revision());
		graph.update();
		graph.route(from, to);
		graph.update();
		test.assertTrue(graph.component(graph.edge(left.id())) != graph.component(graph.edge(right.id())), "No split");
		long chunk = ChunkPos.asLong(start);
		graph.chunkChanged(chunk, false);
		graph.update();
		test.assertTrue(graph.edge(left.id()) == null && objects.find(left.id()).isPresent(), "Unloaded vessel lost");
		graph.chunkChanged(chunk, true);
		graph.update();
		test.assertTrue(graph.edge(left.id()) != null, "Loaded edge not restored");
		for (var id : List.of(left.id(), right.id(), separate.id(), a, b))
			objects.remove(id, objects.find(id).orElseThrow().revision());
		test.succeed();
	}

	private static VesselObject edge(VesselProfiles.Vessel tissue, Vec3 center, SpatialAttachment start, SpatialAttachment end, double length)
	{
		return new VesselObject(UUID.randomUUID(), UUID.randomUUID(), VesselProfiles.DEFAULT, tissue,
				new VesselPath(List.of(center, center.add(length, 0, 0)), tissue.radius()), List.of(start, end),
				List.of(), tissue.integrity(), 1, 1, Optional.empty());
	}

	@GameTest(template = "vessel")
	public static void poweredReturn(GameTestHelper test)
	{
		var level = test.getLevel();
		var start = test.absolutePos(new BlockPos(2, 1, 4));
		for (var pos : BlockPos.betweenClosed(start.offset(-1, 0, -3), start.offset(8, 0, 3)))
			level.setBlockAndUpdate(pos.immutable(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(start, Registration.BlockReg.NORPH.get().defaultBlockState());
		level.setBlockAndUpdate(start.above(), Registration.BlockReg.FLUID_TRANSMITTER.get().defaultBlockState().
				setValue(BioFluidTransmitterBlock.FACING, Direction.DOWN));
		var anchors = List.of(new Attachments.Surface(start.above(), Direction.UP, new Vec3(0.6, 0.3125, 0.35)),
				new Attachments.Surface(start.east(7), Direction.UP, new Vec3(0.5, 1, 0.5)));
		var id = UUID.randomUUID();
		var vessel = VesselConstruction.planVessel(level, id, UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		var objects = WorldObjectManager.get(level);
		objects.add(vessel).orElseThrow();
		var network = PeristalticNetwork.get(level);
		test.runAfterDelay(4, () ->
		{
			var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(0)), Optional.empty());
			var cargo = network.enqueueFree(id, 0, true, new StackResources.Item(Items.DIAMOND.getDefaultInstance()), origin, 0).orElseThrow();
			test.runAfterDelay(15, () ->
			{
				var shipment = network.shipment(cargo).orElseThrow();
				var before = (PeristalticMedium.State)shipment.cargo().movement().orElseThrow();
				test.assertTrue(before.distance() > 1.5, "No powered movement");
				network.beginReturn(shipment);
				level.setBlockAndUpdate(start.east(5).above(), Blocks.STONE.defaultBlockState());
				test.runAfterDelay(5, () ->
				{
					var moved = network.cargo(cargo).orElseThrow();
					var after = (PeristalticMedium.State)moved.movement().orElseThrow();
					var repaired = (VesselObject)objects.find(id).orElseThrow().object();
					test.assertTrue(repaired.geometryVersion() == 2 && moved.returning(), "Return interrupted");
					var registry = level.registryAccess();
					var saved = PeristalticData.get(level).save(new CompoundTag(), registry);
					var loaded = PeristalticData.load(saved, registry);
					test.assertTrue(loaded.writable() && loaded.shipments.get(cargo).cargo().movement().equals(moved.movement()) &&
							loaded.shipments.get(cargo).cargo().returning(), "Saved movement lost");
					test.assertTrue(after.distance() < before.distance() && moved.position().position().
							distanceToSqr(repaired.path().position(after.distance())) < 1e-8, "Return position stale");
					test.succeed();
				});
			});
		});
	}
}
