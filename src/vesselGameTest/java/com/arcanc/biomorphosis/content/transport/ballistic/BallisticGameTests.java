/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCondition;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.peristalsis.TopologyGameTests;
import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.network.packets.C2SLaunchSettings;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticAim;
import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.FluidReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDomain;
import com.arcanc.biomorphosis.content.transport.TransportDomainResolver;
import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.transport.TransportLoad;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.vessel.SpleenInventory;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.VoxelShapeHelper;
import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class BallisticGameTests
{
	private static void verifyResources(GameTestHelper test, BallisticData data)
	{
		int count = data.cargoes.size() + data.spleens.size();
		for (BallisticData.Organ organ : data.organs.values())
		{
			if (organ.items().isPresent())
				count++;
			if (organ.fluid().isPresent())
				count++;
		}
		test.assertTrue(data.resources() == count, "Ballistic resource counter differs from a full recount");
	}

	@GameTest(template = "vessel")
	public static void organService(GameTestHelper test)
	{
		BallisticData data = new BallisticData();
		TransportResource item = new StackResources.Item(new ItemStack(Items.IRON_INGOT, 3));
		TransportResource water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 350));
		int interval = BallisticNetwork.ORGAN_INTERVAL;
		int limit = BallisticNetwork.ORGAN_CHECKS_PER_TICK;
		List<BlockPos> positions = new ArrayList<>();
		for (int index = 1; index <= limit * 2 + 1; index++)
		{
			BlockPos pos = new BlockPos(-index * interval, 2, 3);
			positions.add(pos);
			BallisticData.Organ organ = new BallisticData.Organ(pos).withResource(false, Optional.of(item));
			data.put(organ);
			verifyResources(test, data);
			data.put(organ.withResource(true, Optional.of(water)));
			verifyResources(test, data);
		}
		BlockPos first = positions.getFirst();
		BlockPos other = first.east();
		data.put(new BallisticData.Organ(other).withResource(false, Optional.of(item)));
		long phase = Math.floorMod(first.hashCode(), interval);
		test.assertTrue(data.serviceBatch(phase).equals(positions.subList(0, limit)), "Wrong phase or service budget");
		data.put(data.organs.get(first).launched(false, Optional.of(item.withAmount(1))));
		verifyResources(test, data);
		data.put(data.organs.get(first).launched(false, Optional.empty()));
		verifyResources(test, data);
		data.removeOrgan(positions.get(1));
		data.removeOrgan(positions.get(1));
		verifyResources(test, data);
		test.assertTrue(data.serviceBatch(phase + interval).equals(positions.subList(limit, 2 * limit)) &&
				data.serviceBatch(phase + 2L * interval).getFirst().equals(positions.getLast()), "Service rotation lost its place");
		RegistryAccess registry = test.getLevel().registryAccess();
		BallisticData restored = BallisticData.load(data.save(new CompoundTag(), registry), registry);
		verifyResources(test, restored);
		test.assertTrue(restored.resources() == data.resources() &&
				restored.serviceBatch(Math.floorMod(other.hashCode(), interval)).equals(List.of(other)), "Load lost organ index");
		restored.put(restored.organs.get(other).launched(false, Optional.empty()));
		verifyResources(test, restored);
		for (BlockPos pos : positions)
			restored.removeOrgan(pos);
		for (int tick = 0; tick < interval; tick++)
			test.assertTrue(restored.serviceBatch(tick).isEmpty(), "Removed organ remained scheduled");
		verifyResources(test, restored);
		test.succeed();
	}

	@GameTest(template = "vessel", batch = "charged_path", timeoutTicks = 150)
	public static void chargedPath(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos launcher = test.absolutePos(new BlockPos(2, 2, 3));
		BlockPos receiver = launcher.east(6);
		for (BlockPos pos : List.of(launcher, receiver))
			level.setBlock(pos.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
		network.configure(launcher, receiver, false);
		network.insert(launcher, new StackResources.Item(new ItemStack(Items.IRON_INGOT, 3)), false, false);
		Vec3 preferred = BallisticMedium.trajectory(level, BallisticSweep.pivot(launcher), receiver, false, launcher).orElseThrow();
		test.runAfterDelay(21, () ->
		{
			test.assertTrue(level.getBlockEntity(launcher) instanceof BioBallisticOrganBlockEntity organ &&
					organ.aimTarget() != null, "Launcher did not begin charging");
			for (int y = 0; y < 5; y++)
				level.setBlock(launcher.east(3).above(y), Blocks.STONE.defaultBlockState(), 2);
		});
		test.runAfterDelay(48, () ->
		{
			test.assertTrue(network.organ(launcher).items().orElseThrow().amount() == 3, "Shot used a newly blocked arc");
			for (int y = 0; y < 5; y++)
				level.setBlock(launcher.east(3).above(y), Blocks.AIR.defaultBlockState(), 2);
			verifyResources(test, network.data);
		});
		test.succeedWhen(() ->
		{
			test.assertTrue(network.organ(receiver).items().map(TransportResource :: amount).orElse(0) == 3 &&
					network.organ(launcher).items().isEmpty(), "Launcher did not resume after path cleared");
			test.assertTrue(level.getBlockEntity(launcher) instanceof BioBallisticOrganBlockEntity organ &&
					BioBallisticOrganBlockEntity.Aim.fromVelocity(preferred).equals(organ.aimStart()), "Preferred arc did not reopen");
			verifyResources(test, network.data);
		});
	}

	@GameTest(template = "vessel")
	public static void missingPortalExit(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		ServerLevel other = level.getServer().getLevel(Level.NETHER);
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos entry = test.absolutePos(new BlockPos(4, 3, 4));
		level.setBlock(entry, Blocks.NETHER_PORTAL.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		Vec3 start = Vec3.atCenterOf(entry).add(0, 0, -0.75);
		Vec3 velocity = new Vec3(0, 0, 1.5);
		test.assertTrue(BallisticSweep.portalEntry(level, start, start.add(velocity)).isPresent(), "Missing portal entrance");
		int x = entry.getX() >> 7;
		int z = entry.getZ() >> 7;
		boolean unloaded = other != null && other.getChunkSource().getChunkNow(x, z) == null;
		ResourceLocation phase = Database.rl("phase");
		ShellProfile profile = ShellProfile.get(level, phase).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(velocity, Optional.of(phase), profile, 2, 7);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.GOLD_INGOT, 4)),
				new TransportCargo.Origin(network.location(start), Optional.empty()), Optional.empty(), 0).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		test.runAfterDelay(1, () ->
		{
			TransportCargo moved = network.data.cargoes.remove(cargo.id());
			test.assertTrue(moved != null && moved.position().equals(network.location(start.add(velocity))) &&
					moved.origin().equals(cargo.origin()) && moved.resource() == cargo.resource() &&
					((BallisticMedium.Flight)moved.movement().orElseThrow()).age() == 8, "Failed transfer changed flight");
			if (other != null)
				test.assertTrue(BallisticNetwork.get(other).cargo(cargo.id()).isEmpty() &&
						(!unloaded || other.getChunkSource().getChunkNow(x, z) == null), "Forced portal exit chunk or duplicated cargo");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void waterCompletion(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WaterTester"));
		BlockPos pos = test.absolutePos(new BlockPos(3, 3, 3));
		Vec3 at = Vec3.atCenterOf(pos);
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -0.4, 0), Optional.of(ShellProfile.STANDARD), shell, 0, 2);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty(), Optional.of(owner.getUUID()));
		Consumer<BlockEvent.EntityPlaceEvent> deny = event ->
		{
			if (event.getPos().equals(pos))
				event.setCanceled(true);
		};
		for (int scenario = 0; scenario < 3; scenario++)
		{
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
			FluidStack water = new FluidStack(Fluids.WATER, 1350);
			if (scenario == 2)
				water.set(DataComponents.CUSTOM_NAME, Component.literal("Protected"));
			TransportCargo cargo = TransportCargo.create(new StackResources.Fluid(water), origin, Optional.empty(), 0).withMovement(flight);
			network.data.cargoes.put(cargo.id(), cargo);
			if (scenario == 1)
				NeoForge.EVENT_BUS.addListener(deny);
			try
			{
				network.finish(cargo, owner);
				network.finish(cargo, owner);
			}
			finally
			{
				if (scenario == 1)
					NeoForge.EVENT_BUS.unregister(deny);
			}
			boolean placed = level.getFluidState(pos).isSource();
			List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 1, 1, 1));
			test.assertTrue(placed == (scenario == 0) && drops.size() == 1 && network.cargo(cargo.id()).isEmpty(),
					"Incorrect water placement or repeated residue in case " + scenario);
			ItemStack residue = drops.getFirst().getItem().copy();
			drops.getFirst().discard();
			FluidStack rest = FluidCapsuleItem.getFluid(residue);
			test.assertTrue(FluidStack.isSameFluidSameComponents(rest, water) && rest.getAmount() + (placed ? 1000 : 0) == 1350,
					"Water or components missing after spill");
			if (scenario == 0)
			{
				BlockPos tank = pos.east(2);
				try (TransferFixture handler = new TransferFixture(level, tank, true, TransferFixture.Change.SHORT, 125))
				{
					owner.setItemInHand(InteractionHand.MAIN_HAND, residue);
					UseOnContext click = new UseOnContext(owner, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(tank), Direction.UP, tank, false));
					int before = handler.balance();
					residue.getItem().useOn(click);
					test.assertTrue(handler.balance() - before == 125 && FluidCapsuleItem.getFluid(residue).getAmount() == 225,
							"Partial transfer used simulated amount");
				}
			}
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void refusedRelease(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ReleaseTester"));
		BlockPos pos = test.absolutePos(new BlockPos(3, 3, 3));
		TransportLocation at = network.location(Vec3.atCenterOf(pos));
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty(), Optional.of(owner.getUUID()));
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -0.4, 0), Optional.of(ShellProfile.STANDARD), shell, 0, 2);
		StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 1350));
		TransportCargo cargo = TransportCargo.create(water, origin, Optional.empty(), 0).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		List<ItemEntity> attempts = new ArrayList<>();
		Consumer<EntityJoinLevelEvent> cancel = event ->
		{
			if (event.getEntity() instanceof ItemEntity drop && drop.blockPosition().equals(pos))
			{
				attempts.add(drop);
				event.setCanceled(true);
			}
		};
		NeoForge.EVENT_BUS.addListener(cancel);
		try
		{
			network.finish(cargo, owner);
			network.finish(cargo, owner);
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(cancel);
		}
		TransportCargo held = network.cargo(cargo.id()).orElseThrow();
		test.assertTrue(attempts.size() == 1 && level.getFluidState(pos).isSource() && held.resource().amount() == 350 &&
				held.movement().isEmpty() && held.origin().equals(origin), "Cancelled drop duplicated water or lost residue");
		network.data.cargoes.remove(cargo.id());
		TransportLocation missing = network.location(new Vec3(24000000.5, 80, 24000000.5));
		TransportCargo remote = cargo.revise(water, Optional.empty(), missing, false, Optional.of(flight));
		network.data.cargoes.put(remote.id(), remote);
		network.finish(remote, owner);
		TransportCargo retained = network.data.cargoes.remove(remote.id());
		test.assertTrue(!missing.isAvailable(level) && retained.movement().isEmpty() && retained.resource().amount() == 1350,
				"Unavailable completion forced a chunk or lost fluid");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void ruptureReaction(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
		level.setBlock(pos.above(), Blocks.WATER.defaultBlockState(), 2);
		Vec3 at = Vec3.atCenterOf(pos.above()).add(0, 0.3, 0);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, 0.1, 1);
		TransportCargo.Exposure exposure = new TransportCargo.Exposure(Database.rl("thermal/oxidize"), 9, level.getGameTime() - 2);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(Items.COPPER_BLOCK.getDefaultInstance()), origin,
				Optional.empty(), 0).withExposure(exposure).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		test.runAfterDelay(2, () ->
		{
			List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 2, 2, 2));
			test.assertTrue(network.cargo(cargo.id()).isEmpty() && drops.size() == 1 &&
					drops.getFirst().getItem().is(Items.EXPOSED_COPPER) && drops.getFirst().getItem().getCount() == 1,
					"Shell rupture lost or duplicated oxidation result");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void consecutivePenetrations(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BreakTester"));
		BlockPos start = test.absolutePos(new BlockPos(2, 3, 3));
		for (int index = 1; index <= 3; index++)
			level.setBlock(start.east(index), Blocks.GLASS.defaultBlockState(), 2);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(Vec3.atCenterOf(start)), Optional.empty(), Optional.of(owner.getUUID()));
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight initial = new BallisticMedium.Flight(new Vec3(2.5, 0, 0), Optional.of(ShellProfile.STANDARD), shell, shell.strength(), 1);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.IRON_INGOT, 32)), origin, Optional.empty(), 0).
				withMovement(initial);
		Consumer<BlockEvent.BreakEvent> deny = event ->
		{
			if (event.getPos().equals(start.east()))
				event.setCanceled(true);
		};
		for (int index = 1; index <= 3; index++)
		{
			BallisticMedium.Flight before = (BallisticMedium.Flight)cargo.movement().orElseThrow();
			BallisticMedium.Motion motion = before.medium().move(level, cargo, before);
			BallisticImpactResolver.Impact impact = BallisticImpactResolver.select(new BallisticNetwork.Movement(cargo, motion), Optional.empty()).orElseThrow();
			TransportCargo moved = cargo.advanced(motion.step());
			network.data.cargoes.put(moved.id(), moved);
			if (index == 1)
			{
				NeoForge.EVENT_BUS.addListener(deny);
				try
				{
					test.assertTrue(!network.penetrate(impact, moved, motion.step().state(), owner) &&
							network.cargo(moved.id()).orElseThrow() == moved && level.getBlockState(start.east()).is(Blocks.GLASS),
							"Break cancellation changed flight or glass");
				}
				finally
				{
					NeoForge.EVENT_BUS.unregister(deny);
				}
			}
			boolean broken = network.penetrate(impact, moved, motion.step().state(), owner);
			cargo = network.cargo(moved.id()).orElseThrow();
			test.assertTrue(broken == (index <= 2) && level.isEmptyBlock(start.east(index)) == broken &&
					cargo.resource().amount() == 32, "Incorrect penetration or domain budget at " + index);
			if (broken)
				test.assertTrue(((BallisticMedium.Flight)cargo.movement().orElseThrow()).integrity() == before.integrity() - 0.5 &&
						!network.penetrate(impact, moved, motion.step().state(), owner), "Stale impact charged twice");
		}
		network.data.cargoes.remove(cargo.id());
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void competingCaptures(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos pos = test.absolutePos(new BlockPos(4, 2, 4));
		level.setBlock(pos, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
		StackResources.Item stock = new StackResources.Item(new ItemStack(Items.DIAMOND, 64));
		test.assertTrue(network.insert(pos, stock, false, true) == 64, "Cannot prime receiver");
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -0.34, 0), Optional.of(ShellProfile.STANDARD), shell, 3, 1);
		Vec3 start = Vec3.atBottomCenterOf(pos).add(0.16, 1.25, 0);
		TransportCargo late = TransportCargo.create(stock.withAmount(4), new TransportCargo.Origin(network.location(start),
				Optional.empty()), Optional.empty(), 0).withMovement(flight);
		TransportCargo early = TransportCargo.create(stock.withAmount(4), new TransportCargo.Origin(network.location(start.add(-0.32, -0.05, 0)),
				Optional.empty()), Optional.empty(), 0).withMovement(flight);
		BallisticMedium.Motion full = flight.medium().move(level, late, flight);
		test.assertTrue(full.capture().isEmpty() && full.hit().isEmpty(), "Full receiver clipped test flight");
		network.extract(pos, false, 4, false);
		test.assertTrue(flight.medium().move(level, early, flight).capture().isPresent() &&
				flight.medium().move(level, late, flight).capture().isPresent(), "Both flights must reach the rim");
		network.data.cargoes.put(late.id(), late);
		network.data.cargoes.put(early.id(), early);
		test.runAfterDelay(1, () ->
		{
			test.assertTrue(network.cargo(early.id()).isEmpty() && network.organ(pos).items().orElseThrow().amount() == 64,
					"Capture order or buffer limit violated");
			TransportCargo missed = network.cargo(late.id()).orElseThrow();
			test.assertTrue(missed.position().position().equals(full.step().sweep().getLast()) &&
					missed.movement().orElseThrow().equals(full.step().state()) && missed.resource().amount() == 4,
					"Rejected capsule did not follow the full-receiver trajectory");
			network.data.cargoes.remove(late.id());
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void resumeLimits(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos pos = test.absolutePos(new BlockPos(4, 3, 4));
		TransportLocation at = network.location(Vec3.atCenterOf(pos));
		BlockTransportEndpoint launcher = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), pos), Direction.UP);
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.of(launcher), Optional.of(UUID.randomUUID()));
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0.1, 0.2, 0), Optional.of(ShellProfile.STANDARD), shell, 2.5, 17);
		StackResources.Item resource = new StackResources.Item(new ItemStack(Items.GOLD_INGOT, 3));
		TransportCargo cargo = TransportCargo.create(resource, origin, Optional.empty(), 1).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		long chunk = ChunkPos.asLong(pos);
		network.waitFor(cargo, chunk);
		network.waitFor(cargo, chunk);
		test.assertTrue(network.waitingAt(pos) == 1, "Duplicate launcher wait");
		List<UUID> blockers = new ArrayList<>();
		for (int i = 0; i < BallisticNetwork.MAX_FLIGHTS; i++)
		{
			TransportCargo blocker = TransportCargo.create(resource, new TransportCargo.Origin(at, Optional.empty(),
					Optional.of(UUID.randomUUID())), Optional.empty(), 0).withMovement(flight);
			network.data.cargoes.put(blocker.id(), blocker);
			blockers.add(blocker.id());
		}
		try
		{
			network.resume(cargo.id());
			test.assertTrue(network.data.waiting.containsKey(cargo.id()), "Resume exceeded server flight cap");
		}
		finally
		{
			blockers.forEach(network.data.cargoes :: remove);
		}
		int active = network.flights();
		network.resume(cargo.id());
		network.resume(cargo.id());
		test.assertTrue(network.flights() == active + 1 && network.waitingAt(pos) == 0 &&
				!network.data.waiting.containsKey(cargo.id()) && network.cargo(cargo.id()).orElseThrow() == cargo,
				"Duplicate resume, stale launcher count or changed cargo");
		network.waitFor(cargo, chunk);
		test.runAfterDelay(1, () ->
		{
			TransportCargo resumed = network.data.cargoes.remove(cargo.id());
			test.assertTrue(network.waitingAt(pos) == 0 && !network.data.waiting.containsKey(cargo.id()) &&
					resumed.origin().equals(origin) && resumed.resource() == resource &&
					resumed.position().position().equals(at.position().add(flight.velocity())) &&
					resumed.movement().orElseThrow().equals(new BallisticMedium.Flight(BallisticMedium.nextVelocity(flight.velocity()),
							flight.shell(), shell, flight.integrity(), flight.age() + 1)), "Waiting flight did not resume exactly once");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void phaseLedger(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticData source = new BallisticData();
		BallisticData destination = new BallisticData();
		TransportLocation at = new TransportLocation(Level.OVERWORLD, Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3))));
		TransportLocation exit = new TransportLocation(Level.NETHER, new Vec3(3.5, 60.5, 4.5));
		ResourceLocation phase = Database.rl("phase");
		ShellProfile profile = ShellProfile.get(level, phase).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0.3, 0.4, 0.5), Optional.of(phase), profile, 2, 11);
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty(), Optional.of(UUID.randomUUID()),
				new TransportDomain(Database.rl("portal_test"), UUID.randomUUID()));
		BlockTransportEndpoint target = BlockTransportEndpoint.items(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO), Direction.UP);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.GOLD_INGOT, 4)), origin,
				Optional.of(target), 2).withMovement(flight);
		source.cargoes.put(cargo.id(), cargo);
		destination.cargoes.put(cargo.id(), cargo);
		test.assertTrue(!source.transferTo(destination, cargo, exit, 42) && source.cargoes.get(cargo.id()) == cargo,
				"Duplicate UUID removed the original flight");
		destination.cargoes.clear();
		test.assertTrue(source.transferTo(destination, cargo, exit, 42) && !source.transferTo(destination, cargo, exit, 42) &&
				source.cargoes.isEmpty() && destination.cargoes.size() == 1, "Portal transfer was not exclusive");
		TransportCargo moved = destination.cargoes.get(cargo.id());
		test.assertTrue(destination.arrived(cargo.id(), 42) && !destination.transferTo(source, moved, at, 42) &&
				!destination.arrived(cargo.id(), 43), "Flight moved twice in a server tick");
		destination.beginTick(43);
		test.assertTrue(!destination.arrived(cargo.id(), 42), "Expired arrival retained by target level");
		verifyResources(test, source);
		verifyResources(test, destination);
		RegistryAccess registry = level.registryAccess();
		BallisticData loaded = BallisticData.load(destination.save(new CompoundTag(), registry), registry);
		TransportCargo restored = loaded.cargoes.get(cargo.id());
		test.assertTrue(restored.position().equals(exit) && restored.origin().equals(origin) && restored.recipient().isEmpty() &&
				restored.movement().equals(cargo.movement()) && restored.resource().sameVariant(cargo.resource()) &&
				restored.resource().amount() == 4, "Transferred flight changed on reload");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void ballisticSaveProtection(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		RegistryAccess registry = level.registryAccess();
		BallisticData data = new BallisticData();
		TransportLocation at = new TransportLocation(level.dimension(), Vec3.atCenterOf(test.absolutePos(new BlockPos(2, 2, 3))));
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty(), Optional.of(UUID.randomUUID()));
		TransportCargo held = TransportCargo.create(new StackResources.Fluid(new FluidStack(Fluids.WATER, 350)), origin, Optional.empty(), 0);
		data.cargoes.put(held.id(), held);
		CompoundTag valid = data.save(new CompoundTag(), registry);
		BallisticData restored = BallisticData.load(valid, registry);
		test.assertTrue(restored.writable && restored.save(new CompoundTag(), registry).equals(valid), "Held ballistic cargo changed on reload");
		for (CompoundTag damaged : TransferFixture.damaged(valid, "cargoes"))
		{
			BallisticData rejected = BallisticData.load(damaged, registry);
			test.assertTrue(!rejected.writable && rejected.resources() == 0 && rejected.save(new CompoundTag(), registry).equals(damaged),
					"Damaged ballistic ledger exposed partial records or changed on save");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void ballisticExtractionChanges(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TransferTester"));
		List<Runnable> checks = new ArrayList<>();
		for (boolean liquid : new boolean[] {false, true})
			for (TransferFixture.Change change : TransferFixture.Change.values())
			{
				BlockPos pos = test.absolutePos(new BlockPos(2 + change.ordinal() * 2, 2, liquid ? 6 : 3));
				level.setBlock(pos.below(), BlockReg.NORPH.get().defaultBlockState(), 2);
				BioBallisticLauncherBlock block = BlockReg.BALLISTIC_LAUNCHER.get();
				level.setBlock(pos, block.defaultBlockState(), 2);
				block.setPlacedBy(level, pos, level.getBlockState(pos), owner, block.asItem().getDefaultInstance());
				test.assertTrue(network.aim(pos, new Vec3(0, 1.2, 0)), "Cannot aim launcher");
				TransferFixture fixture = new TransferFixture(level, pos.north(), liquid, change,
						change == TransferFixture.Change.COMPONENTS ? 2 : 0);
				checks.add(() ->
				{
					try (TransferFixture handler = fixture)
					{
						BlockTransportEndpoint source = handler.endpoint(Direction.SOUTH);
						List<TransportCargo> held = network.held().stream().
								filter(cargo -> cargo.origin().endpoint().filter(source :: equals).isPresent()).toList();
						Optional<TransportResource> stored = network.organ(pos).resource(liquid);
						if (change == TransferFixture.Change.DISAPPEAR)
							test.assertTrue(held.isEmpty() && stored.isEmpty() && handler.balance() == 8, "Missing capability debited");
						else if (change == TransferFixture.Change.SHORT)
							test.assertTrue(held.isEmpty() && stored.orElseThrow().amount() == 3 && handler.balance() == 5,
									"Launcher stored simulated quantity");
						else
						{
							test.assertTrue(held.size() == 1 && stored.isEmpty(), "Invalid launcher admission for " + change);
							TransportCargo cargo = held.getFirst();
							test.assertTrue(cargo.resource().sameVariant(handler.actual()) && cargo.resource().amount() + handler.balance() == 8 &&
									cargo.origin().owner().orElseThrow().equals(owner.getUUID()), "Lost actual variant, owner or amount");
							handler.checkRecovery(test, cargo, source, network :: recover, network :: cargo);
						}
					}
				});
			}
		test.runAfterDelay(24, () ->
		{
			checks.forEach(Runnable :: run);
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void oxidationThroughShell(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BallisticReactions reactions = new BallisticReactions(network);
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
		InteractionParticipant.FluidView water = new InteractionParticipant.FluidView(pos, level.getFluidState(pos));
		Vec3 at = Vec3.atCenterOf(pos);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		StackResources.Item copper = new StackResources.Item(Items.COPPER_BLOCK.getDefaultInstance());
		TransportCargo.Exposure exposure = new TransportCargo.Exposure(Database.rl("thermal/oxidize"), 9, level.getGameTime() - 100);
		for (int integrity = 1; integrity >= 0; integrity--)
		{
			BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, integrity, 1);
			TransportCargo cargo = TransportCargo.create(copper, origin, Optional.empty(), 0).withExposure(exposure).withMovement(flight);
			network.data.cargoes.put(cargo.id(), cargo);
			InteractionContact contact = reactions.contact(cargo, at, List.of(), List.of(water));
			reactions.process(List.of(contact, contact));
			TransportCargo after = network.data.cargoes.remove(cargo.id());
			StackResources.Item item = (StackResources.Item)after.resource();
			test.assertTrue(integrity == 0 ? item.stack().is(Items.EXPOSED_COPPER) && after.exposures().isEmpty() :
					item.stack().is(Items.COPPER_BLOCK) && after.exposures().equals(cargo.exposures()), "Incorrect shell exposure");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void recoverBrokenOrgan(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OrganTester"));
		level.setBlock(pos.below(), BlockReg.NORPH.get().defaultBlockState(), 2);
		BioBallisticLauncherBlock block = BlockReg.BALLISTIC_LAUNCHER.get();
		level.setBlock(pos, block.defaultBlockState(), 2);
		block.setPlacedBy(level, pos, level.getBlockState(pos), owner, block.asItem().getDefaultInstance());
		BallisticNetwork network = BallisticNetwork.get(level);
		StackResources.Fluid fluid = new StackResources.Fluid(new FluidStack(Fluids.WATER, 1500));
		test.assertTrue(network.insert(pos, fluid, false, false) == 1500, "Could not fill launcher");
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		verifyResources(test, network.data);
		TransportCargo held = network.held().stream().filter(cargo -> cargo.origin().owner().equals(Optional.of(owner.getUUID()))).
				findFirst().orElseThrow();
		SpleenInventory handler = TopologyGameTests.induce(test, owner, pos);
		UUID node = handler.node().id();
		TransportCargo other = TransportCargo.create(new StackResources.Item(new ItemStack(Items.COAL)), held.origin(), Optional.empty(), 0);
		PeristalticNetwork vessels = PeristalticNetwork.get(level);
		test.assertTrue(vessels.spleens().store(node, 0, other) && !network.storeInSpleen(node, 0, held) &&
				network.cargo(held.id()).orElseThrow() == held, "Two ledgers occupied one slot");
		test.assertTrue(handler.extractItem(0, 1, false).is(Items.COAL), "Existing slot overwritten");
		test.runAfterDelay(22, () ->
		{
			verifyResources(test, network.data);
			test.assertTrue(network.cargo(held.id()).isEmpty() && handler.getFluidInTank(0).getAmount() == 1500,
					"Lost fluid from broken launcher");
			owner.moveTo(pos.getX(), pos.getY() + 1, pos.getZ(), 0, 90);
			SpleenMenu menu = new SpleenMenu(1, owner.getInventory(), handler);
			menu.clicked(0, 0, ClickType.PICKUP, owner);
			test.assertTrue(menu.getCarried().isEmpty(), "A preview capsule became a real item");
			menu.setCarried(Items.BUCKET.getDefaultInstance());
			menu.clicked(0, 0, ClickType.PICKUP, owner);
			test.assertTrue(menu.getCarried().is(Items.WATER_BUCKET) && handler.getFluidInTank(0).getAmount() == 500,
					"Failed to fill bucket from selected slot");
			test.assertTrue(handler.fill(fluid.stack(), IFluidHandler.FluidAction.EXECUTE) == 0 &&
					handler.drain(500, IFluidHandler.FluidAction.SIMULATE).getAmount() == 500 &&
					handler.drain(200, IFluidHandler.FluidAction.EXECUTE).getAmount() == 200, "Invalid fluid output");
			BallisticData loaded = BallisticData.load(network.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
			TransportCargo restored = loaded.spleens.get(node, 0);
			test.assertTrue(restored.id().equals(held.id()) && restored.origin().equals(held.origin()) &&
					restored.resource().amount() == 300 && !loaded.cargoes.containsKey(held.id()), "Lost ballistic recovery slot on reload");
			TopologyGameTests.removeOrgan(handler);
			test.assertTrue(network.cargo(held.id()).orElseThrow().resource().amount() == 300, "Wrong fluid remainder");
			network.data.cargoes.remove(held.id());
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void verticalLauncherShape(GameTestHelper test)
	{
		BlockState state = BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState();
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
		VoxelShape shape = state.getShape(level, pos);
		test.assertTrue(shape.bounds().maxY == 14.375 / 16, "Unexpected upright muzzle height");
		// Shapes.or can split symmetric geometry into asymmetric boxes. Check the whole barrel.
		VoxelShape barrel = Shapes.join(shape, Shapes.box(0, 7.75 / 16, 0, 1, 1, 1), BooleanOp.AND);
		VoxelShape opposite = VoxelShapeHelper.rotate(barrel, VoxelShapeHelper.BLOCK_ROT_Y_180);
		test.assertTrue(!Shapes.joinIsNotEmpty(barrel, opposite, BooleanOp.NOT_SAME), "Launcher barrel is off axis");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void capsuleRemainder(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		Vec3 at = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 3, 3)));
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, 0, 1);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.IRON_INGOT, 63)), origin, Optional.empty(), 0).
				withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		network.finish(cargo);
		network.finish(cargo);
		List<ItemEntity> drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				net.minecraft.world.phys.AABB.ofSize(at, 1, 1, 1));
		test.assertTrue(network.cargo(cargo.id()).isEmpty() && drops.size() == 1 && drops.getFirst().getItem().getCount() == 63,
				"Incorrect capsule remainder or repeated release");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void launchFairness(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos start = test.absolutePos(new BlockPos(2, 2, 3));
		UUID ownerA = new UUID(start.asLong(), 1);
		UUID ownerB = new UUID(start.asLong(), 2);
		BioBallisticLauncherBlock block = BlockReg.BALLISTIC_LAUNCHER.get();
		long begin = level.getGameTime();
		for (int index = 0; index < 7; index++)
		{
			BlockPos pos = start.east(index);
			FakePlayer player = new FakePlayer(level, new GameProfile(index == 6 ? ownerB : ownerA, "LaunchTester"));
			level.setBlock(pos.below(), BlockReg.NORPH.get().defaultBlockState(), 2);
			level.setBlock(pos, block.defaultBlockState(), 2);
			block.setPlacedBy(level, pos, level.getBlockState(pos), player, block.asItem().getDefaultInstance());
			test.assertTrue(network.aim(pos, new Vec3(0, 1.2, 0)), "Cannot aim test launcher");
			StackResources.Item payload = new StackResources.Item(new ItemStack(Items.IRON_INGOT, 64));
			test.assertTrue(network.insert(pos, payload, false, false) == 64, "Cannot fill test launcher");
		}
		HashMap<UUID, Long> delay = new java.util.HashMap<UUID, Long>();
		test.onEachTick(() ->
		{
			for (TransportCargo cargo : network.data.cargoes.values())
			{
				UUID owner = cargo.origin().owner().orElse(null);
				if (cargo.movement().isPresent() && (ownerA.equals(owner) || ownerB.equals(owner)))
				{
					test.assertTrue(cargo.origin().domain().equals(TransportDomain.forOwner(Optional.of(owner))), "Wrong domain");
					delay.putIfAbsent(owner, level.getGameTime() - begin);
				}
			}
			if (delay.size() == 2)
			{
				Database.LOGGER.info("Launch delay A={} B={} active={} waiting={} held={}", delay.get(ownerA), delay.get(ownerB),
						network.flights(), network.data.waiting.size(), network.held().size());
				for (int index = 0; index < 7; index++)
					level.setBlock(start.east(index), Blocks.AIR.defaultBlockState(), 2);
				for (TransportCargo cargo : List.copyOf(network.data.cargoes.values()))
					if (cargo.origin().owner().filter(id -> ownerA.equals(id) || ownerB.equals(id)).isPresent())
					{
						network.unindexWaiting(cargo.id());
						network.data.cargoes.remove(cargo.id());
					}
				test.assertTrue(delay.get(ownerB) <= 65, "Second domain starved");
				test.succeed();
			}
		});
	}

	@GameTest(template = "vessel")
	public static void transportDomains(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		MinecraftServer server = level.getServer();
		Optional<UUID> first = Optional.of(new UUID(1, 1));
		Optional<UUID> second = Optional.of(new UUID(1, 2));
		BlockPos source = test.absolutePos(new BlockPos(2, 2, 2));
		TransportDomain domain = TransportDomainResolver.resolve(level, source, first);
		test.assertTrue(!domain.equals(TransportDomainResolver.resolve(level, source, second)), "Different owners share default domain");
		TransportDomain shared = new TransportDomain(Database.rl("test"), new UUID(2, 1));
		TransportDomainResolver.install(server, (world, pos, owner) -> pos.equals(source) ? shared : domain);
		try
		{
			test.assertTrue(TransportDomainResolver.resolve(level, source, first).equals(shared) &&
					TransportDomainResolver.resolve(level, source, second).equals(shared) &&
					!TransportDomainResolver.resolve(level, source.east(), first).equals(shared), "Provider ignored owner or source");
			test.assertTrue(TransportDomainResolver.resolve(level, source, Optional.empty()).equals(TransportDomain.NEUTRAL),
					"Ownerless launcher inherited a player domain");
		}
		finally
		{
			TransportDomainResolver.clear(server);
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void fluidResidue(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		Vec3 at = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 3, 3)));
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -0.1, 0), Optional.of(ShellProfile.STANDARD), shell, 2, BallisticMedium.MAX_AGE - 1);
		FluidStack water = new FluidStack(Fluids.WATER, 350);
		water.set(DataComponents.CUSTOM_NAME, Component.literal("sample"));
		TransportCargo cargo = TransportCargo.create(new StackResources.Fluid(water), origin, Optional.empty(), 0).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		test.runAfterDelay(3, () ->
		{
			List<ItemEntity> drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
					net.minecraft.world.phys.AABB.ofSize(at, 2, 2, 2));
			test.assertTrue(network.cargo(cargo.id()).isEmpty() && drops.size() == 1, "Incorrect expired fluid ownership");
			ItemStack stack = drops.getFirst().getItem();
			FluidStack saved = FluidCapsuleItem.getFluid(stack);
			test.assertTrue(stack.is(ItemReg.CAPSULE_RESIDUE.get()) && saved.getAmount() == 350 &&
					FluidStack.isSameFluidSameComponents(water, saved), "Changed fluid remainder");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void sealedImpact(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ImpactTester"));
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		Vec3 at = Vec3.atCenterOf(pos).add(0, 0.64, 0);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty(), Optional.of(player.getUUID()));
		ShellProfile shell = new ShellProfile(64, 3, 0.45, false, 0.6, false);
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, 2, 1);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.WHEAT_SEEDS, 64)), origin, Optional.empty(), 0).
				withMovement(flight);
		BallisticReactions reactions = new BallisticReactions(network);
		network.data.cargoes.put(cargo.id(), cargo);
		for (Block block : List.of(Blocks.STONE, Blocks.FARMLAND))
		{
			level.setBlockAndUpdate(pos, block.defaultBlockState());
			InteractionParticipant.BlockView target = new InteractionParticipant.BlockView(pos, level.getBlockState(pos));
			BallisticImpactResolver.Impact impact = new BallisticImpactResolver.Impact(cargo, target, at, 0.5, new Vec3(0, 1, 0), flight.velocity(), Vec3.ZERO, 3, 2);
			test.assertTrue(reactions.impact(impact, cargo, player) == (block == Blocks.FARMLAND), "Incorrect seed compatibility for " + block);
			test.assertTrue(!reactions.impact(impact, cargo, player), "Repeated stale impact");
		}
		test.assertTrue(level.getBlockState(pos.above()).is(Blocks.WHEAT) && network.data.cargoes.remove(cargo.id()).resource().amount() == 63,
				"Seed impact did not conserve the remainder");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void acidPenetration(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GlassTester"));
		BlockPos glass = test.absolutePos(new BlockPos(3, 3, 3));
		level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
		Vec3 velocity = new Vec3(-0.44908648537395357, 0.8023556969040273, -2.8556166872148863);
		Vec3 pivot = BallisticSweep.pivot(glass.offset(2, -3, 13));
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(pivot), Optional.empty(), Optional.of(player.getUUID()));
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		StackResources.Fluid sample = new StackResources.Fluid(new FluidStack(FluidReg.ACID.still(), 12));
		TransportDefinitions.MassValues masses = com.arcanc.biomorphosis.content.transport.TransportDefinitions.get(level).masses(sample, Optional.of(ShellProfile.STANDARD));
		LaunchSettings.Buffer buffer = new LaunchSettings.Buffer(sample.displayName(), 12, 2000, masses);
		test.assertTrue(buffer.required(-velocity.z) == 241 && buffer.required(0) == 0, "Wrong oblique or grazing glass hint");
		// Advance through four clear ticks before the final sweep inside the test structure.
		Vec3 from = BallisticSweep.muzzle(pivot, velocity);
		for (int tick = 0; tick < 4; tick++)
		{
			from = from.add(velocity);
			velocity = BallisticMedium.nextVelocity(velocity);
		}
		BallisticMedium.Flight flight = new BallisticMedium.Flight(velocity, Optional.of(ShellProfile.STANDARD), shell, shell.strength(), 4);
		for (int amount : List.of(12, 240, 241))
		{
			StackResources.Fluid acid = new StackResources.Fluid(new FluidStack(FluidReg.ACID.still(), amount));
			TransportCargo cargo = TransportCargo.create(acid, origin, Optional.empty(), 0).
					revise(acid, Optional.empty(), network.location(from), false, Optional.of(flight));
			BallisticMedium.Motion motion = flight.medium().move(level, cargo, flight);
			BallisticImpactResolver.Impact impact = BallisticImpactResolver.select(new BallisticNetwork.Movement(cargo, motion), Optional.empty()).orElseThrow();
			TransportCargo moved = cargo.advanced(motion.step());
			network.data.cargoes.put(moved.id(), moved);
			boolean broken = network.penetrate(impact, moved, motion.step().state(), player);
			TransportCargo result = network.data.cargoes.remove(moved.id());
			test.assertTrue(broken == (amount == 241) && level.isEmptyBlock(glass) == broken,
					"Wrong glass result for " + amount + " mB, energy " + BallisticImpactResolver.energy(level, impact));
			test.assertTrue(result.resource().amount() == amount && result.resource().sameVariant(acid), "Penetration changed acid");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void fragilePreview(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(2, 3, 3));
		BlockPos obstacle = pos.east(2);
		Vec3 velocity = new Vec3(3, 0, 0);
		test.assertTrue(BallisticMedium.limit(velocity).equals(velocity), "Flight speed capped below three blocks per tick");
		level.setBlockAndUpdate(obstacle, Blocks.GLASS.defaultBlockState());
		BallisticSweep.Prediction preview = BallisticSweep.predict(level, pos, velocity, false, ignored -> List.of());
		test.assertTrue(preview.outcome() == BallisticSweep.Outcome.FRAGILE && level.getBlockState(obstacle).is(Blocks.GLASS),
				"Prediction did not stop at intact fragile block");
		level.setBlockAndUpdate(obstacle, Blocks.STONE.defaultBlockState());
		test.assertTrue(BallisticSweep.predict(level, pos, velocity, false, ignored -> List.of()).outcome() == BallisticSweep.Outcome.IMPACT,
				"Stone incorrectly marked fragile");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void flightGrid(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		test.assertTrue(BallisticImpactResolver.energy(4, 2) == 8 && BallisticImpactResolver.damage(0) == 0 &&
				BallisticImpactResolver.damage(1000000) == 8, "Invalid kinetic energy or damage cap");
		for (boolean dense : List.of(false, true))
			checkGrid(test, shell, dense);
		test.succeed();
	}

	private static void checkGrid(GameTestHelper test, ShellProfile shell, boolean dense)
	{
		List<BallisticNetwork.Movement> moves = grid(test, shell, dense, 128, 2);
		BallisticNetwork.CollisionReport reference = BallisticNetwork.pairCollisions(moves, false);
		BallisticNetwork.CollisionReport indexed = BallisticNetwork.pairCollisions(moves.reversed(), true);
		test.assertTrue(!reference.collisions().isEmpty() && reference.collisions().equals(indexed.collisions()),
				"Spatial grid changed collision results");
		test.assertTrue(dense || indexed.clips() < reference.clips(), "No reduction in separated flight checks");
		Database.LOGGER.info("Flight grid dense={} candidates={}/{} clips={}/{} collisions={}", dense,
				indexed.candidates(), reference.candidates(), indexed.clips(), reference.clips(), indexed.collisions().size() / 2);
	}

	private static List<BallisticNetwork.Movement> grid(GameTestHelper test, ShellProfile shell, boolean dense, int count, int domains)
	{
		ServerLevel level = test.getLevel();
		Random random = new Random(TransportLoad.SEED);
		List<BallisticNetwork.Movement> moves = new ArrayList<>(count);
		for (int index = 0; index < count; index++)
		{
			boolean left = index % 2 == 0;
			Vec3 start = new Vec3((left ? -1 : 1) + (dense ? 0 : 8 * (index / 16 - 4)), -2 + random.nextDouble() * 0.1,
					dense ? 0 : 8 * (index / 2 % 8));
			Vec3 velocity = new Vec3(left ? 1.3 : -1.3, 0, 0);
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), start), Optional.empty(),
					Optional.of(new UUID(0, index % domains + 1)));
			BallisticMedium.Flight flight = new BallisticMedium.Flight(velocity, Optional.of(ShellProfile.STANDARD), shell, shell.strength(), 1);
			TransportCargo cargo = new TransportCargo(new UUID(1, index), new StackResources.Item(new ItemStack(Items.STONE)), origin,
					Optional.empty(), origin.position(), 0, false, List.of(), Optional.of(flight));
			TransportMedium.Step<BallisticMedium.Flight> step = new TransportMedium.Step<>(flight, List.of(start, start.add(velocity)), false);
			moves.add(new BallisticNetwork.Movement(cargo, new BallisticMedium.Motion(step, Optional.empty(), Optional.empty(), List.of())));
		}
		return moves;
	}

	@GameTest(template = "vessel", batch = "load_ballistics", timeoutTicks = 160)
	public static void ballisticLoad(GameTestHelper test)
	{
		ShellProfile shell = ShellProfile.get(test.getLevel(), ShellProfile.STANDARD).orElseThrow();
		TransportLoad.run(test, "C", 120, step ->
		{
			// Warm up on the largest grids before the 4 x 3 x 2 x 4 matrix.
			int index = step < 24 ? 95 : step - 24;
			int domains = 1 << (2 * (index % 4));
			boolean dense = index / 4 % 2 == 1;
			int count = List.of(16, 64, 128).get(index / 8 % 3);
			int organs = List.of(16, 128, 512, 1024).get(index / 24);
			BallisticData data = new BallisticData();
			StackResources.Item stock = new StackResources.Item(new ItemStack(Items.STONE));
			for (int i = 0; i < organs; i++)
			{
				BlockPos pos = new BlockPos(i, 2, 0);
				BallisticData.Organ organ = new BallisticData.Organ(pos).aimed(new Vec3(1, 0, 0), ShellProfile.STANDARD);
				data.put(i % 2 == 0 ? organ.withResource(false, Optional.of(stock)) : organ);
			}
			// With more domains than flights, retain one waiting record per otherwise idle domain.
			List<BallisticNetwork.Movement> records = grid(test, shell, dense, Math.max(count, domains), domains);
			List<BallisticNetwork.Movement> moves = records.subList(0, count);
			Set<TransportDomain> owners = new HashSet<>();
			for (int i = 0; i < records.size(); i++)
			{
				TransportCargo cargo = records.get(i).before();
				data.cargoes.put(cargo.id(), cargo);
				owners.add(cargo.origin().domain());
				if (i >= count)
					data.waiting.put(cargo.id(), ChunkPos.asLong(BlockPos.containing(cargo.position().position())));
			}
			test.assertTrue(owners.size() == domains && data.cargoes.size() - data.waiting.size() == count, "Incorrect domain distribution");
			Set<BlockPos> visited = new HashSet<>();
			int last = 0;
			long start = System.nanoTime();
			for (int tick = 0; tick < 160; tick++)
			{
				List<BlockPos> batch = data.serviceBatch(tick);
				test.assertTrue(batch.size() <= 8 && data.resources() == records.size() + organs / 2, "Ballistic budget or balance changed");
				for (BlockPos pos : batch)
					if (visited.add(pos))
						last = tick + 1;
			}
			long service = System.nanoTime() - start;
			test.assertTrue(visited.size() == organs, "Unserviced organ");
			BallisticNetwork.CollisionReport indexed = BallisticNetwork.pairCollisions(moves, true);
			BallisticNetwork.CollisionReport reference = BallisticNetwork.pairCollisions(moves.reversed(), false);
			test.assertTrue(indexed.collisions().equals(reference.collisions()), "Collision mismatch in load matrix");
			if (step >= 24)
				Database.LOGGER.info("LoadC organs={} flights={} dense={} domains={} visitsBy={} serviceNs={} candidates={} clips={} collisions={} resources={}",
						organs, count, dense, domains, last, service, indexed.candidates(), indexed.clips(), indexed.collisions().size() / 2, data.resources());
		});
	}

	@GameTest(template = "vessel")
	public static void unloadedFlight(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		TransportLocation position = new TransportLocation(level.dimension(), new Vec3(24000000.5, 80, 24000000.5));
		test.assertTrue(!position.isAvailable(level), "Remote test chunk already loaded");
		TransportDomain domain = new TransportDomain(Database.rl("test"), UUID.randomUUID());
		TransportCargo.Origin origin = new TransportCargo.Origin(position, Optional.empty(), Optional.of(UUID.randomUUID()), domain);
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, shell.strength(), 1);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.DIAMOND)), origin, Optional.empty(), 0).
				withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		test.runAfterDelay(3, () ->
		{
			RegistryAccess registry = level.registryAccess();
			BallisticData saved = BallisticData.load(network.data.save(new CompoundTag(), registry), registry);
			test.assertTrue(saved.writable && saved.waiting.containsKey(cargo.id()) && saved.cargoes.get(cargo.id()).origin().equals(origin) &&
					saved.cargoes.get(cargo.id()).movement().equals(cargo.movement()), "Lost waiting state on reload");
			int active = network.flights();
			network.resume(cargo.id());
			network.resume(cargo.id());
			test.assertTrue(network.flights() == active && network.data.waiting.containsKey(cargo.id()), "Unloaded flight consumes an active slot");
			network.unindexWaiting(cargo.id());
			test.assertTrue(network.data.cargoes.remove(cargo.id()) == cargo, "Waiting changed cargo");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void launcherCapacity(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos launcher = test.absolutePos(new BlockPos(2, 2, 3));
		level.setBlock(launcher.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		BlockTransportEndpoint endpoint = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), launcher), Direction.UP);
		for (Item item : List.of(Items.IRON_INGOT, Items.ENDER_PEARL, Items.IRON_PICKAXE))
		{
			StackResources.Item sample = new StackResources.Item(new ItemStack(item));
			int pending = Math.max(1, sample.maxAmount() * 3 / 4);
			List<TransportResource> reservations = List.<TransportResource>of(sample.withAmount(pending));
			test.assertTrue(endpoint.capacity(level, sample, 32, reservations) == sample.maxAmount() - pending,
					"Overbooked launcher for " + item);
			ItemStack named = sample.stack();
			named.set(DataComponents.CUSTOM_NAME, Component.literal("reserved"));
			test.assertTrue(endpoint.capacity(level, new StackResources.Item(named), 1, reservations) == 0,
					"Distinct components shared one slot");
			test.assertTrue(endpoint.capacity(level, sample, 80) == sample.maxAmount(), "Invalid launcher capacity for " + item);
		}
		test.assertTrue(BallisticNetwork.get(level).organ(launcher).items().isEmpty(), "Simulation inserted items");
		BlockTransportEndpoint fluids = BlockTransportEndpoint.fluids(endpoint.block(), endpoint.side());
		StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 6000));
		StackResources.Fluid lava = new StackResources.Fluid(new FluidStack(Fluids.LAVA, 1000));
		test.assertTrue(fluids.capacity(level, water, 4000, List.of(water)) == 2000 &&
				fluids.capacity(level, lava, 1000, List.of(water)) == 0, "Overbooked launcher tank");
		IItemHandler port = level.getCapability(Capabilities.ItemHandler.BLOCK, launcher, Direction.UP);
		ItemStack offer = new ItemStack(Items.IRON_INGOT, 80);
		test.assertTrue(port != null && port.insertItem(0, offer, true).getCount() == 16 &&
				port.insertItem(0, offer, false).getCount() == 16 && offer.getCount() == 80 &&
				port.getStackInSlot(0).getCount() == 64, "Incorrect oversized offer remainder");
		test.succeed();
	}

	@GameTest(template = "vessel", timeoutTicks = 160)
	public static void launchThresholds(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos launcher = test.absolutePos(new BlockPos(2, 2, 3));
		BlockPos receiver = launcher.east(6);
		for (BlockPos pos : List.of(launcher, receiver))
			level.setBlock(pos.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
		LaunchSettings limits = new LaunchSettings(9, 200, 0.5);
		test.assertTrue(!limits.accepts(true, 199, 1) && limits.accepts(true, 200, 0.5) &&
				limits.accepts(false, 9, 1) && !limits.accepts(false, 8, 1), "Incorrect threshold boundary");
		test.assertTrue(network.settings(launcher, limits) && network.configure(launcher, receiver, false), "Cannot set thresholds before binding");
		StackResources.Item iron = new StackResources.Item(new ItemStack(Items.IRON_INGOT, 16));
		StackResources.Fluid acid = new StackResources.Fluid(new FluidStack(FluidReg.ACID.still(), 249));
		test.assertTrue(network.insert(launcher, iron, false, false) == 16 && network.insert(launcher, acid, false, false) == 249,
				"Cannot fill threshold launcher");
		LaunchSettings.Snapshot snapshot = network.snapshot(launcher);
		test.assertTrue(snapshot.settings().equals(limits) && snapshot.items().amount() == 8 && snapshot.fluid().mass() < 0.5,
				"Thresholds used the whole buffer instead of the shell");
		RegistryAccess registry = level.registryAccess();
		BallisticData saved = BallisticData.load(network.data.save(new CompoundTag(), registry), registry);
		test.assertTrue(saved.writable && saved.organs.get(launcher).settings().equals(limits), "Thresholds lost on reload");
		test.runAfterDelay(50, () ->
		{
			BallisticData.Organ before = network.organ(launcher);
			test.assertTrue(before.items().orElseThrow().amount() == 16 && before.fluid().orElseThrow().amount() == 249 &&
					!before.fluidNext(), "Launcher consumed an undersized shot or changed priority");
			test.assertTrue(network.insert(launcher, acid.withAmount(1), false, false) == 1, "Cannot reach mass threshold");
			LaunchSettings.Snapshot ready = network.snapshot(launcher);
			test.assertTrue(ready.next(limits) == ready.fluid() && ready.fluid().mass() == 0.5, "Ready fluid blocked by iron");
		});
		test.runAfterDelay(120, () ->
		{
			BallisticData.Organ after = network.organ(launcher);
			test.assertTrue(after.items().orElseThrow().amount() == 16 && after.fluid().isEmpty() && after.settings().equals(limits) &&
					network.extract(receiver, true, 250, false).filter(stack -> stack.sameVariant(acid) && stack.amount() == 250).isPresent(),
					"Expected exactly one 250 mB shot");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void launchSettingsPacket(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlock(pos.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(pos, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LimitTester"));
		player.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 90);
		ResourceLocation dimension = level.dimension().location();
		C2SLaunchSettings packet = new C2SLaunchSettings(dimension, pos, 1, 250, 0.5);
		test.assertTrue(packet.apply(player), "Valid launcher settings refused");
		test.assertTrue(!new C2SLaunchSettings(dimension, pos, 65, 0, 0).apply(player) &&
				!new C2SLaunchSettings(dimension, pos, 0, 8001, 0).apply(player) &&
				!new C2SLaunchSettings(dimension, pos, 0, 0, Double.NaN).apply(player), "Invalid thresholds accepted");
		player.moveTo(pos.getX(), pos.getY() + 12, pos.getZ(), 0, 90);
		test.assertTrue(!new C2SLaunchSettings(dimension, pos, 0, 0, 0).apply(player), "Remote edit accepted");
		Vec3 velocity = new Vec3(3, 0, 0);
		network.aim(pos, velocity);
		network.insert(pos, new StackResources.Fluid(new FluidStack(FluidReg.ACID.still(), 12)), false, false);
		level.setBlockAndUpdate(pos.east(2), Blocks.GLASS.defaultBlockState());
		BallisticSweep.Prediction prediction = BallisticSweep.predict(level, pos, velocity, false, ignored -> List.of());
		S2CBallisticAim view = new S2CBallisticAim(dimension, pos, velocity, false, network.snapshot(pos), S2CBallisticAim.Mode.AIM);
		RegistryFriendlyByteBuf bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
		try
		{
			S2CBallisticAim.STREAM_CODEC.encode(bytes, view);
			LaunchSettings.Snapshot decoded = S2CBallisticAim.STREAM_CODEC.decode(bytes).snapshot();
			test.assertTrue(decoded.settings().equals(new LaunchSettings(1, 250, 0.5)) &&
					decoded.fluid().required(prediction.normalSpeed()) == 195 &&
					Math.abs(decoded.fluid().energy(prediction.normalSpeed()) - 1.179) < 1e-8,
					"Incorrect glass hint after network round trip");
		}
		finally
		{
			bytes.release();
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void manualLaunch(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BlockPos launcher = test.absolutePos(new BlockPos(2, 2, 3));
		BlockPos receiver = launcher.east(6);
		for (BlockPos pos : List.of(launcher, receiver))
			level.setBlock(pos.below(), BlockReg.FLUID_STORAGE.get().defaultBlockState(), 2);
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
		test.assertTrue(network.configure(launcher, receiver, false), "Cannot bind launcher");
		Vec3 velocity = BallisticMedium.trajectory(level, BallisticSweep.pivot(launcher), receiver, false, launcher).orElseThrow();
		test.assertTrue(!network.aim(launcher, Vec3.ZERO) && !network.aim(launcher, new Vec3(0, 3.01, 0)) &&
				!network.aim(launcher, new Vec3(Double.NaN, 0, 0)), "Invalid manual velocity accepted");
		test.assertTrue(network.aim(launcher, new Vec3(0, 2, 0)), "Manual speed of two blocks per tick rejected");
		test.assertTrue(network.organ(launcher).receiver().isEmpty(), "Manual aim kept old target");
		Vec3 maximum = new Vec3(0, 3, 0);
		test.assertTrue(network.aim(launcher, maximum) && network.aim(launcher).orElseThrow().equals(maximum),
				"Maximum manual velocity rejected or changed");
		test.assertTrue(network.aim(launcher, velocity), "Cannot restore receiver trajectory");
		BallisticSweep.Prediction prediction = BallisticSweep.predict(level, launcher, velocity, false, ignored -> List.of());
		test.assertTrue(prediction.outcome() == BallisticSweep.Outcome.RECEIVER && prediction.receiver().orElseThrow().equals(receiver),
				"Preview did not identify the receiver");
		List<Vec3> path = prediction.points();
		test.assertTrue(path.getLast().distanceTo(BallisticSweep.receiverRim(receiver)) < 0.35, "Preview missed receiver");
		StackResources.Item stock = new StackResources.Item(new ItemStack(Items.IRON_INGOT, 3));
		test.assertTrue(network.insert(launcher, stock, false, false) == 3, "Cannot load manual launcher");
		RegistryAccess registry = level.registryAccess();
		BallisticData saved = BallisticData.load(network.data.save(new CompoundTag(), registry), registry);
		test.assertTrue(saved.writable && saved.organs.get(launcher).velocity().orElseThrow().equals(velocity), "Manual aim lost on reload");
		// The launch phase depends on the absolute position. Flight time starts at the muzzle.
		long latest = level.getGameTime() + BallisticNetwork.ORGAN_INTERVAL + BioBallisticOrganBlockEntity.CHARGE_TICKS;
		test.startSequence().
				thenWaitUntil(() -> test.assertTrue(network.organ(launcher).items().isEmpty(), "Unaddressed launcher did not fire")).
				thenExecute(() -> test.assertTrue(level.getGameTime() <= latest, "Manual launch missed its service interval")).
				thenExecuteAfter(path.size() - 1, () ->
				{
					test.assertTrue(network.organ(launcher).items().isEmpty() && network.aim(launcher).orElseThrow().equals(velocity),
							"Unaddressed launcher did not fire or forgot its aim");
					test.assertTrue(network.extract(receiver, false, 3, false).filter(resource ->
							resource.sameVariant(stock) && resource.amount() == 3).isPresent(), "Receiver missed unaddressed cargo");
					long[] ticks = java.util.Arrays.stream(level.getServer().getTickTimesNanos()).filter(value -> value > 0).sorted().toArray();
					if (ticks.length > 0)
						Database.LOGGER.info("GameTest tick p95={} ms samples={} active={} waiting={} held={}",
								ticks[(int)Math.ceil(ticks.length * 0.95) - 1] / 1000000d, ticks.length, network.flights(),
								network.data.waiting.size(), network.held().size());
					test.assertTrue(network.configure(launcher, receiver, true) && network.aim(launcher).isEmpty(), "Binding kept manual aim");
				}).
				thenSucceed();
	}

	@GameTest(template = "vessel")
	public static void muzzleAndCapture(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos launcher = test.absolutePos(new BlockPos(2, 2, 2));
		level.setBlock(launcher, BlockReg.BALLISTIC_LAUNCHER.get().defaultBlockState(), 2);
		Vec3 pivot = Vec3.atBottomCenterOf(launcher).add(0, 7.6 / 16, 0);
		BlockTransportEndpoint from = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), launcher), Direction.UP);
		TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), pivot), Optional.of(from));
		for (BlockPos receiver : List.of(launcher.east(7), launcher.east(3).south(4), launcher.east(6).above(),
				launcher.east(6).below(), launcher.east(2)))
		{
			level.setBlock(receiver, BlockReg.BALLISTIC_RECEIVER.get().defaultBlockState(), 2);
			checkFlight(test, origin, receiver, Vec3.ZERO);
			checkFlight(test, origin, receiver, new Vec3(0, 1, 0));
			level.setBlock(receiver, Blocks.AIR.defaultBlockState(), 2);
		}

		level.setBlock(launcher.east(), Blocks.STONE.defaultBlockState(), 2);
		Optional<BallisticSweep> blocked = BallisticSweep.scan(level, pivot.add(6.75 / 16, 0, 0), pivot.add(1, 0, 0), false, launcher);
		BallisticSweep.Prediction miss = BallisticSweep.predict(level, launcher, new Vec3(1, 0, 0), false, ignored -> List.of());
		test.assertTrue(miss.outcome() == BallisticSweep.Outcome.IMPACT && miss.receiver().isEmpty(), "Wall counted as a catch");
		test.assertTrue(blocked.orElseThrow().hit().isPresent(), "The launch sweep must still hit the adjacent wall");
		test.succeed();
	}

	private static void checkFlight(GameTestHelper test, TransportCargo.Origin origin, BlockPos receiver, Vec3 direction)
	{
		ServerLevel level = test.getLevel();
		BallisticMedium medium = TransportReg.BALLISTIC.get();
		BlockTransportEndpoint target = BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), receiver), Direction.UP);
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.STONE)), origin, Optional.of(target), 0);
		TransportMedium.Launch launch = new TransportMedium.Launch(Optional.of(target), direction);
		TransportCargo shot = medium.start(level, cargo, launch).orElseThrow();
		Vec3 velocity = ((BallisticMedium.Flight)shot.movement().orElseThrow()).velocity();
		Vec3 muzzle = origin.position().position().add(velocity.normalize().scale(6.75 / 16));
		test.assertTrue(shot.position().position().distanceTo(muzzle) < 1e-6, "Capsule missed the muzzle");
		for (int tick = 0; tick < 50; tick++)
		{
			BallisticMedium.Motion motion = medium.move(level, shot, (BallisticMedium.Flight)shot.movement().orElseThrow());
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
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(4, 2, 3));
		ItemStack axe = new ItemStack(Items.IRON_AXE);
		BlockState log = Blocks.OAK_LOG.defaultBlockState();
		ItemStack sealed = contact(test, pos, log, axe, true);
		test.assertTrue(level.getBlockState(pos) == log && sealed.getDamageValue() == 0, "Sealed tools must be isolated");
		Consumer<BlockEvent.BlockToolModificationEvent> cancel = event ->
		{
			if (event.getLevel() == level && pos.equals(event.getPos()) && !event.isSimulated())
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(cancel);
		try
		{
			ItemStack cancelled = contact(test, pos, log, axe, false);
			test.assertTrue(level.getBlockState(pos) == log && cancelled.getDamageValue() == 0, "Cancelled action charged the axe");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(cancel);
		}
		ItemStack used = contact(test, pos, log, axe, false);
		test.assertTrue(level.getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG) && used.getDamageValue() == 1, "Axe failed");
		ItemStack rejected = contact(test, pos, Blocks.STONE.defaultBlockState(), axe, false);
		test.assertTrue(rejected.getDamageValue() == 0 && level.getBlockState(pos).is(Blocks.STONE), "Rejected tool wore out");
		axe.setDamageValue(axe.getMaxDamage() - 1);
		test.assertTrue(contact(test, pos, log, axe, false).isEmpty(), "Broken tool stayed in transit");
		BlockState campfire = Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false);
		ItemStack charges = contact(test, pos, campfire, new ItemStack(Items.FIRE_CHARGE, 2), false);
		test.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.LIT) && charges.getCount() == 1, "Charge not spent");
		ItemStack hoe = contact(test, pos, BlockReg.NORPHED_DIRT_1.get().defaultBlockState(), new ItemStack(ItemReg.FLESH_HOE.get()), false);
		test.assertTrue(level.getBlockState(pos).is(BlockReg.BIO_FARMLAND.get()) && hoe.getDamageValue() == 1, "Bio till failed");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void treeProtection(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos base = test.absolutePos(new BlockPos(4, 2, 3));
		level.setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
		for (int i = 0; i < 3; i++)
			level.setBlockAndUpdate(base.above(i), Blocks.OAK_LOG.defaultBlockState());
		for (Direction face : Direction.Plane.HORIZONTAL)
			level.setBlockAndUpdate(base.above(2).relative(face), Blocks.OAK_LEAVES.defaultBlockState().
					setValue(BlockStateProperties.PERSISTENT, true));
		ItemStack axe = new ItemStack(Items.IRON_AXE);
		BlockState air = Blocks.AIR.defaultBlockState();
		ItemStack after = contact(test, base.east(), air, axe, false);
		test.assertTrue(after.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Decorative leaves counted as a crown");
		for (Direction face : Direction.Plane.HORIZONTAL)
			level.setBlockAndUpdate(base.above(2).relative(face), Blocks.OAK_LEAVES.defaultBlockState());
		ItemStack sealed = contact(test, base.east(), air, axe, true);
		test.assertTrue(sealed.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Sealed axe cut a tree");
		Consumer<BlockEvent.BreakEvent> protect = event ->
		{
			if (event.getLevel() == level && event.getPos().equals(base.above()))
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(protect);
		try
		{
			ItemStack cancelled = contact(test, base.east(), air, axe, false);
			test.assertTrue(cancelled.getDamageValue() == 0 && level.getBlockState(base).is(Blocks.OAK_LOG), "Partial cut after veto");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(protect);
		}
		axe.setDamageValue(axe.getMaxDamage() - 1);
		test.assertTrue(contact(test, base.east(), air, axe, false).isEmpty(), "Worn axe did not break");
		test.assertTrue(level.isEmptyBlock(base) && level.getBlockState(base.above()).is(Blocks.OAK_LOG), "Cut continued after break");
		BlockPos top = base.above(2);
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
			ItemStack used = contact(test, base.east(), air, new ItemStack(Items.IRON_AXE), false);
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
		ServerLevel level = test.getLevel();
		FileToIdConverter files = FileToIdConverter.json(Database.Interactions.REACTIONS);
		Registry<InteractionReaction> reactions = level.registryAccess().registryOrThrow(TransportProfileReg.REACTION);
		InteractionCatalog catalog = InteractionCatalog.get(level);
		RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		for (ResourceLocation file : files.listMatchingResources(level.getServer().getResourceManager()).keySet())
		{
			ResourceLocation id = files.fileToId(file);
			InteractionReaction rule = catalog.get(id).orElseThrow(() -> new IllegalStateException("Missing reaction " + id));
			test.assertTrue(reactions.getOptional(id).orElseThrow() == rule, "Catalog copied or reloaded " + id);
			JsonElement encoded = InteractionReaction.CODEC.encodeStart(ops, rule).getOrThrow();
			InteractionReaction.CODEC.parse(ops, encoded).getOrThrow();
		}
		ResourceLocation custom = ResourceLocation.fromNamespaceAndPath("testpack", "nested/clock");
		test.assertTrue(catalog.get(custom).orElseThrow().priority() == -9999, "Missing custom reaction");
		ServerLevel nether = level.getServer().getLevel(Level.NETHER);
		test.assertTrue(nether != null && InteractionCatalog.get(nether) == catalog, "Different catalogs on one server");
		for (String path : List.of("animal/feed", "farm/sow", "impact/tnt", "signal/solar", "thermal/exchange", "tissue/express_speed",
				"fell_tree", "item_ability", "paper_pulp", "torch_assembly", "water_plants"))
			test.assertTrue(catalog.get(Database.rl(path)).isPresent(), "Missing generated reaction " + path);
		InteractionReaction attack = catalog.get(Database.rl("animal/defend")).orElseThrow();
		test.assertTrue(attack.impact().orElseThrow().equals(new InteractionReaction.ImpactRule(0.05, false, false, true)),
				"Weapon reaction lost its impact rule");
		InteractionReaction exchange = catalog.get(Database.rl("thermal/exchange")).orElseThrow();
		test.assertTrue(!exchange.reserveContact() && exchange.effects().size() == 2 && exchange.participants().getLast().amount() == 125,
				"Smelting lost its fuel cost or contact policy");
		ResourceLocation mine = Database.rl("farm/mine");
		ResourceLocation sow = Database.rl("farm/sow");
		VesselProfiles.Exchange filter = new VesselProfiles.Exchange(true, 0.5, List.of(mine, sow), List.of(mine));
		test.assertTrue(filter.permits(sow) && !filter.permits(mine) && !filter.permits(Database.rl("thermal/ignite")), "Exchange filtering");
		test.assertTrue(ShellProfile.get(level, Database.rl("phase")).orElseThrow().portal(), "Missing phase shell");
		test.assertTrue(ShellProfile.get(level, Database.rl("permeable")).orElseThrow().permeable(), "Missing permeable shell");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void hostPermission(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		ResourceLocation tag = Database.rl("miner");
		UUID host = UUID.randomUUID();
		Vec3 at = Vec3.atCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
		InteractionParticipant.ObjectView view = new InteractionParticipant.ObjectView(host, 1, VesselTypeReg.VESSEL.get(), Optional.empty(), Set.of(tag), true);
		InteractionCondition condition = InteractionCatalog.get(level).get(Database.rl("farm/mine")).orElseThrow().conditions().getFirst();
		for (UUID id : List.of(host, UUID.randomUUID()))
		{
			InteractionContact contact = new InteractionContact(id, new TransportLocation(level.dimension(), at), TransportReg.PERISTALTIC.get(),
					Vec3.ZERO, new InteractionContact.Environment(0, false, false, 0, false), List.of(view), VesselProfiles.Exchange.STANDARD);
			test.assertTrue(condition.test(contact, Map.of("host", view), 0) == id.equals(host), "Mining permission leaked to adjacent vessel");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void rejectOverflow(GameTestHelper test)
	{
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		ServerLevel level = test.getLevel();
		BlockState water = Blocks.WATER.defaultBlockState();
		level.setBlock(pos, water, 2);
		InteractionParticipant.FluidView fluid = new InteractionParticipant.FluidView(pos, water.getFluidState());
		BallisticData data = BallisticNetwork.get(level).data;
		HashSet<UUID> ids = new HashSet<UUID>();
		TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), Vec3.atCenterOf(pos)), Optional.empty());
		StackResources.Item bottles = new StackResources.Item(new ItemStack(Items.GLASS_BOTTLE, 2));
		try
		{
			int fill = BallisticData.MAX_RESOURCES - data.resources() - 1;
			for (int i = 0; i < fill; i++)
			{
				TransportCargo cargo = TransportCargo.create(bottles, origin, Optional.empty(), 0);
				ids.add(cargo.id());
				data.cargoes.put(cargo.id(), cargo);
			}
			TransportResource result = react(test, pos, bottles, fluid, false).orElseThrow();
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
		BlockPos soil = test.absolutePos(new BlockPos(4, 2, 4));
		ServerLevel level = test.getLevel();
		BlockState farmland = Blocks.FARMLAND.defaultBlockState();
		Consumer<BlockEvent.EntityPlaceEvent> protect = event ->
		{
			if (event.getPos().equals(soil.above()))
				event.setCanceled(true);
		};
		NeoForge.EVENT_BUS.addListener(protect);
		try
		{
			ItemStack seeds = contact(test, soil, farmland, Items.WHEAT_SEEDS.getDefaultInstance(), false);
			test.assertTrue(seeds.is(Items.WHEAT_SEEDS) && level.isEmptyBlock(soil.above()), "Denied planting changed world or cargo");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(protect);
		}
		ItemStack used = contact(test, soil, farmland, Items.WHEAT_SEEDS.getDefaultInstance(), false);
		test.assertTrue(used.isEmpty() && level.getBlockState(soil.above()).is(Blocks.WHEAT), "Planting failed after cancellation");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void animalContacts(GameTestHelper test)
	{
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		Sheep sheep = test.spawn(EntityType.SHEEP, new BlockPos(3, 2, 3));
		InteractionParticipant.EntityView actor = new InteractionParticipant.EntityView(sheep.getUUID(), EntityType.SHEEP.builtInRegistryHolder(), Vec3.ZERO);
		StackResources.Item shears = new StackResources.Item(Items.SHEARS.getDefaultInstance());
		StackResources.Item used = (StackResources.Item)react(test, pos, shears, actor, false).orElseThrow();
		test.assertTrue(sheep.isSheared() && used.stack().getDamageValue() == 1, "Sheep shearing");
		StackResources.Item again = (StackResources.Item)react(test, pos, used, actor, false).orElseThrow();
		test.assertTrue(again.stack().getDamageValue() == 1, "Sheared twice");
		StackResources.Item wheat = new StackResources.Item(new ItemStack(Items.WHEAT, 2));
		test.assertTrue(react(test, pos, wheat, actor, false).orElseThrow().amount() == 1 && sheep.isInLove(), "Wheat feeding");
		sheep.igniteForSeconds(2);
		StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 50));
		test.assertTrue(react(test, pos, water, actor, false).orElseThrow().amount() == 25 && !sheep.isOnFire(), "Douse burning sheep");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void impactTargets(GameTestHelper test)
	{
		BlockPos local = new BlockPos(3, 2, 3);
		BlockPos pos = test.absolutePos(local);
		StackResources.Item anvil = new StackResources.Item(Items.ANVIL.getDefaultInstance());
		Cow cow = test.spawn(EntityType.COW, local);
		InteractionParticipant.EntityView animal = new InteractionParticipant.EntityView(cow.getUUID(), EntityType.COW.builtInRegistryHolder(), Vec3.ZERO);
		float health = cow.getHealth();
		test.assertTrue(react(test, pos, anvil, animal, false).isPresent() && cow.getHealth() == health, "Friendly target was hit");
		Zombie zombie = test.spawn(EntityType.ZOMBIE, local);
		InteractionParticipant.EntityView hostile = new InteractionParticipant.EntityView(zombie.getUUID(), EntityType.ZOMBIE.builtInRegistryHolder(), Vec3.ZERO);
		float before = zombie.getHealth();
		test.assertTrue(react(test, pos, anvil, hostile, false).isEmpty() && zombie.getHealth() < before, "Hostile impact failed");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void farmContacts(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos soil = test.absolutePos(new BlockPos(3, 2, 3));
		BlockState farmland = Blocks.FARMLAND.defaultBlockState();
		level.setBlock(soil, farmland, 2);
		StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 100));
		Optional<TransportResource> rest = react(test, soil, water, new InteractionParticipant.BlockView(soil, farmland), false);
		test.assertTrue(rest.orElseThrow().amount() == 90 && level.getBlockState(soil).getValue(BlockStateProperties.MOISTURE) == 7,
				"Hydration must spend exactly 10 mB");
		BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
		ItemStack hoe = contact(test, soil.above(), wheat, Items.IRON_HOE.getDefaultInstance(), false);
		test.assertTrue(hoe.getDamageValue() == 1 && level.getBlockState(soil.above()) != wheat, "Mature crop was not harvested once");
		ItemStack second = contact(test, soil.above(), Blocks.WHEAT.defaultBlockState(), hoe, false);
		test.assertTrue(second.getDamageValue() == 1, "Immature crop damaged hoe");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void containerContacts(GameTestHelper test)
	{
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		Cow cow = test.spawn(EntityType.COW, new BlockPos(3, 2, 3));
		InteractionParticipant.EntityView animal = new InteractionParticipant.EntityView(cow.getUUID(), EntityType.COW.builtInRegistryHolder(), Vec3.ZERO);
		StackResources.Item bucket = new StackResources.Item(Items.BUCKET.getDefaultInstance());
		Optional<TransportResource> milk = react(test, pos, bucket, animal, false);
		test.assertTrue(((StackResources.Item)milk.orElseThrow()).stack().is(Items.MILK_BUCKET), "Failed to milk cow");
		ServerLevel level = test.getLevel();
		level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
		InteractionParticipant.FluidView fluid = new InteractionParticipant.FluidView(pos, level.getFluidState(pos));
		StackResources.Item bottle = new StackResources.Item(Items.GLASS_BOTTLE.getDefaultInstance());
		Optional<TransportResource> water = react(test, pos, bottle, fluid, false);
		test.assertTrue(((StackResources.Item)water.orElseThrow()).stack().is(Items.POTION), "Failed to fill bottle");
		test.assertTrue(react(test, pos, bottle, fluid, true).orElseThrow().variant().equals(bottle.variant()), "Sealed bottle changed");
		test.succeed();
	}

	private static ItemStack contact(GameTestHelper test, BlockPos pos, BlockState state, ItemStack stack, boolean sealed)
	{
		ServerLevel level = test.getLevel();
		level.setBlock(pos, state, 2);
		Optional<TransportResource> after = react(test, pos, new StackResources.Item(stack), new InteractionParticipant.BlockView(pos, state), sealed);
		return after.isEmpty() ? ItemStack.EMPTY : ((StackResources.Item)after.get()).stack();
	}

	private static Optional<TransportResource> react(GameTestHelper test, BlockPos pos, TransportResource input,
													 InteractionParticipant actor, boolean sealed)
	{
		ServerLevel level = test.getLevel();
		BallisticNetwork network = BallisticNetwork.get(level);
		BallisticReactions reactions = new BallisticReactions(network);
		Vec3 at = Vec3.atCenterOf(pos).add(0, 0.64, 0);
		TransportCargo.Origin origin = new TransportCargo.Origin(network.location(at), Optional.empty());
		ShellProfile shell = ShellProfile.get(level, ShellProfile.STANDARD).orElseThrow();
		BallisticMedium.Flight flight = new BallisticMedium.Flight(new Vec3(0, -1, 0), Optional.of(ShellProfile.STANDARD), shell, sealed ? 1 : 0, 1);
		TransportCargo cargo = TransportCargo.create(input, origin, Optional.empty(), 0).withMovement(flight);
		network.data.cargoes.put(cargo.id(), cargo);
		InteractionContact sample = reactions.contact(cargo, at, List.of(), List.of(actor));
		reactions.process(List.of(sample, sample));
		TransportCargo after = network.data.cargoes.remove(cargo.id());
		return Optional.ofNullable(after).map(TransportCargo :: resource);
	}
}
