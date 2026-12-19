/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorConfiguration;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class VesselGameTests
{
	@GameTest(template = "vessel")
	public static void obstruction(GameTestHelper test)
	{
		var level = test.getLevel();
		var objects = WorldObjectManager.get(level);
		var net = PeristalticNetwork.get(level);
		var start = test.absolutePos(new BlockPos(2, 1, 4));
		for (var block : BlockPos.betweenClosed(start.offset(-1, 0, -3), start.offset(8, 0, 3)))
			level.setBlockAndUpdate(block.immutable(), Blocks.STONE.defaultBlockState());
		var point = new Vec3(0.5, 1, 0.5);
		var anchors = List.of(new Attachments.Surface(start, Direction.UP, point),
				new Attachments.Surface(start.east(7), Direction.UP, point));
		var id = UUID.randomUUID();
		var owner = UUID.randomUUID();
		var old = VesselConstruction.planVessel(level, id, owner, VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		objects.add(old).orElseThrow();
		var receptor = ReceptorObject.mount(UUID.randomUUID(), owner, new Attachments.Along(id, 1, 0, 1),
				old.along(1, 0).orElseThrow(), old.path().radius(), new ReceptorConfiguration(ReceptorTypes.SERVO.get(), ReceptorSettings.DEFAULT));
		objects.add(receptor).orElseThrow();
		test.runAfterDelay(4, () ->
		{
			var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), old.path().points().getFirst()), Optional.empty());
			var cargo = net.enqueueFree(id, 6.6, false, new StackResources.Item(Items.DIAMOND.getDefaultInstance()), origin, 0).orElseThrow();
			level.setBlockAndUpdate(start.east(3).above(), Blocks.STONE.defaultBlockState());
			test.runAfterDelay(10, () ->
			{
				var vessel = (VesselObject)objects.find(id).orElseThrow().object();
				test.assertTrue(vessel.geometryVersion() == 2 && vessel.topologyVersion() == 1, "Unexpected revisions");
				test.assertTrue(vessel.path().length() > old.path().length(), "No detour");
				var moved = (ReceptorObject)objects.find(receptor.id()).orElseThrow().object();
				test.assertTrue(moved.anchor().geometryVersion() == 2 && moved.configuration().equals(receptor.configuration()), "Receptor lost");
				var item = net.cargo(cargo).orElseThrow();
				test.assertTrue(item.movement().isPresent() && item.resource().amount() == 1, "Cargo lost");
				var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
				var codec = VesselObject.CODEC.codec();
				var saved = codec.encodeStart(ops, vessel).getOrThrow();
				var decoded = codec.parse(ops, saved).getOrThrow();
				test.assertTrue(decoded.geometryVersion() == 2 && decoded.topologyVersion() == 1 &&
						decoded.path().points().equals(vessel.path().points()), "Vessel NBT changed");

				var splice = VesselConstruction.planSplice(level, vessel, vessel.path().length() - 1.5,
						UUID.randomUUID(), UUID.randomUUID(), pos -> true).orElseThrow();
				var retained = VesselConstruction.remount(moved, splice.first(), moved.anchor().distance());
				var updates = List.of(new WorldObjectManager.Update(splice.node(), OptionalLong.empty()),
						new WorldObjectManager.Update(splice.first(), OptionalLong.of(objects.find(id).orElseThrow().revision())),
						new WorldObjectManager.Update(splice.second(), OptionalLong.empty()),
						new WorldObjectManager.Update(retained, OptionalLong.of(objects.find(retained.id()).orElseThrow().revision())));
				var transfer = net.prepareSplice(vessel, splice.first(), splice.second(), splice.firstEnd(), splice.secondStart()).orElseThrow();
				test.assertTrue(objects.apply(updates, List.of(), transfer), "Splice rejected");
				test.runAfterDelay(5, () ->
				{
					var movement = (PeristalticMedium.State)net.cargo(cargo).orElseThrow().movement().orElseThrow();
					test.assertTrue(movement.legs().size() == 2 && movement.leg().vessel().equals(splice.second().id()) &&
							movement.legs().getLast().topologyVersion() == 2 && !movement.leg().forward(), "Splice lost reverse route " + movement);
					test.assertTrue(splice.node().connections(objects, ((Attachments.Port)splice.first().anchors().getLast()).index()).size() == 1,
							"Node disconnected");
					level.setBlockAndUpdate(start.east(7), Blocks.AIR.defaultBlockState());
					test.runAfterDelay(8, () ->
					{
						test.assertTrue(objects.find(splice.second().id()).isEmpty(), "Missing endpoint ignored");
						test.assertTrue(net.heldCargo().stream().filter(held -> held.id().equals(cargo)).count() == 1, "Cargo not held exactly once");
						test.succeed();
					});
				});
			});
		});
	}

	@GameTest(template = "vessel")
	public static void simultaneousSlabs(GameTestHelper test)
	{
		var level = test.getLevel();
		var start = test.absolutePos(new BlockPos(2, 1, 1));
		for (var block : BlockPos.betweenClosed(start.offset(-1, 0, -1), start.offset(7, 0, 8)))
			level.setBlockAndUpdate(block.immutable(), Blocks.STONE.defaultBlockState());
		var point = new Vec3(0.5, 1, 0.5);
		var objects = WorldObjectManager.get(level);
		var vessels = new ArrayList<VesselObject>();
		for (int row = 0; row < 4; row++)
		{
			var from = start.south(2 * row);
			var anchors = List.of(new Attachments.Surface(from, Direction.UP, point),
					new Attachments.Surface(from.east(6), Direction.UP, point));
			var id = UUID.randomUUID();
			var vessel = VesselConstruction.planVessel(level, id, UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
			var initial = objects.add(vessel).orElseThrow();
			objects.damage(id, initial.revision(), level.damageSources().generic(), 1);
			vessels.add(vessel);
		}
		var changes = new HashMap<Long, Integer>();
		objects.observe(change -> change.after().ifPresent(snapshot ->
		{
			if (vessels.stream().anyMatch(vessel -> vessel.id().equals(snapshot.id())))
				changes.merge(level.getGameTime(), 1, Integer :: sum);
		}));
		for (int row = 0; row < vessels.size(); row++)
		{
			var block = start.south(2 * row).east(3);
			level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(block, Blocks.STONE_SLAB.defaultBlockState());
		}
		test.runAfterDelay(15, () ->
		{
			test.assertTrue(changes.values().stream().allMatch(count -> count <= 2), "Repair budget exceeded");
			for (var vessel : vessels)
			{
				var moved = (VesselObject)objects.find(vessel.id()).orElseThrow().object();
				test.assertTrue(moved.geometryVersion() == 2 && moved.topologyVersion() == 1, "Support change ignored");
				test.assertTrue(moved.integrity() == vessel.integrity() - 1 && moved.owner().equals(vessel.owner()), "State reset");
			}
			test.succeed();
		});
	}
}
