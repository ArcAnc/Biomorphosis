/**
 * @author ArcAnc
 * Created at: 19.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.content.block.norph.source.NorphSourceBlock;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselPreview;
import com.arcanc.biomorphosis.content.registration.Registration;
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
import com.arcanc.biomorphosis.util.Database;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class VesselGameTests
{
	@GameTest(template = "vessel")
	public static void manipulatorModeCycle(GameTestHelper test)
	{
		var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "ModeTester"));
		var wrench = new ItemStack(Registration.ItemReg.WRENCH.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
		test.assertTrue(VesselTool.Mode.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("recovery")).getOrThrow() ==
				VesselTool.Mode.NORMAL, "Legacy recovery mode failed to load");
		for (var expected : List.of(VesselTool.Mode.VESSEL, VesselTool.Mode.NODE, VesselTool.Mode.RECEPTOR, VesselTool.Mode.NORMAL))
		{
			VesselTool.handle(player, (byte)0);
			test.assertTrue(VesselTool.mode(wrench) == expected, "Unexpected manipulator mode after cycling to " + expected);
			var tag = VesselTool.Mode.CODEC.encodeStart(NbtOps.INSTANCE, expected).getOrThrow();
			test.assertTrue(VesselTool.Mode.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow() == expected, "Mode lost on reload");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void liveVesselPreview(GameTestHelper test)
	{
		var level = test.getLevel();
		var start = test.absolutePos(new BlockPos(2, 1, 4));
		for (int offset = 0; offset <= 5; offset++)
			level.setBlockAndUpdate(start.east(offset), Blocks.STONE.defaultBlockState());
		var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VesselBuilder"));
		var wrench = new ItemStack(Registration.ItemReg.WRENCH.get());
		wrench.set(Registration.DataComponentsReg.VESSEL_TOOL_MODE, VesselTool.Mode.VESSEL);
		player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
		var point = Vec3.atBottomCenterOf(start.above());
		player.moveTo(point.x, point.y, point.z, 0, 90);
		VesselTool.use(player, new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(point, Direction.UP, start, false)));
		var initial = VesselTool.updatePreview(player, 0);
		test.assertTrue(initial != null && initial.live() && initial.waypoints().size() == 1, "Missing start marker");
		player.moveTo(point.x + 0.08, point.y, point.z, 0, 90);
		var blocked = VesselTool.updatePreview(player, 3);
		test.assertTrue(blocked != null && blocked.blocked().isPresent() && blocked.points().isEmpty(), "Invalid endpoint accepted");
		player.moveTo(point.x + 3, point.y, point.z, 0, 90);
		var live = VesselTool.updatePreview(player, 6);
		test.assertTrue(live != null && live.live() && live.points().size() > 1 && live.blocked().isEmpty(), "Missing live route");
		test.assertTrue(VesselTool.updatePreview(player, 9) == null, "Unchanged aim rebuilt route");
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try
		{
			for (var preview : List.of(initial, blocked, live))
			{
				S2CVesselPreview.STREAM_CODEC.encode(buffer, preview);
				test.assertTrue(S2CVesselPreview.STREAM_CODEC.decode(buffer).equals(preview), "Preview packet changed");
			}
		}
		finally
		{
			buffer.release();
		}
		var area = new AABB(point, point.add(5, 0, 0)).inflate(0.25);
		var objects = WorldObjectManager.get(level);
		VesselTool.handle(player, (byte)1);
		test.assertTrue(objects.query(area).isEmpty(), "Enter built an unconfirmed live route");
		var click = new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(point.add(3, 0, 0), Direction.UP, start.east(3), false));
		VesselTool.use(player, click);
		var pinned = VesselTool.updatePreview(player, 12);
		test.assertTrue(pinned != null && pinned.waypoints().size() == 2 && pinned.points().equals(live.points()), "Waypoint lost route");
		player.moveTo(point.x + 5, point.y, point.z, 0, 90);
		var extended = VesselTool.updatePreview(player, 15);
		test.assertTrue(extended != null && extended.points().size() > pinned.points().size(), "Missing continuation");
		// Aim above the GameTest barrier roof.
		player.moveTo(point.x + 5, point.y + 16, point.z, 0, -90);
		test.assertTrue(pinned.equals(VesselTool.updatePreview(player, 18)), "Aiming away lost pinned route");
		player.moveTo(point.x + 5, point.y, point.z, 0, 90);
		player.setShiftKeyDown(true);
		VesselTool.use(player, new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(point.add(5, 0, 0), Direction.UP, start.east(5), false)));
		test.assertTrue(VesselTool.updatePreview(player, 21) == null, "Locked route still tracks aim");
		VesselTool.handle(player, (byte)1);
		test.assertTrue(objects.query(area).stream().anyMatch(snapshot -> snapshot.object() instanceof VesselObject vessel &&
				vessel.path().points().equals(extended.points())), "Built route differs from live preview");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void sourceOutline(GameTestHelper test)
	{
		var pos = test.absolutePos(new BlockPos(2, 2, 2));
		var tip = new Vec3(1.5 / 16, 9.0 / 16, 3.0 / 16);
		for (var facing : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST))
		{
			var state = Registration.BlockReg.NORPH_SOURCE.get().defaultBlockState().setValue(NorphSourceBlock.HORIZONTAL_FACING, facing);
			var shape = state.getShape(test.getLevel(), pos);
			var bounds = shape.bounds();
			test.assertTrue(bounds.minY == 0 && bounds.maxY == 14.0 / 16, "Source extends outside its visible height");
			var point = tip;
			test.assertTrue(shape.toAabbs().stream().anyMatch(box -> box.contains(point)), "Missing source tip facing " + facing);
			test.assertTrue(shape.toAabbs().stream().noneMatch(box -> box.contains(point.x, 0.25, point.z)),
					"Space under the tip should be empty");
			tip = new Vec3(1 - tip.z, tip.y, tip.x);
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void manipulatorModes(GameTestHelper test)
	{
		var stack = Registration.ItemReg.WRENCH.get().getDefaultInstance();
		test.assertTrue(VesselTool.mode(stack) == VesselTool.Mode.NORMAL, "Missing default mode");
		var colors = new HashSet<Integer>();
		for (var mode : VesselTool.Mode.values())
		{
			stack.set(Registration.DataComponentsReg.VESSEL_TOOL_MODE, mode);
			test.assertTrue(VesselTool.mode(stack.copy()) == mode && colors.add(mode.color()) && mode.color() >>> 24 == 255,
					"Manipulator mode must have a distinct opaque indicator");
		}
		test.succeed();
	}

	private static Attachments.Surface transmitter(GameTestHelper test, BlockPos start)
	{
		var level = test.getLevel();
		level.setBlockAndUpdate(start, Registration.BlockReg.NORPH.get().defaultBlockState());
		level.setBlockAndUpdate(start.above(), Registration.BlockReg.FLUID_TRANSMITTER.get().defaultBlockState().
				setValue(BioFluidTransmitterBlock.FACING, Direction.DOWN));
		test.runAfterDelay(2, () -> PeristalticNetwork.get(level).powerAt(start.above()));
		return new Attachments.Surface(start.above(), Direction.EAST, new Vec3(15.0 / 16, 0.15, 0.5));
	}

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
		var anchors = List.of(transmitter(test, start),
				new Attachments.Surface(start.east(7), Direction.UP, point));
		var id = UUID.randomUUID();
		var owner = UUID.randomUUID();
		var wall = new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("logging")));
		var old = VesselConstruction.planVessel(level, id, owner, VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow().withWall(wall);
		objects.add(old).orElseThrow();
		var receptor = ReceptorObject.mount(UUID.randomUUID(), owner, new Attachments.Along(id, 1, 0, 1),
				old.along(1, 0).orElseThrow(), old.path().radius(), new ReceptorConfiguration(ReceptorTypes.SERVO.get(), ReceptorSettings.DEFAULT));
		objects.add(receptor).orElseThrow();
		test.runAfterDelay(4, () ->
		{
			var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), old.path().points().getFirst()), Optional.empty());
			var cargo = net.enqueueFree(id, old.path().length() - 0.4, false, new StackResources.Item(Items.DIAMOND.getDefaultInstance()), origin, 0).orElseThrow();
			((BioFluidTransmitter)level.getBlockEntity(start.above())).setEnabled(false);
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
				test.assertTrue(decoded.wall().equals(wall) && splice.first().wall().equals(wall) && splice.second().wall().equals(wall),
						"Repair, serialization or splicing lost the selective wall");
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

	@GameTest(template = "vessel")
	public static void toolOnSupport(GameTestHelper test)
	{
		var level = test.getLevel();
		var objects = WorldObjectManager.get(level);
		var network = PeristalticNetwork.get(level);
		var start = test.absolutePos(new BlockPos(2, 1, 4));
		for (int i = 0; i <= 7; i++)
			level.setBlockAndUpdate(start.east(i), Blocks.OAK_LOG.defaultBlockState());
		var point = new Vec3(0.5, 1, 0.5);
		var anchors = List.of(transmitter(test, start),
				new Attachments.Surface(start.east(7), Direction.UP, point));
		var id = UUID.randomUUID();
		var vessel = VesselConstruction.planVessel(level, id, UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		objects.add(vessel).orElseThrow();
		test.runAfterDelay(4, () ->
		{
			var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().points().getFirst()), Optional.empty());
			var axe = new StackResources.Item(Items.IRON_AXE.getDefaultInstance());
			var cargo = network.enqueueFree(id, vessel.path().length() - 4, true, axe, origin, 0).orElseThrow();
			((BioFluidTransmitter)level.getBlockEntity(start.above())).setEnabled(false);
			test.runAfterDelay(5, () ->
			{
				test.assertTrue(level.getBlockState(start.east(3)).is(Blocks.STRIPPED_OAK_LOG), "Log was not stripped");
				var item = (StackResources.Item)network.cargo(cargo).orElseThrow().resource();
				test.assertTrue(item.stack().getDamageValue() == 1 && axe.stack().getDamageValue() == 0, "Incorrect tool wear");
				objects.remove(id, objects.find(id).orElseThrow().revision());
				test.succeed();
			});
		});
	}
}
