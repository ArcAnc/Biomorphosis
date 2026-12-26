/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.transport.peristalsis.TopologyGameTests;
import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.registration.Registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.Registration.ItemReg;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTypes;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.VoxelShapeHelper;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class BallisticGameTests
{
	@GameTest(template = "vessel")
	public static void oxidationThroughShell(GameTestHelper test)
	{
		var level = test.getLevel();
		var network = BallisticNetwork.get(level);
		var reactions = new BallisticReactions(network);
		var pos = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
		var water = new InteractionParticipant.FluidView(pos, level.getFluidState(pos));
		var at = Vec3.atCenterOf(pos);
		var origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		var shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		var copper = new StackResources.Item(Items.COPPER_BLOCK.getDefaultInstance());
		var exposure = new TransportCargo.Exposure(Database.rl("thermal/oxidize"), 9, level.getGameTime() - 100);
		for (int integrity = 1; integrity >= 0; integrity--)
		{
			var flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, integrity, 1);
			var cargo = TransportCargo.create(copper, origin, Optional.empty(), 0).withExposure(exposure).withMovement(flight);
			network.data.cargoes.put(cargo.id(), cargo);
			var contact = reactions.contact(cargo, at, List.of(), List.of(water));
			reactions.process(List.of(contact, contact));
			var after = network.data.cargoes.remove(cargo.id());
			var item = (StackResources.Item)after.resource();
			test.assertTrue(integrity == 0 ? item.stack().is(Items.EXPOSED_COPPER) && after.exposures().isEmpty() :
					item.stack().is(Items.COPPER_BLOCK) && after.exposures().equals(cargo.exposures()), "Incorrect shell exposure");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void recoverBrokenOrgan(GameTestHelper test)
	{
		var level = test.getLevel();
		var pos = test.absolutePos(new BlockPos(3, 2, 3));
		var owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OrganTester"));
		level.setBlock(pos.below(), BlockReg.NORPH.get().defaultBlockState(), 2);
		var block = BlockReg.BALLISTIC_LAUNCHER.get();
		level.setBlock(pos, block.defaultBlockState(), 2);
		block.setPlacedBy(level, pos, level.getBlockState(pos), owner, block.asItem().getDefaultInstance());
		var network = BallisticNetwork.get(level);
		var fluid = new StackResources.Fluid(new FluidStack(Fluids.WATER, 1500));
		test.assertTrue(network.insert(pos, fluid, false, false) == 1500, "Could not fill launcher");
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		var held = network.held().stream().filter(cargo -> cargo.origin().owner().equals(Optional.of(owner.getUUID()))).
				findFirst().orElseThrow();
		var handler = TopologyGameTests.induce(test, owner, pos);
		test.runAfterDelay(22, () ->
		{
			test.assertTrue(network.cargo(held.id()).isEmpty() && handler.getFluidInTank(0).getAmount() == 1500,
					"Lost fluid from broken launcher");
			owner.moveTo(pos.getX(), pos.getY() + 1, pos.getZ(), 0, 90);
			var menu = new SpleenMenu(1, owner.getInventory(), handler);
			menu.clicked(0, 0, ClickType.PICKUP, owner);
			test.assertTrue(menu.getCarried().isEmpty(), "A preview capsule became a real item");
			menu.setCarried(Items.BUCKET.getDefaultInstance());
			menu.clicked(0, 0, ClickType.PICKUP, owner);
			test.assertTrue(menu.getCarried().is(Items.WATER_BUCKET) && handler.getFluidInTank(0).getAmount() == 500,
					"Failed to fill bucket from selected slot");
			test.assertTrue(handler.fill(fluid.stack(), IFluidHandler.FluidAction.EXECUTE) == 0 &&
					handler.drain(500, IFluidHandler.FluidAction.SIMULATE).getAmount() == 500 &&
					handler.drain(200, IFluidHandler.FluidAction.EXECUTE).getAmount() == 200, "Invalid fluid output");
			TopologyGameTests.removeOrgan(handler);
			test.assertTrue(network.cargo(held.id()).orElseThrow().resource().amount() == 300, "Wrong fluid remainder");
			network.data.cargoes.remove(held.id());
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void verticalLauncherShape(GameTestHelper test)
	{
		var state = BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState();
		var level = test.getLevel();
		var pos = test.absolutePos(new BlockPos(2, 2, 2));
		var shape = state.getShape(level, pos);
		test.assertTrue(shape.bounds().maxY == 14.375 / 16, "Unexpected upright muzzle height");
		// Shapes.or can split symmetric geometry into asymmetric boxes. Check the whole barrel.
		var barrel = Shapes.join(shape, Shapes.box(0, 7.75 / 16, 0, 1, 1, 1), BooleanOp.AND);
		var opposite = VoxelShapeHelper.rotate(barrel, VoxelShapeHelper.BLOCK_ROT_Y_180);
		test.assertTrue(!Shapes.joinIsNotEmpty(barrel, opposite, BooleanOp.NOT_SAME), "Launcher barrel is off axis");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void manualLaunch(GameTestHelper test)
	{
		var level = test.getLevel();
		var network = BallisticNetwork.get(level);
		var launcher = test.absolutePos(new BlockPos(2, 2, 3));
		var receiver = launcher.east(6);
		for (var pos : List.of(launcher, receiver))
			level.setBlock(pos.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
		test.assertTrue(network.configure(launcher, receiver, false), "Cannot bind launcher");
		var velocity = BallisticMedium.trajectory(level, BallisticSweep.pivot(launcher), receiver, false, launcher).orElseThrow();
		test.assertTrue(!network.aim(launcher, Vec3.ZERO) && !network.aim(launcher, new Vec3(0, 2, 0)) &&
				!network.aim(launcher, new Vec3(Double.NaN, 0, 0)), "Invalid manual velocity accepted");
		test.assertTrue(network.aim(launcher, velocity) && network.organ(launcher).receiver().isEmpty(), "Manual aim kept old target");
		var prediction = BallisticSweep.predict(level, launcher, velocity, false, ignored -> List.of());
		test.assertTrue(prediction.outcome() == BallisticSweep.Outcome.RECEIVER && prediction.receiver().orElseThrow().equals(receiver),
				"Preview did not identify the receiver");
		var path = prediction.points();
		test.assertTrue(path.getLast().distanceTo(BallisticSweep.receiverRim(receiver)) < 0.35, "Preview missed receiver");
		var stock = new StackResources.Item(new ItemStack(Items.IRON_INGOT, 3));
		test.assertTrue(network.insert(launcher, stock, false, false) == 3, "Cannot load manual launcher");
		var registry = level.registryAccess();
		var saved = BallisticData.load(network.data.save(new CompoundTag(), registry), registry);
		test.assertTrue(saved.writable && saved.organs.get(launcher).velocity().orElseThrow().equals(velocity), "Manual aim lost on reload");
		test.runAfterDelay(56, () ->
		{
			test.assertTrue(network.organ(launcher).items().isEmpty() && network.aim(launcher).orElseThrow().equals(velocity),
					"Unaddressed launcher did not fire or forgot its aim");
			test.assertTrue(network.extract(receiver, false, 3, false).filter(resource ->
					resource.sameVariant(stock) && resource.amount() == 3).isPresent(), "Receiver missed unaddressed cargo");
			test.assertTrue(network.configure(launcher, receiver, true) && network.aim(launcher).isEmpty(), "Binding kept manual aim");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void muzzleAndCapture(GameTestHelper test)
	{
		var level = test.getLevel();
		var launcher = test.absolutePos(new BlockPos(2, 2, 2));
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		var pivot = Vec3.atBottomCenterOf(launcher).add(0, 7.6 / 16, 0);
		var from = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), launcher), Direction.UP);
		var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), pivot), Optional.of(from));
		for (var receiver : List.of(launcher.east(7), launcher.east(3).south(4), launcher.east(6).above(),
				launcher.east(6).below(), launcher.east(2)))
		{
			level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
			checkFlight(test, origin, receiver, Vec3.ZERO);
			checkFlight(test, origin, receiver, new Vec3(0, 1, 0));
			level.setBlock(receiver, Blocks.AIR.defaultBlockState(), 2);
		}

		level.setBlock(launcher.east(), Blocks.STONE.defaultBlockState(), 2);
		var blocked = BallisticSweep.scan(level, pivot.add(6.75 / 16, 0, 0), pivot.add(1, 0, 0), false, launcher);
		var miss = BallisticSweep.predict(level, launcher, new Vec3(1, 0, 0), false, ignored -> List.of());
		test.assertTrue(miss.outcome() == BallisticSweep.Outcome.IMPACT && miss.receiver().isEmpty(), "Wall counted as a catch");
		test.assertTrue(blocked.orElseThrow().hit().isPresent(), "The launch sweep must still hit the adjacent wall");
		test.succeed();
	}

	private static void checkFlight(GameTestHelper test, TransportCargo.Origin origin, BlockPos receiver, Vec3 direction)
	{
		var level = test.getLevel();
		var medium = TransportRegistries.BALLISTIC.get();
		var target = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), receiver), Direction.UP);
		var cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.STONE)), origin, Optional.of(target), 0);
		var launch = new TransportMedium.Launch(Optional.of(target), direction);
		var shot = medium.start(level, cargo, launch).orElseThrow();
		var velocity = ((BallisticMedium.Flight)shot.movement().orElseThrow()).velocity();
		var muzzle = origin.position().position().add(velocity.normalize().scale(6.75 / 16));
		test.assertTrue(shot.position().position().distanceTo(muzzle) < 1e-6, "Capsule missed the muzzle");
		for (int tick = 0; tick < 50; tick++)
		{
			var motion = medium.move(level, shot, (BallisticMedium.Flight)shot.movement().orElseThrow());
			test.assertTrue(motion.hit().isEmpty(), "Unexpected obstacle on the way to " + receiver);
			if (motion.capture().isPresent())
			{
				test.assertTrue(motion.capture().get().pos().equals(receiver), "Wrong receiver");
				test.assertTrue(motion.step().sweep().getLast().y < receiver.getY() + 1.05, "Capture above the petals");
				return;
			}
			shot = shot.advanced(motion.step());
		}
		test.fail("Missed receiver at " + receiver);
	}

	@GameTest(template = "vessel")
	public static void toolContact(GameTestHelper test)
	{
		var level = test.getLevel();
		var pos = test.absolutePos(new BlockPos(4, 2, 3));
		var axe = new ItemStack(Items.IRON_AXE);
		var log = Blocks.OAK_LOG.defaultBlockState();
		var sealed = contact(test, pos, log, axe, true);
		test.assertTrue(level.getBlockState(pos) == log && sealed.getDamageValue() == 0, "Sealed tools must be isolated");
		Consumer<BlockEvent.BlockToolModificationEvent> cancel = event ->
		{
			if (event.getLevel() == level && pos.equals(event.getPos()) && !event.isSimulated())
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(cancel);
		try
		{
			var cancelled = contact(test, pos, log, axe, false);
			test.assertTrue(level.getBlockState(pos) == log && cancelled.getDamageValue() == 0, "Cancelled action charged the axe");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(cancel);
		}
		var used = contact(test, pos, log, axe, false);
		test.assertTrue(level.getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG) && used.getDamageValue() == 1, "Axe failed");
		var rejected = contact(test, pos, Blocks.STONE.defaultBlockState(), axe, false);
		test.assertTrue(rejected.getDamageValue() == 0 && level.getBlockState(pos).is(Blocks.STONE), "Rejected tool wore out");
		axe.setDamageValue(axe.getMaxDamage() - 1);
		test.assertTrue(contact(test, pos, log, axe, false).isEmpty(), "Broken tool stayed in transit");
		var campfire = Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false);
		var charges = contact(test, pos, campfire, new ItemStack(Items.FIRE_CHARGE, 2), false);
		test.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.LIT) && charges.getCount() == 1, "Charge not spent");
		var hoe = contact(test, pos, BlockReg.NORPHED_DIRT_1.get().defaultBlockState(), new ItemStack(ItemReg.FLESH_HOE.get()), false);
		test.assertTrue(level.getBlockState(pos).is(BlockReg.BIO_FARMLAND.get()) && hoe.getDamageValue() == 1, "Bio till failed");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void treeProtection(GameTestHelper test)
	{
		var level = test.getLevel();
		var base = test.absolutePos(new BlockPos(4, 2, 3));
		level.setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
		for (int i = 0; i < 3; i++)
			level.setBlockAndUpdate(base.above(i), Blocks.OAK_LOG.defaultBlockState());
		for (var face : Direction.Plane.HORIZONTAL)
			level.setBlockAndUpdate(base.above(2).relative(face), Blocks.OAK_LEAVES.defaultBlockState().
					setValue(BlockStateProperties.PERSISTENT, true));
		var axe = new ItemStack(Items.IRON_AXE);
		var air = Blocks.AIR.defaultBlockState();
		var after = contact(test, base.east(), air, axe, false);
		test.assertTrue(after.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Decorative leaves counted as a crown");
		for (var face : Direction.Plane.HORIZONTAL)
			level.setBlockAndUpdate(base.above(2).relative(face), Blocks.OAK_LEAVES.defaultBlockState());
		var sealed = contact(test, base.east(), air, axe, true);
		test.assertTrue(sealed.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Sealed axe cut a tree");
		Consumer<BlockEvent.BreakEvent> protect = event ->
		{
			if (event.getLevel() == level && event.getPos().equals(base.above()))
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(protect);
		try
		{
			var cancelled = contact(test, base.east(), air, axe, false);
			test.assertTrue(cancelled.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Partial cut after veto");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(protect);
		}
		axe.setDamageValue(axe.getMaxDamage() - 1);
		test.assertTrue(contact(test, base.east(), air, axe, false).isEmpty(), "Worn axe did not break");
		test.assertTrue(level.isEmptyBlock(base) && level.getBlockState(base.above()).is(Blocks.OAK_LOG), "Cut continued after break");
		var top = base.above(2);
		test.assertTrue(level.getBlockState(top.north()).is(Blocks.OAK_LEAVES), "Crown cleared after partial cut");
		level.setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());
		Consumer<BlockEvent.BreakEvent> protectLeaf = event ->
		{
			if (event.getLevel() == level && event.getPos().equals(top.north()))
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(protectLeaf);
		try
		{
			var used = contact(test, base.east(), air, new ItemStack(Items.IRON_AXE), false);
			test.assertTrue(used.getDamageValue() == 3, "Extra durability cost for leaves");
			test.assertTrue(level.getBlockState(top.north()).is(Blocks.OAK_LEAVES), "Protected leaf removed");
			test.assertTrue(level.isEmptyBlock(top.south()), "Crown did not clear immediately");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(protectLeaf);
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void reactionDatapack(GameTestHelper test)
	{
		var level = test.getLevel();
		var files = FileToIdConverter.json("transport_reactions");
		var catalog = InteractionCatalog.get(level);
		var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		for (var file : files.listMatchingResources(level.getServer().getResourceManager()).keySet())
		{
			var id = files.fileToId(file);
			var rule = catalog.get(id).orElseThrow(() -> new IllegalStateException("Missing reaction " + id));
			var encoded = InteractionReaction.CODEC.encodeStart(ops, rule).getOrThrow();
			InteractionReaction.CODEC.parse(ops, encoded).getOrThrow();
		}
		var mine = Database.rl("farm/mine");
		var sow = Database.rl("farm/sow");
		var filter = new VesselProfiles.Exchange(true, 0.5, List.of(mine, sow), List.of(mine));
		test.assertTrue(filter.permits(sow) && !filter.permits(mine) && !filter.permits(Database.rl("thermal/ignite")), "Exchange filtering");
		test.assertTrue(ShellProfile.get(level, Database.rl("phase")).orElseThrow().portal(), "Missing phase shell");
		test.assertTrue(ShellProfile.get(level, Database.rl("permeable")).orElseThrow().permeable(), "Missing permeable shell");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void hostPermission(GameTestHelper test)
	{
		var level = test.getLevel();
		var tag = Database.rl("miner");
		var host = UUID.randomUUID();
		var at = Vec3.atCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
		var view = new InteractionParticipant.ObjectView(host, 1, VesselTypes.VESSEL.get(), Optional.empty(), Set.of(tag), true);
		var condition = InteractionCatalog.get(level).get(Database.rl("farm/mine")).orElseThrow().conditions().getFirst();
		for (var id : List.of(host, UUID.randomUUID()))
		{
			var contact = new InteractionContact(id, new TransportLocation(level.dimension(), at), TransportRegistries.PERISTALTIC.get(),
					Vec3.ZERO, new InteractionContact.Environment(0, false, false, 0, false), List.of(view), VesselProfiles.Exchange.STANDARD);
			test.assertTrue(condition.test(contact, Map.of("host", view), 0) == id.equals(host), "Mining permission leaked to adjacent vessel");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void rejectOverflow(GameTestHelper test)
	{
		var pos = test.absolutePos(new BlockPos(3, 2, 3));
		var level = test.getLevel();
		var water = Blocks.WATER.defaultBlockState();
		level.setBlock(pos, water, 2);
		var fluid = new InteractionParticipant.FluidView(pos, water.getFluidState());
		var data = BallisticNetwork.get(level).data;
		var ids = new HashSet<UUID>();
		var origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), Vec3.atCenterOf(pos)), Optional.empty());
		var bottles = new StackResources.Item(new ItemStack(Items.GLASS_BOTTLE, 2));
		try
		{
			int fill = BallisticData.MAX_RESOURCES - data.resources() - 1;
			for (int i = 0; i < fill; i++)
			{
				var cargo = TransportCargo.create(bottles, origin, Optional.empty(), 0);
				ids.add(cargo.id());
				data.cargoes.put(cargo.id(), cargo);
			}
			var result = react(test, pos, bottles, fluid, false).orElseThrow();
			test.assertTrue(result.amount() == 2 && result.variant().equals(bottles.variant()), "Rejected split lost its input");
			test.assertTrue(data.resources() == BallisticData.MAX_RESOURCES - 1, "Overflow created a product");
		}
		finally
		{
			ids.forEach(data.cargoes :: remove);
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void plantProtection(GameTestHelper test)
	{
		var soil = test.absolutePos(new BlockPos(4, 2, 4));
		var level = test.getLevel();
		var farmland = Blocks.FARMLAND.defaultBlockState();
		Consumer<BlockEvent.EntityPlaceEvent> protect = event ->
		{
			if (event.getPos().equals(soil.above()))
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(protect);
		try
		{
			var seeds = contact(test, soil, farmland, Items.WHEAT_SEEDS.getDefaultInstance(), false);
			test.assertTrue(seeds.is(Items.WHEAT_SEEDS) && level.isEmptyBlock(soil.above()), "Denied planting changed world or cargo");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(protect);
		}
		var used = contact(test, soil, farmland, Items.WHEAT_SEEDS.getDefaultInstance(), false);
		test.assertTrue(used.isEmpty() && level.getBlockState(soil.above()).is(Blocks.WHEAT), "Planting failed after cancellation");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void animalContacts(GameTestHelper test)
	{
		var pos = test.absolutePos(new BlockPos(3, 2, 3));
		var sheep = test.spawn(EntityType.SHEEP, new BlockPos(3, 2, 3));
		var actor = new InteractionParticipant.EntityView(sheep.getUUID(), EntityType.SHEEP.builtInRegistryHolder(), Vec3.ZERO);
		var shears = new StackResources.Item(Items.SHEARS.getDefaultInstance());
		var used = (StackResources.Item)react(test, pos, shears, actor, false).orElseThrow();
		test.assertTrue(sheep.isSheared() && used.stack().getDamageValue() == 1, "Sheep shearing");
		var again = (StackResources.Item)react(test, pos, used, actor, false).orElseThrow();
		test.assertTrue(again.stack().getDamageValue() == 1, "Sheared twice");
		var wheat = new StackResources.Item(new ItemStack(Items.WHEAT, 2));
		test.assertTrue(react(test, pos, wheat, actor, false).orElseThrow().amount() == 1 && sheep.isInLove(), "Wheat feeding");
		sheep.igniteForSeconds(2);
		var water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 50));
		test.assertTrue(react(test, pos, water, actor, false).orElseThrow().amount() == 25 && !sheep.isOnFire(), "Douse burning sheep");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void impactTargets(GameTestHelper test)
	{
		var local = new BlockPos(3, 2, 3);
		var pos = test.absolutePos(local);
		var anvil = new StackResources.Item(Items.ANVIL.getDefaultInstance());
		var cow = test.spawn(EntityType.COW, local);
		var animal = new InteractionParticipant.EntityView(cow.getUUID(), EntityType.COW.builtInRegistryHolder(), Vec3.ZERO);
		float health = cow.getHealth();
		test.assertTrue(react(test, pos, anvil, animal, false).isPresent() && cow.getHealth() == health, "Friendly target was hit");
		var zombie = test.spawn(EntityType.ZOMBIE, local);
		var hostile = new InteractionParticipant.EntityView(zombie.getUUID(), EntityType.ZOMBIE.builtInRegistryHolder(), Vec3.ZERO);
		float before = zombie.getHealth();
		test.assertTrue(react(test, pos, anvil, hostile, false).isEmpty() && zombie.getHealth() < before, "Hostile impact failed");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void farmContacts(GameTestHelper test)
	{
		var level = test.getLevel();
		var soil = test.absolutePos(new BlockPos(3, 2, 3));
		var farmland = Blocks.FARMLAND.defaultBlockState();
		level.setBlock(soil, farmland, 2);
		var water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 100));
		var rest = react(test, soil, water, new InteractionParticipant.BlockView(soil, farmland), false);
		test.assertTrue(rest.orElseThrow().amount() == 90 && level.getBlockState(soil).getValue(BlockStateProperties.MOISTURE) == 7,
				"Hydration must spend exactly 10 mB");
		var wheat = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		var hoe = contact(test, soil.above(), wheat, Items.IRON_HOE.getDefaultInstance(), false);
		test.assertTrue(hoe.getDamageValue() == 1 && level.getBlockState(soil.above()) != wheat, "Mature crop was not harvested once");
		var second = contact(test, soil.above(), Blocks.WHEAT.defaultBlockState(), hoe, false);
		test.assertTrue(second.getDamageValue() == 1, "Immature crop damaged hoe");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void containerContacts(GameTestHelper test)
	{
		var pos = test.absolutePos(new BlockPos(3, 2, 3));
		var cow = test.spawn(EntityType.COW, new BlockPos(3, 2, 3));
		var animal = new InteractionParticipant.EntityView(cow.getUUID(), EntityType.COW.builtInRegistryHolder(), Vec3.ZERO);
		var bucket = new StackResources.Item(Items.BUCKET.getDefaultInstance());
		var milk = react(test, pos, bucket, animal, false);
		test.assertTrue(((StackResources.Item)milk.orElseThrow()).stack().is(Items.MILK_BUCKET), "Failed to milk cow");
		var level = test.getLevel();
		level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
		var fluid = new InteractionParticipant.FluidView(pos, level.getFluidState(pos));
		var bottle = new StackResources.Item(Items.GLASS_BOTTLE.getDefaultInstance());
		var water = react(test, pos, bottle, fluid, false);
		test.assertTrue(((StackResources.Item)water.orElseThrow()).stack().is(Items.POTION), "Failed to fill bottle");
		test.assertTrue(react(test, pos, bottle, fluid, true).orElseThrow().variant().equals(bottle.variant()), "Sealed bottle changed");
		test.succeed();
	}

	private static ItemStack contact(GameTestHelper test, BlockPos pos, BlockState state, ItemStack stack, boolean sealed)
	{
		var level = test.getLevel();
		level.setBlock(pos, state, 2);
		var after = react(test, pos, new StackResources.Item(stack), new InteractionParticipant.BlockView(pos, state), sealed);
		return after.isEmpty() ? ItemStack.EMPTY : ((StackResources.Item)after.get()).stack();
	}

	private static Optional<TransportResource> react(GameTestHelper test, BlockPos pos, TransportResource input,
													 InteractionParticipant actor, boolean sealed)
	{
		var level = test.getLevel();
		var network = BallisticNetwork.get(level);
		var reactions = new BallisticReactions(network);
		var at = Vec3.atCenterOf(pos).add(0, 0.64, 0);
		var origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		var shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		var flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, sealed ? 1 : 0, 1);
		var cargo = TransportCargo.create(input, origin, Optional.empty(), 0).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		var sample = reactions.contact(cargo, at, List.of(), List.of(actor));
		reactions.process(List.of(sample, sample));
		var after = network.data.cargoes.remove(cargo.id());
		return Optional.ofNullable(after).map(TransportCargo :: resource);
	}
}
