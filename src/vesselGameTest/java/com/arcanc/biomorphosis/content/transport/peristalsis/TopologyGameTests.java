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
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.content.network.packets.C2SVesselWall;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselWall;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents;
import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.FluidReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDomain;
import com.arcanc.biomorphosis.content.transport.TransportLoad;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.ballistic.TransferFixture;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEngine;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionPredicate;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorConfiguration;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTool;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselConstruction;
import com.arcanc.biomorphosis.content.transport.vessel.SpleenInventory;
import com.arcanc.biomorphosis.content.transport.vessel.TrophicNodeObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectIndex;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectRaycast;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("biomorphosis")
@PrefixGameTestTemplate(false)
public final class TopologyGameTests
{
	/** Independent ledger so the rest of the test batch cannot consume this movement budget. */
	private static final class Traffic
	{
		private final PeristalticData ledger = new PeristalticData();
		private final ShipmentQueues queues = new ShipmentQueues(this.ledger.shipments);
		private final TransportLocation at;
		private final StackResources.Item resource = new StackResources.Item(new ItemStack(Items.COAL));
		private long sequence;

		private Traffic(GameTestHelper test)
		{
			this.at = new TransportLocation(test.getLevel().dimension(), Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3))));
		}

		private void add(UUID vessel, Optional<UUID> owner, int count, int priority)
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(this.at, Optional.empty(), owner);
			PeristalticMedium.State state = new PeristalticMedium.State(List.of(new PeristalticMedium.Leg(vessel, 1, true)), 0, 1);
			for (int index = 0; index < count; index++)
			{
				UUID id = new UUID(2, this.sequence++);
				TransportCargo cargo = new TransportCargo(id, this.resource, origin, Optional.empty(), this.at, priority, false, List.of(), Optional.of(state));
				this.ledger.shipments.put(id, new PeristalticData.Shipment(Optional.empty(), cargo, 4800));
				this.queues.add(cargo, state);
			}
		}

		private void remove(TransportCargo cargo)
		{
			this.queues.remove(cargo.id(), (PeristalticMedium.State)cargo.movement().orElseThrow());
			this.ledger.shipments.remove(cargo.id());
		}

		private List<TransportCargo> tick(GameTestHelper test)
		{
			List<TransportCargo> visits = new ArrayList<>();
			this.queues.tick(shipment -> visits.add(shipment.cargo()));
			test.assertTrue(visits.size() == 256 && visits.stream().map(TransportCargo :: id).distinct().count() == 256,
					"Lost slots or duplicate service");
			return visits;
		}
	}

	@GameTest(template = "vessel")
	public static void competingSpleens(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(2, 2, 3));
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SpleenTester"));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		PeristalticData data = PeristalticData.get(level);
		SpleenInventory first = induce(test, owner, pos);
		SpleenInventory second = induce(test, owner, pos.east(4));
		TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), first.node().center()),
				Optional.empty(), Optional.of(owner.getUUID()), new TransportDomain(Database.rl("recovery"), UUID.randomUUID()));
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.EMERALD, 7)), origin, Optional.empty(), 2);
		data.shipments.put(cargo.id(), new PeristalticData.Shipment(Optional.empty(), cargo, 0));
		test.runAfterDelay(1, () ->
		{
			first.collect(false);
			second.collect(false);
			test.assertTrue(first.occupied() + second.occupied() == 1 && network.cargo(cargo.id()).isEmpty() &&
					!data.spleens.store(second.node().id(), 1, cargo), "Two recovery slots claimed the same cargo");
			SpleenInventory filled = first.occupied() == 1 ? first : second;
			TrophicNodeObject node = filled.node();
			test.assertTrue(filled.extractItem(0, 3, false).getCount() == 3, "Partial withdrawal failed");
			RegistryAccess registry = level.registryAccess();
			PeristalticData loaded = PeristalticData.load(data.save(new CompoundTag(), registry), registry);
			TransportCargo restored = loaded.spleens.get(node.id(), 0);
			test.assertTrue(restored.id().equals(cargo.id()) && restored.origin().equals(origin) && restored.resource().amount() == 4,
					"Lost recovery provenance across reload");
			WorldObjectManager objects = WorldObjectManager.get(level);
			TrophicNodeObject normal = new TrophicNodeObject(node.id(), node.owner(), node.center(), node.attachment(), node.profile(),
					node.tissue(), node.integrity(), node.geometryVersion());
			objects.replace(normal, objects.find(node.id()).orElseThrow().revision()).orElseThrow();
			test.assertTrue(!filled.valid() && filled.extractItem(0, 4, false).isEmpty() && data.spleens.get(node.id(), 0) == null &&
					network.cargo(cargo.id()).orElseThrow().resource().amount() == 4, "Induction change lost or duplicated contents");
			List<TransportCargo> orphaned = new ArrayList<>();
			SpleenInventory.reconcile(level, loaded.spleens, id -> orphaned.addAll(loaded.spleens.release(id)));
			test.assertTrue(orphaned.size() == 1 && orphaned.getFirst().origin().equals(origin) &&
					loaded.spleens.get(node.id(), 0) == null, "Orphaned slot survived reconciliation");
			data.shipments.remove(cargo.id());
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void shipmentSaveProtection(GameTestHelper test)
	{
		RegistryAccess registry = test.getLevel().registryAccess();
		Traffic traffic = new Traffic(test);
		traffic.add(UUID.randomUUID(), Optional.of(UUID.randomUUID()), 1, 5);
		PeristalticData data = traffic.ledger;
		TransportCargo cargo = data.shipments.values().iterator().next().cargo();
		UUID receptor = UUID.randomUUID();
		data.pausedReceptors.add(receptor);
		data.shipments.put(cargo.id(), new PeristalticData.Shipment(Optional.of(receptor), cargo, 4800, true, true,
				new PeristalticData.Heat(4, 18, 1)));
		CompoundTag valid = data.save(new CompoundTag(), registry);
		CompoundTag legacy = valid.copy();
		legacy.remove("format");
		PeristalticData loaded = PeristalticData.load(legacy, registry);
		test.assertTrue(loaded.writable() && loaded.pausedReceptors.contains(receptor) && loaded.shipments.get(cargo.id()).awaitingReceiver() &&
				loaded.save(new CompoundTag(), registry).equals(valid), "Pending receiver or heat changed across reload");
		for (CompoundTag damaged : TransferFixture.damaged(valid, "shipments"))
		{
			PeristalticData rejected = PeristalticData.load(damaged, registry);
			test.assertTrue(!rejected.writable() && rejected.resources() == 0 && rejected.save(new CompoundTag(), registry).equals(damaged),
					"Damaged shipment ledger exposed partial records or changed on save");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void extractionChanges(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockPos pos = start.east(7);
		level.setBlockAndUpdate(pos, Blocks.LAPIS_BLOCK.defaultBlockState());
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () ->
		{
			for (boolean liquid : new boolean[] {false, true})
				for (TransferFixture.Change change : TransferFixture.Change.values())
					try (TransferFixture handler = new TransferFixture(level, pos, liquid, change,
							change == TransferFixture.Change.COMPONENTS ? 2 : 0))
					{
						BlockTransportEndpoint source = handler.endpoint(Direction.UP);
						UUID id = UUID.randomUUID();
						ReceptorStatus result = network.send(id, source, Optional.empty(), ResourcePredicates.Any.INSTANCE, 8, 0, 1);
						List<TransportCargo> cargoes = PeristalticData.get(level).shipments.values().stream().
								filter(shipment -> shipment.receptor().filter(id :: equals).isPresent()).map(PeristalticData.Shipment :: cargo).toList();
						if (change == TransferFixture.Change.DISAPPEAR)
						{
							test.assertTrue(result == ReceptorStatus.EMPTY && cargoes.isEmpty() && handler.balance() == 8, "Vanished capability debited");
							continue;
						}
						test.assertTrue(cargoes.size() == 1, "Expected one actual extraction for " + change + ": " + result);
						TransportCargo cargo = cargoes.getFirst();
						test.assertTrue(cargo.resource().sameVariant(handler.actual()) && cargo.origin().endpoint().orElseThrow().equals(source) &&
								cargo.resource().amount() + handler.balance() == 8, "Lost variant, provenance or quantity");
						if (change == TransferFixture.Change.SHORT)
						{
							test.assertTrue(result == ReceptorStatus.SENT && cargo.movement().isPresent() && cargo.resource().amount() == 3 &&
									network.inLumen(vessel.id()).contains(cargo.id()), "Simulated quantity entered vessel");
							continue;
						}
						test.assertTrue(result == ReceptorStatus.PAUSED && cargo.movement().isEmpty(), "Wrong variant entered vessel");
						handler.checkRecovery(test, cargo, source, network :: recover, network :: cargo);
					}
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void independentNetworks(GameTestHelper test)
	{
		Traffic traffic = new Traffic(test);
		UUID busy = new UUID(0, 1);
		UUID small = new UUID(0, 2);
		Optional<UUID> owner = Optional.of(new UUID(1, 1));
		traffic.queues.assigned(busy, 1);
		traffic.queues.assigned(small, 2);
		traffic.add(busy, owner, 1792, 1000);
		traffic.add(small, owner, 1, -1000);
		for (int tick = 0; tick < 12; tick++)
		{
			List<TransportCargo> visits = traffic.tick(test);
			test.assertTrue(visits.stream().filter(cargo -> cargo.priority() < 0).count() == 1, "Small network starved");
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void movementDomains(GameTestHelper test)
	{
		Traffic traffic = new Traffic(test);
		UUID first = new UUID(0, 1);
		UUID second = new UUID(0, 2);
		Optional<UUID> owner = Optional.of(new UUID(1, 1));
		Optional<UUID> other = Optional.of(new UUID(1, 2));
		traffic.queues.assigned(first, 1);
		traffic.queues.assigned(second, 2);
		traffic.add(first, owner, 512, 0);
		traffic.add(first, other, 256, 0);
		traffic.add(first, Optional.empty(), 256, 0);
		traffic.add(second, owner, 512, 1);
		for (int tick = 0; tick < 6; tick++)
		{
			List<TransportCargo> visits = traffic.tick(test);
			List<TransportCargo> shared = visits.stream().filter(cargo -> cargo.priority() == 0).toList();
			test.assertTrue(shared.size() == 128, "Owner count changed the network share");
			for (TransportDomain domain : List.of(TransportDomain.forOwner(owner), TransportDomain.forOwner(other), TransportDomain.NEUTRAL))
			{
				long count = shared.stream().filter(cargo -> cargo.origin().domain().equals(domain)).count();
				test.assertTrue(count == 42 || count == 43, "Unequal domain share");
			}
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void movementPriority(GameTestHelper test)
	{
		Traffic traffic = new Traffic(test);
		UUID vessel = new UUID(0, 1);
		traffic.queues.assigned(vessel, 1);
		traffic.add(vessel, Optional.empty(), 512, -1000);
		Set<UUID> waiting = new HashSet<>(traffic.ledger.shipments.keySet());
		traffic.add(vessel, Optional.empty(), 512, 1000);
		for (int tick = 0; tick < 8; tick++)
		{
			List<TransportCargo> visits = traffic.tick(test);
			if (tick == 0)
				test.assertTrue(visits.getFirst().priority() == 1000, "Priority ignored outside FIFO prefix");
			int replacements = 0;
			for (TransportCargo cargo : visits)
				if (cargo.priority() < 0)
					waiting.remove(cargo.id());
				else
				{
					traffic.remove(cargo);
					replacements++;
				}
			test.assertTrue(replacements == 192, "Wrong priority share during sustained load");
			traffic.add(vessel, Optional.empty(), replacements, 1000);
		}
		test.assertTrue(waiting.isEmpty(), "Low priority cargo starved under continuous arrivals");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void firstAccessToPower(GameTestHelper test)
	{
		Traffic traffic = new Traffic(test);
		UUID vessel = new UUID(0, 1);
		traffic.queues.assigned(vessel, 1);
		traffic.add(vessel, Optional.empty(), 1, -1000);
		traffic.add(vessel, Optional.empty(), 255, 1000);
		// Only the first selected cargo could advance if a single move exhausted the component.
		for (int tick = 0; tick < 8; tick++)
		{
			List<TransportCargo> visits = traffic.tick(test);
			test.assertTrue(visits.getFirst().priority() == (tick % 4 == 3 ? -1000 : 1000), "First access did not rotate");
			for (TransportCargo cargo : visits)
				if (cargo.priority() > 0)
					traffic.remove(cargo);
			traffic.add(vessel, Optional.empty(), 255, 1000);
		}
		test.succeed();
	}

	@GameTest(template = "vessel", batch = "load_peristalsis", timeoutTicks = 300)
	public static void shipmentLoad(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		for (int x = 0; x <= 7; x++)
			level.setBlockAndUpdate(start.east(x), Blocks.STONE.defaultBlockState());
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		List<Attachments.Surface> anchors = List.of(new Attachments.Surface(start, Direction.UP, new Vec3(0.5, 1, 0.5)),
				new Attachments.Surface(start.east(7), Direction.UP, new Vec3(0.5, 1, 0.5)));
		VesselObject vessel = VesselConstruction.planVessel(level, UUID.randomUUID(), UUID.randomUUID(),
				VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		WorldObjectManager objects = WorldObjectManager.get(level);
		objects.add(vessel).orElseThrow();
		VesselTopology graph = new VesselTopology(level);
		ReceptorPlanner planner = new ReceptorPlanner(level, graph, PeristalticNetwork.get(level), new PeristalticData());
		List<UUID> mounted = new ArrayList<>();
		TransportLoad.run(test, "A", 260, step ->
		{
			int index = Math.max(0, step - 20);
			int receivers = List.of(4, 12, 24, 64).get(index / 60);
			int networks = List.of(1, 4, 16).get(index / 20 % 3);
			int eighths = List.of(0, 4, 6, 7).get(index / 5 % 4);
			int count = List.of(64, 256, 512, 1024, 2048).get(index % 5);
			if (step == 0 || step > 20 && index % 60 == 0)
			{
				unmount(objects, mounted);
				for (int i = 0; i < receivers; i++)
				{
					UUID id = new UUID(vessel.id().getMostSignificantBits(), i);
					ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.of(destination), Optional.empty(),
							List.of(), i == receivers - 1 ? 8 : 1, 20, 0, 0, ReceptorSettings.Direction.BOTH, false, List.of());
					ReceptorObject receiver = ReceptorObject.mount(id, vessel.owner(),
							new Attachments.Along(vessel.id(), 1, 0, vessel.geometryVersion()), vessel.along(1, 0).orElseThrow(),
							vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.RETRIEVER.get(), settings));
					objects.add(receiver).orElseThrow();
					mounted.add(id);
				}
			}
			graph.update();
			VesselTopology.Edge edge = graph.edge(vessel.id());
			if (edge != null)
				graph.component(edge);
			if (step < 20)
				return;
			test.assertTrue(edge != null && graph.component(edge) != null, "Receiver graph unavailable at " + step);
			checkRouteCache(test, graph, vessel.id(), index);
			Traffic traffic = new Traffic(test);
			int active = count - count * eighths / 8;
			for (int group = 0; group < networks; group++)
			{
				UUID ready = new UUID(TransportLoad.SEED, group);
				UUID sleeping = new UUID(-TransportLoad.SEED, group);
				traffic.queues.assigned(ready, group + 1);
				traffic.queues.assigned(sleeping, group + 1);
				traffic.queues.availability(sleeping, false);
				traffic.add(ready, Optional.empty(), (active + group) / networks, 0);
			}
			for (int group = 0; group < networks; group++)
				traffic.add(new UUID(-TransportLoad.SEED, group), Optional.empty(), (count - active + group) / networks, 0);
			int[] seen = new int[count];
			int visits = 0;
			int wait = 0;
			for (int tick = 1; tick <= 24; tick++)
			{
				List<TransportCargo> batch = new ArrayList<>();
				traffic.queues.tick(shipment -> batch.add(shipment.cargo()));
				test.assertTrue(batch.size() == Math.min(active, 256), "Lost movement slot");
				for (TransportCargo cargo : batch)
				{
					int id = (int)cargo.id().getLeastSignificantBits();
					test.assertTrue(id < active && seen[id] != tick, "Suspended or duplicate movement");
					wait = Math.max(wait, tick - seen[id]);
					seen[id] = tick;
				}
				visits += batch.size();
			}
			test.assertTrue(Arrays.stream(seen).filter(value -> value > 0).count() == active && traffic.ledger.resources() == count &&
					traffic.ledger.shipments.values().stream().mapToInt(entry -> entry.cargo().resource().amount()).sum() == count,
					"Shipment starvation or imbalance");
			TransportCargo first = traffic.ledger.shipments.values().iterator().next().cargo();
			TransportCargo sample = first.revise(first.resource().withAmount(4), Optional.empty(), first.position(), false, Optional.empty());
			PeristalticMedium.Leg leg = new PeristalticMedium.Leg(vessel.id(), vessel.topologyVersion(), true);
			ReceptorPlanner.ReceiverSearch search = planner.claim(sample, edge, leg, Set.of());
			int retries = 0;
			while (search.pending() && retries < 8)
			{
				graph.update();
				search = planner.claim(sample, edge, leg, Set.of());
				retries++;
			}
			test.assertTrue(search.target().orElseThrow().receptor().id().equals(mounted.getLast()) &&
					retries == (receivers - 1) / 12, "Skipped receiver or repeated page");
			Database.LOGGER.info("LoadA cargo={} unloadedEighths={} networks={} receivers={} active={} visits={} maxWait={} retries={} resources={}",
					count, eighths, networks, receivers, active, visits, wait, retries, traffic.ledger.resources());
			if (step == 259)
			{
				unmount(objects, mounted);
				objects.remove(vessel.id(), objects.find(vessel.id()).orElseThrow().revision());
			}
		});
	}

	private static void checkRouteCache(GameTestHelper test, VesselTopology graph, UUID vessel, int index)
	{
		VesselTopology.End start = new VesselTopology.End(vessel, false);
		VesselTopology.End end = new VesselTopology.End(vessel, true);
		// Distinct exclusion sets create distinct keys without changing the one-edge path.
		for (int i = index * 3; i < index * 3 + 3; i++)
		{
			Set<VesselTopology.Directed> excluded = Set.of(new VesselTopology.Directed(new UUID(TransportLoad.SEED, i), true));
			test.assertTrue(graph.route(start, end, excluded).isEmpty() && graph.route(start, end, excluded).isEmpty() &&
					graph.routePending(start, end, excluded), "Duplicate route request skipped pending state");
		}
		if (index != 239)
			return;
		graph.update();
		int hits = 0;
		for (int i = 0; i < 720; i++)
		{
			Set<VesselTopology.Directed> excluded = Set.of(new VesselTopology.Directed(new UUID(TransportLoad.SEED, i), true));
			if (graph.routeStatus(start, end, excluded) == VesselTopology.RouteStatus.FOUND)
				hits++;
		}
		test.assertTrue(hits == 512, "Route cache size changed " + hits);
		Database.LOGGER.info("LoadA routeKeys=720 cached={}", hits);
	}

	private static void unmount(WorldObjectManager objects, List<UUID> mounted)
	{
		for (UUID id : mounted)
			objects.remove(id, objects.find(id).orElseThrow().revision());
		mounted.clear();
	}

	@GameTest(template = "vessel")
	public static void shipmentBudget(GameTestHelper test)
	{
		PeristalticData ledger = new PeristalticData();
		ShipmentQueues queues = new ShipmentQueues(ledger.shipments);
		UUID loaded = UUID.randomUUID();
		UUID unloaded = UUID.randomUUID();
		TransportLocation at = new TransportLocation(test.getLevel().dimension(), Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3))));
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty());
		StackResources.Item resource = new StackResources.Item(new ItemStack(Items.COAL));
		Set<UUID> active = new HashSet<>();
		for (int index = 0; index < 2048; index++)
		{
			UUID id = new UUID(1, index);
			UUID vessel = index < 256 ? loaded : unloaded;
			PeristalticMedium.State state = new PeristalticMedium.State(List.of(new PeristalticMedium.Leg(vessel, 1, true)), 0, 1);
			TransportCargo cargo = new TransportCargo(id, resource, origin, Optional.empty(), at, 0, index % 2 == 0, List.of(), Optional.of(state));
			ledger.shipments.put(id, new PeristalticData.Shipment(Optional.empty(), cargo, 4800));
			queues.add(cargo, state);
			if (vessel.equals(loaded))
				active.add(id);
		}
		queues.availability(unloaded, false);
		queues.availability(unloaded, false);
		List<UUID> visits = new ArrayList<>();
		for (int tick = 0; tick < 3; tick++)
		{
			visits.clear();
			queues.tick(shipment -> visits.add(shipment.cargo().id()));
			test.assertTrue(visits.size() == 256 && active.equals(Set.copyOf(visits)), "Unloaded cargo consumed movement budget");
		}
		test.assertTrue(queues.inLumen(unloaded).size() == 1792 && ledger.resources() == 2048, "Suspension changed custody");
		queues.availability(unloaded, true);
		queues.availability(unloaded, true);
		Set<UUID> serviced = new HashSet<>();
		for (int tick = 0; tick < 16; tick++)
		{
			visits.clear();
			queues.tick(shipment -> visits.add(shipment.cargo().id()));
			test.assertTrue(visits.size() == 256 && Set.copyOf(visits).size() == 256 &&
					visits.stream().filter(id -> ledger.shipments.get(id).cargo().returning()).count() == 192,
					"Shared budget or return preference violated");
			serviced.addAll(visits);
		}
		test.assertTrue(serviced.equals(ledger.shipments.keySet()), "Missed cargo after duplicate load");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void suspendedReturn(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		PeristalticData ledger = new PeristalticData();
		ShipmentQueues queues = new ShipmentQueues(ledger.shipments);
		VesselTopology graph = new VesselTopology(level, queues);
		WorldObjectManager objects = WorldObjectManager.get(level);
		BlockPos center = test.absolutePos(new BlockPos(3, 2, 3));
		BlockPos start = new BlockPos((center.getX() & ~15) + 14, center.getY(), center.getZ());
		BlockPos end = start.east(4);
		Attachments.Surface first = new Attachments.Surface(start, Direction.UP, new Vec3(0.5, 1, 0.5));
		Attachments.Surface last = new Attachments.Surface(end, Direction.UP, first.localPoint());
		VesselObject vessel = edge(VesselProfiles.vessel(level, VesselProfiles.DEFAULT).orElseThrow(), Vec3.atCenterOf(start), first, last, 4);
		WorldObjectSnapshot snapshot = objects.add(vessel).orElseThrow();
		graph.update();
		UUID id = UUID.randomUUID();
		TransportLocation at = new TransportLocation(level.dimension(), vessel.path().position(2));
		PeristalticMedium.State state = new PeristalticMedium.State(List.of(new PeristalticMedium.Leg(vessel.id(), vessel.topologyVersion(), true)), 0, 2);
		ItemStack stack = new ItemStack(Items.DIAMOND, 3);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("Waiting"));
		TransportCargo cargo = new TransportCargo(id, new StackResources.Item(stack), new TransportCargo.Origin(at, Optional.empty()),
				Optional.empty(), at, 3, true, List.of(), Optional.of(state),
				List.of(new TransportCargo.Exposure(Database.rl("thermal/freeze"), 3, level.getGameTime())));
		PeristalticData.Shipment shipment = new PeristalticData.Shipment(Optional.of(UUID.randomUUID()), cargo, 4800);
		ledger.shipments.put(id, shipment);
		queues.add(cargo, state);
		List<PeristalticData.Shipment> visits = new ArrayList<>();
		queues.tick(visits :: add);
		test.assertTrue(visits.size() == 1, "Return not active");
		visits.clear();
		graph.chunkChanged(ChunkPos.asLong(start), false);
		graph.chunkChanged(ChunkPos.asLong(end), false);
		graph.update();
		CompoundTag saved = ledger.save(new CompoundTag(), level.registryAccess());
		PeristalticData restored = PeristalticData.load(saved, level.registryAccess());
		test.assertTrue(restored.writable() && restored.save(new CompoundTag(), level.registryAccess()).equals(saved),
				"Suspended return lost movement, components or exposure");
		queues.tick(visits :: add);
		graph.chunkChanged(ChunkPos.asLong(end), true);
		graph.chunkChanged(ChunkPos.asLong(end), true);
		graph.update();
		queues.tick(visits :: add);
		test.assertTrue(visits.isEmpty() && queues.inLumen(vessel.id()).contains(id), "Partial load resumed return");
		graph.chunkChanged(ChunkPos.asLong(start), true);
		graph.update();
		graph.chunkChanged(ChunkPos.asLong(start), true);
		graph.update();
		queues.tick(visits :: add);
		test.assertTrue(visits.size() == 1 && visits.getFirst() == shipment && graph.exists(state.leg()), "Return duplicated or changed");
		visits.clear();
		graph.chunkChanged(ChunkPos.asLong(end), false);
		graph.update();
		objects.remove(vessel.id(), snapshot.revision());
		graph.update();
		queues.tick(visits :: add);
		test.assertTrue(visits.size() == 1 && !graph.exists(state.leg()), "Destroyed vessel left a stranded wait");
		queues.remove(id, state);
		queues.tick(visits :: add);
		test.assertTrue(visits.size() == 1 && queues.inLumen(vessel.id()).isEmpty(), "Removed cargo was requeued");
		test.succeed();
	}

	@GameTest(template = "vessel", batch = "suspended_transport")
	public static void destroyedDuringReturn(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		WorldObjectManager objects = WorldObjectManager.get(level);
		long chunk = ChunkPos.asLong(start);
		test.runAfterDelay(5, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(0)), Optional.empty());
			UUID id = network.enqueueFree(vessel.id(), 0, true, new StackResources.Item(new ItemStack(Items.DIAMOND, 3)), origin, 0).orElseThrow();
			test.runAfterDelay(9, () ->
			{
				network.beginReturn(network.shipment(id).orElseThrow());
				TransportCargo before = network.cargo(id).orElseThrow();
				PeristalticNetwork.chunkChanged(level, chunk, false);
				test.runAfterDelay(3, () ->
				{
					PeristalticNetwork.chunkChanged(level, chunk, true);
					PeristalticNetwork.chunkChanged(level, chunk, true);
					test.assertTrue(network.cargo(id).orElseThrow() == before, "Suspended return advanced");
				});
				test.runAfterDelay(6, () ->
				{
					TransportCargo resumed = network.cargo(id).orElseThrow();
					test.assertTrue(resumed.returning() && !resumed.position().equals(before.position()), "Return did not resume");
					PeristalticNetwork.chunkChanged(level, chunk, false);
				});
				test.runAfterDelay(8, () -> objects.remove(vessel.id(), objects.find(vessel.id()).orElseThrow().revision()));
				test.runAfterDelay(10, () ->
				{
					PeristalticNetwork.chunkChanged(level, chunk, true);
					test.assertTrue(network.heldCargo().stream().filter(cargo -> cargo.id().equals(id) &&
							cargo.resource() == before.resource()).count() == 1 && network.inLumen(vessel.id()).isEmpty(),
							"Destroyed waiting vessel did not retain exactly one cargo");
					test.succeed();
				});
			});
		});
	}

	@GameTest(template = "vessel", batch = "load_interactions", timeoutTicks = 160)
	public static void interactionLoad(GameTestHelper test)
	{
		InteractionLoad load = new InteractionLoad(test);
		TransportLoad.run(test, "B", 128, load :: tick);
	}

	private static final class InteractionLoad implements InteractionEngine.ExposureHost
	{
		private static final int PAIRS = 320;
		private static final int COLD = 32;
		private final GameTestHelper test;
		private final ServerLevel level;
		private final BlockPos ice;
		private final TransportCargo.Origin origin;
		private final List<UUID> water = new ArrayList<>();
		private final List<UUID> fuel = new ArrayList<>();
		private PeristalticData data = new PeristalticData();
		private InteractionEngine engine = new InteractionEngine();
		private int torches;
		private int frozen;
		private int committed;
		private int wave;
		private long identifier;

		private InteractionLoad(GameTestHelper test)
		{
			this.test = test;
			this.level = test.getLevel();
			this.ice = test.absolutePos(new BlockPos(3, 2, 3));
			this.level.setBlock(this.ice, Blocks.PACKED_ICE.defaultBlockState(), 2);
			this.origin = new TransportCargo.Origin(new TransportLocation(this.level.dimension(), Vec3.atCenterOf(this.ice.above())), Optional.empty());
		}

		private TransportCargo add(TransportResource resource)
		{
			UUID id = new UUID(TransportLoad.SEED, this.identifier++);
			TransportCargo cargo = new TransportCargo(id, resource, this.origin, Optional.empty(), this.origin.position(), 0, false,
					List.of(), Optional.empty());
			this.data.shipments.put(id, new PeristalticData.Shipment(Optional.empty(), cargo, 4800));
			return cargo;
		}

		private InteractionContact contact(TransportCargo cargo, InteractionParticipant partner)
		{
			return new InteractionContact(cargo.id(), this.origin.position(), TransportReg.PERISTALTIC.get(), Vec3.ZERO,
					new InteractionContact.Environment(this.level.getGameTime(), false, false, 0, false),
					List.of(new InteractionParticipant.Cargo(cargo, new Vec3(1, 0, 0), 1), partner), VesselProfiles.Exchange.STANDARD);
		}

		private void tick(int step)
		{
			int tick = step % 16;
			List<InteractionContact> samples = new ArrayList<>();
			if (tick == 0)
			{
				this.wave++;
				this.water.clear();
				this.fuel.clear();
				for (int index = 0; index < COLD; index++)
					this.water.add(add(new StackResources.Fluid(new FluidStack(Fluids.WATER, 1000))).id());
			}
			for (UUID id : this.water)
				current(id).ifPresent(cargo -> samples.add(contact(cargo, new InteractionParticipant.BlockView(this.ice, Blocks.PACKED_ICE.defaultBlockState()))));
			if (tick == 0)
				for (int index = 0; index < PAIRS; index++)
				{
					TransportCargo coal = add(new StackResources.Item(new ItemStack(Items.COAL)));
					TransportCargo stick = add(new StackResources.Item(new ItemStack(Items.STICK)));
					this.fuel.add(coal.id());
					samples.add(contact(coal, new InteractionParticipant.Cargo(stick, new Vec3(-1, 0, 0), 1)));
				}
			this.committed = 0;
			this.engine.process(this.level, samples, this);
			long deferred = this.fuel.stream().filter(this.engine :: deferred).count();
			this.test.assertTrue(this.committed <= 64 && (tick != 0 || deferred == PAIRS - 64), "Lost deferred contact or exceeded commit budget");
			this.test.assertTrue(this.torches == (this.wave - 1) * PAIRS * 4 + Math.min(PAIRS, (tick + 1) * 64) * 4 &&
					this.frozen == (this.wave - (tick < 9 ? 1 : 0)) * COLD, "Incorrect conversion timing");
			if (tick == 5)
				reloadExposure();
			if (tick == 15)
				this.test.assertTrue(this.data.shipments.isEmpty() && this.engine.capacity() == 2048 && deferred == 0, "Unfinished wave");
			Database.LOGGER.info("LoadB step={} samples={} deferred={} searches={} commits={} remaining={} torches={} ice={}",
					step, samples.size(), deferred, 2048 - this.engine.capacity(), this.committed, this.data.resources(), this.torches, this.frozen);
		}

		private void reloadExposure()
		{
			RegistryAccess registry = this.level.registryAccess();
			this.data = PeristalticData.load(this.data.save(new CompoundTag(), registry), registry);
			this.engine = new InteractionEngine();
			verifyExposure(this.data);
			if (this.wave != 1)
				return;
			// Keep a single isolated mid-contact snapshot across GameTest server restarts.
			SavedData.Factory<PeristalticData> factory = new SavedData.Factory<>(PeristalticData :: new, PeristalticData :: load);
			PeristalticData saved = this.level.getDataStorage().computeIfAbsent(factory, "biomorphosis_gametest_freezing");
			this.test.assertTrue(saved.writable(), "Unreadable exposure checkpoint");
			if (!saved.shipments.isEmpty())
			{
				verifyExposure(saved);
				Database.LOGGER.info("LoadB restored {} interrupted exposures from the previous server run", saved.resources());
			}
			saved.shipments.clear();
			saved.shipments.putAll(this.data.shipments);
			saved.setDirty();
		}

		private void verifyExposure(PeristalticData snapshot)
		{
			this.test.assertTrue(snapshot.writable() && snapshot.resources() == COLD, "Incomplete contact snapshot");
			ResourceLocation freeze = Database.rl("thermal/freeze");
			for (UUID id : this.water)
			{
				TransportCargo cargo = snapshot.shipments.get(id).cargo();
				TransportCargo.Exposure sample = cargo.exposure(freeze).orElseThrow();
				this.test.assertTrue(cargo.resource() instanceof StackResources.Fluid fluid && fluid.stack().is(Fluids.WATER) &&
						fluid.amount() == 1000 && sample.stored() == 6 && cargo.sampleExposure(freeze, sample.tick(), 10, 0.25).isEmpty() &&
						cargo.sampleExposure(freeze, sample.tick() + 1, 10, 0.25).orElseThrow().stored() == 7,
						"Lost or duplicated exposure during reload");
			}
		}

		@Override
		public boolean valid(InteractionParticipant participant)
		{
			return participant instanceof InteractionParticipant.Cargo cargo ?
					this.data.shipments.containsKey(cargo.cargo().id()) : participant.present(this.level);
		}

		@Override
		public Optional<TransportCargo> current(UUID id)
		{
			return Optional.ofNullable(this.data.shipments.get(id)).map(PeristalticData.Shipment :: cargo);
		}

		@Override
		public void recordExposure(UUID id, TransportCargo.Exposure exposure)
		{
			this.data.shipments.computeIfPresent(id, (key, shipment) -> shipment.withCargo(shipment.cargo().withExposure(exposure)));
		}

		@Override
		public boolean commit(InteractionExecutionPlan plan)
		{
			this.test.assertTrue(plan.applyAction() && !plan.applyAction(), "Repeated reaction");
			if (plan.changes().size() == 2)
			{
				this.test.assertTrue(plan.products().size() == 1 && plan.products().getFirst().resource() instanceof StackResources.Item product &&
						product.stack().is(Items.TORCH) && product.amount() == 4 &&
						plan.changes().values().stream().allMatch(change -> change.remaining().isEmpty()), "Torch imbalance");
				this.torches += 4;
			}
			else
			{
				this.test.assertTrue(plan.changes().size() == 1 && plan.products().isEmpty() &&
						plan.changes().values().iterator().next().remaining().orElseThrow() instanceof StackResources.Item item &&
						item.stack().is(Items.ICE) && item.amount() == 1, "Ice imbalance");
				this.frozen++;
			}
			for (InteractionParticipant.Key key : plan.changes().keySet())
				this.test.assertTrue(this.data.shipments.remove(key.id()) != null, "Duplicate consumption");
			this.committed++;
			return true;
		}
	}

	@GameTest(template = "vessel")
	public static void deferredTorchContacts(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		TransportLocation at = new TransportLocation(level.dimension(), Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3))));
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty());
		List<InteractionContact> samples = new ArrayList<>();
		for (int i = 0; i < 257; i++)
		{
			TransportCargo coal = TransportCargo.create(new StackResources.Item(new ItemStack(Items.COAL)), origin, Optional.empty(), 0);
			TransportCargo stick = TransportCargo.create(new StackResources.Item(new ItemStack(Items.STICK)), origin, Optional.empty(), 0);
			samples.add(new InteractionContact(coal.id(), at, TransportReg.PERISTALTIC.get(), Vec3.ZERO,
					new InteractionContact.Environment(level.getGameTime(), false, false, 0, false),
					List.of(new InteractionParticipant.Cargo(coal, new Vec3(1, 0, 0), 1),
							new InteractionParticipant.Cargo(stick, new Vec3(-1, 0, 0), 1)), VesselProfiles.Exchange.STANDARD));
		}
		List<InteractionEngine.Pair> applied = new ArrayList<>();
		InteractionEngine.Host host = new InteractionEngine.Host()
		{
			@Override
			public boolean valid(InteractionParticipant participant)
			{
				return true;
			}

			@Override
			public boolean commit(InteractionExecutionPlan plan)
			{
				test.assertTrue(plan.changes().size() == 2 && plan.products().size() == 1 &&
						plan.products().getFirst().resource().amount() == 4, "Incomplete torch draft");
				test.assertTrue(plan.applyAction() && !plan.applyAction(), "Draft applied twice");
				InteractionEngine.Pair pair = new InteractionEngine.Pair(plan.roles().get("fuel").key().id(), plan.roles().get("handle").key().id());
				applied.add(pair);
				return true;
			}
		};
		InteractionEngine engine = new InteractionEngine();
		test.assertTrue(engine.process(level, samples, host).size() == 256 && applied.size() == 64 &&
				engine.deferred(samples.getLast().space()), "Sample or commit budget");
		for (int pass = 0; pass < 4; pass++)
			engine.process(level, List.of(), host);
		test.assertTrue(applied.size() == samples.size(), "Lost deferred reaction");
		engine.process(level, List.of(samples.getFirst()), host);
		test.assertTrue(applied.size() == samples.size(), "Observation gap restarted contact");

		InteractionContact first = samples.getFirst();
		List<InteractionParticipant> actors = new ArrayList<>();
		actors.add(first.participants().getFirst());
		for (int index = 1; index <= 5; index++)
			actors.add(samples.get(index).participants().getLast());
		InteractionContact crowded = new InteractionContact(UUID.randomUUID(), at, first.medium(), first.axis(),
				first.environment(), actors, first.exchange());
		test.assertTrue(engine.process(level, List.of(crowded), host).size() == 4 &&
				engine.process(level, List.of(), host).size() == 1, "Binding continuation");
		engine.process(level, List.of(crowded), host);
		engine.process(level, List.of(), host);
		test.assertTrue(applied.stream().distinct().count() == applied.size(), "Repeated starting reaction");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void opposingTorchCargo(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () ->
		{
			TransportLocation at = new TransportLocation(level.dimension(), vessel.path().position(3));
			TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty());
			UUID coal = network.enqueueFree(vessel.id(), 3, true, new StackResources.Item(new ItemStack(Items.COAL)), origin, 0).orElseThrow();
			UUID stick = network.enqueueFree(vessel.id(), 3.1, false, new StackResources.Item(new ItemStack(Items.STICK)), origin, 0).orElseThrow();
			TransportCargo cargo = network.cargo(coal).orElseThrow();
			InteractionParticipant.Cargo actor = new InteractionParticipant.Cargo(cargo, Vec3.ZERO, 1);
			InteractionContact contact = new InteractionContact(vessel.id(), at, TransportReg.PERISTALTIC.get(), Vec3.ZERO,
					new InteractionContact.Environment(level.getGameTime(), false, false, 0, false), List.of(actor), VesselProfiles.Exchange.STANDARD);
			InteractionExecutionPlan plan = InteractionEngine.mergePlan(level, contact, actor, actor);
			plan.act(() ->
			{
				throw new AssertionError("World action before capacity check");
			});
			VesselTopology.Edge edge = new VesselTopology.Edge(vessel, new VesselTopology.End(vessel.id(), false), new VesselTopology.End(vessel.id(), true));
			test.assertTrue(!network.commitReaction(edge, plan, Map.of(), Collections.nCopies(
					PeristalticData.MAX_SHIPMENTS, network.shipment(coal).orElseThrow())) && network.cargo(coal).orElseThrow() == cargo,
					"Overfull reaction changed cargo");
			test.runAfterDelay(3, () ->
			{
				test.assertTrue(network.cargo(coal).isEmpty() && network.cargo(stick).isEmpty() &&
						network.inLumen(vessel.id()).stream().flatMap(id -> network.cargo(id).stream()).
								anyMatch(product -> product.resource() instanceof StackResources.Item item &&
										item.stack().is(Items.TORCH) && item.amount() == 4), "Conflict displaced torch recipe");
				test.succeed();
			});
		});
	}

	/** Run longer than two lava damage intervals, including the small acid portions used by automatic transport. */
	@GameTest(template = "vessel")
	public static void safeFluidContacts(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		TransportLocation at = new TransportLocation(level.dimension(), Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3))));
		TransportCargo.Origin origin = new TransportCargo.Origin(at, Optional.empty());
		ArrayList<InteractionContact> samples = new ArrayList<InteractionContact>();
		for (FluidStack fluid : List.of(new FluidStack(Fluids.LAVA, 1000), new FluidStack(FluidReg.ACID.still(), 4),
				new FluidStack(FluidReg.ACID.still(), 1000), new FluidStack(FluidReg.BIOMASS.still(), 1000),
				new FluidStack(FluidReg.ADRENALINE.still(), 1000)))
		{
			TransportCargo cargo = TransportCargo.create(new StackResources.Fluid(fluid), origin, Optional.empty(), 0);
			InteractionParticipant.ObjectView vessel = new InteractionParticipant.ObjectView(UUID.randomUUID(), 1, VesselTypeReg.VESSEL.get(),
					Optional.of(VesselProfiles.DEFAULT), Set.of(), true);
			samples.add(new InteractionContact(vessel.id(), at, TransportReg.PERISTALTIC.get(), Vec3.ZERO,
					new InteractionContact.Environment(level.getGameTime(), false, false, 0, false),
					List.of(new InteractionParticipant.Cargo(cargo, Vec3.ZERO, 1), vessel), VesselProfiles.Exchange.STANDARD));
		}
		ArrayList<InteractionExecutionPlan.Impact> impacts = new ArrayList<InteractionExecutionPlan.Impact>();
		InteractionEngine.Host host = new InteractionEngine.Host()
		{
			@Override
			public boolean valid(InteractionParticipant participant)
			{
				return true;
			}

			@Override
			public boolean commit(InteractionExecutionPlan plan)
			{
				impacts.addAll(plan.impacts());
				return true;
			}
		};
		InteractionEngine engine = new InteractionEngine();
		long start = level.getGameTime();
		test.onEachTick(() ->
		{
			engine.process(level, samples, host);
			test.assertTrue(impacts.isEmpty(), "Transported fluid damaged vessel");
			if (level.getGameTime() - start >= 42)
				test.succeed();
		});
	}

	/** Synthetic edges isolate graph changes from surface placement and support checks. */
	@GameTest(template = "vessel")
	public static void connectivity(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		WorldObjectManager objects = WorldObjectManager.get(level);
		Traffic traffic = new Traffic(test);
		VesselTopology graph = new VesselTopology(level, traffic.queues);
		BlockPos start = test.absolutePos(new BlockPos(1, 2, 3));
		Vec3 center = Vec3.atCenterOf(start);
		VesselProfiles.Vessel tissue = VesselProfiles.vessel(level, VesselProfiles.DEFAULT).orElseThrow();
		VesselProfiles.Node node = VesselProfiles.node(level, VesselProfiles.DEFAULT).orElseThrow();
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		Attachments.Surface source = new Attachments.Surface(start, Direction.UP, new Vec3(0.5, 1, 0.5));
		Attachments.Surface target = new Attachments.Surface(start.east(8), Direction.UP, source.localPoint());
		objects.add(new TrophicNodeObject(a, a, center, source, VesselProfiles.DEFAULT, node, node.integrity(), 1)).orElseThrow();
		objects.add(new TrophicNodeObject(b, b, center.add(4, 0, 0), target, VesselProfiles.DEFAULT, node, node.integrity(), 1)).orElseThrow();
		VesselObject left = edge(tissue, center, source, new Attachments.Port(a, 0, 1, 0), 1);
		VesselObject right = edge(tissue, center, new Attachments.Port(b, 0, 1, 0), target, 1);
		VesselObject separate = edge(tissue, center, source, target, 1);
		objects.add(left).orElseThrow();
		objects.add(right).orElseThrow();
		objects.add(separate).orElseThrow();
		graph.update();
		VesselTopology.End from = new VesselTopology.End(left.id(), false);
		VesselTopology.End to = new VesselTopology.End(right.id(), true);
		VesselTopology.End other = new VesselTopology.End(separate.id(), false);
		VesselTopology.End end = new VesselTopology.End(separate.id(), true);
		graph.route(from, to);
		graph.route(other, end);
		graph.update();
		graph.route(other, end);
		VesselTopology.RouteProgress progress = graph.component(graph.edge(separate.id())).pending(other, end, Set.of());
		test.assertTrue(progress != null && progress.active(), "Missing pending route");
		graph.update();
		test.assertTrue(progress != null && !progress.active(), "Completed route kept shipment waiting");
		List<PeristalticMedium.Leg> isolated = graph.route(other, end).orElseThrow();
		test.assertTrue(graph.route(other, other).filter(List :: isEmpty).isPresent(), "Lost zero-length terminal route");
		test.assertTrue(graph.component(graph.edge(left.id())) != graph.component(graph.edge(right.id())), "Premature merge");
		traffic.add(left.id(), Optional.empty(), 512, -1);
		traffic.add(right.id(), Optional.empty(), 512, 1);
		test.assertTrue(traffic.tick(test).stream().filter(cargo -> cargo.priority() > 0).count() == 128, "Independent networks shared one queue");
		VesselObject bridge = edge(tissue, center, new Attachments.Port(a, 1, 1, 0), new Attachments.Port(b, 1, 1, 0), 2);
		VesselObject alternate = edge(tissue, center, new Attachments.Port(a, 2, 1, 0), new Attachments.Port(b, 2, 1, 0), 3);
		WorldObjectSnapshot initial = objects.add(bridge).orElseThrow();
		WorldObjectSnapshot extra = objects.add(alternate).orElseThrow();
		graph.update();
		test.assertTrue(graph.indexedComponent(left.id()) == null && graph.indexedComponent(right.id()) == null,
				"Unvisited vertices retained retired components");
		test.assertTrue(graph.route(other, end).orElseThrow() == isolated, "Unrelated cache discarded");
		graph.route(from, to);
		graph.update();
		graph.route(from, to);
		graph.update();
		test.assertTrue(graph.route(from, to).orElseThrow().get(1).vessel().equals(bridge.id()), "Shortest route missing");
		test.assertTrue(traffic.tick(test).stream().filter(cargo -> cargo.priority() > 0).count() >= 192, "Merged network kept separate queues");
		VesselObject longer = new VesselObject(bridge.id(), bridge.owner(), bridge.profile(), tissue,
				new VesselPath(List.of(center, center.add(5, 0, 0)), tissue.radius()), bridge.anchors(), List.of(), tissue.integrity(), 1, 2, Optional.empty(), bridge.wall());
		WorldObjectSnapshot updated = objects.replace(longer, initial.revision()).orElseThrow();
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
		test.assertTrue(traffic.tick(test).stream().filter(cargo -> cargo.priority() > 0).count() == 128, "Split network kept a shared queue");
		for (PeristalticData.Shipment shipment : List.copyOf(traffic.ledger.shipments.values()))
			traffic.remove(shipment.cargo());
		long chunk = ChunkPos.asLong(start);
		graph.chunkChanged(chunk, false);
		graph.update();
		test.assertTrue(graph.edge(left.id()) == null && objects.find(left.id()).isPresent(), "Unloaded vessel lost");
		graph.chunkChanged(chunk, true);
		graph.update();
		test.assertTrue(graph.edge(left.id()) != null, "Loaded edge not restored");
		for (UUID id : List.of(left.id(), right.id(), separate.id(), a, b))
			objects.remove(id, objects.find(id).orElseThrow().revision());
		test.succeed();
	}

	private static VesselObject edge(VesselProfiles.Vessel tissue, Vec3 center, SpatialAttachment start, SpatialAttachment end, double length)
	{
		return new VesselObject(UUID.randomUUID(), UUID.randomUUID(), VesselProfiles.DEFAULT, tissue,
				new VesselPath(List.of(center, center.add(length, 0, 0)), tissue.radius()), List.of(start, end),
				List.of(), tissue.integrity(), 1, 1, Optional.empty(), VesselWall.OPEN);
	}

	private static VesselObject poweredVessel(GameTestHelper test, BlockPos start)
	{
		return poweredVessel(test, start, 7);
	}

	private static VesselObject poweredVessel(GameTestHelper test, BlockPos start, int length)
	{
		ServerLevel level = test.getLevel();
		for (BlockPos pos : BlockPos.betweenClosed(start.offset(-1, 0, -3), start.offset(8, 0, 3)))
			level.setBlockAndUpdate(pos.immutable(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(start, BlockReg.NORPH.get().defaultBlockState());
		level.setBlockAndUpdate(start.above(), BlockReg.FLUID_TRANSMITTER.get().defaultBlockState().
				setValue(BioFluidTransmitterBlock.FACING, Direction.DOWN));
		List<Attachments.Surface> anchors = List.of(new Attachments.Surface(start.above(), Direction.EAST, new Vec3(15.0 / 16, 0.15, 0.5)),
				new Attachments.Surface(start.east(length), Direction.UP, new Vec3(0.5, 1, 0.5)));
		UUID id = UUID.randomUUID();
		VesselObject vessel = VesselConstruction.planVessel(level, id, UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		WorldObjectManager objects = WorldObjectManager.get(level);
		objects.add(vessel).orElseThrow();
		test.runAfterDelay(2, () -> PeristalticNetwork.get(level).powerAt(start.above()));
		return vessel;
	}

	@GameTest(template = "vessel")
	public static void shortVesselAdmission(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start, 2);
		BlockTransportEndpoint source = barrel(test, start.east(2));
		Container storage = (Container)level.getBlockEntity(start.east(2));
		for (int slot = 0; slot < 5; slot++)
			storage.setItem(slot, new ItemStack(Items.BEEF, 64));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(6, () ->
		{
			test.assertTrue(vessel.path().length() < 2, "Expected short vessel");
			ResourcePredicates.ItemMatch beef = new ResourcePredicates.ItemMatch(Items.BEEF.builtInRegistryHolder());
			UUID receptor = UUID.randomUUID();
			for (int batch = 0; batch < 4; batch++)
				test.assertTrue(network.send(receptor, source, Optional.empty(), beef, 64, 0, 10) == ReceptorStatus.SENT,
						"Short vessel refused a full stack");
			test.assertTrue(network.contents(vessel.id()).entries().getFirst().amount() == 256, "Portion was truncated");
			CompoundTag saved = PeristalticData.get(level).save(new CompoundTag(), level.registryAccess());
			PeristalticData loaded = PeristalticData.load(saved, level.registryAccess());
			test.assertTrue(!saved.contains("orders") && loaded.writable() && loaded.shipments.values().stream().
					filter(shipment -> shipment.receptor().filter(receptor :: equals).isPresent()).count() == 4,
					"Shipment ownership lost on reload");
			test.assertTrue(network.send(UUID.randomUUID(), source, Optional.empty(), beef, 64, 0, 10) == ReceptorStatus.POWER_LIMIT &&
					storage.countItem(Items.BEEF) == 64, "Overcommitted power or extracted rejected stack");
			test.assertTrue(Math.abs(network.powerAt(start.above()).orElseThrow().movement()) < 1e-8, "Admission charged movement twice");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void transmitterOrientation(GameTestHelper test)
	{
		BioFluidTransmitterBlock block = BlockReg.FLUID_TRANSMITTER.get();
		BlockPos pos = test.absolutePos(new BlockPos(2, 2, 4));
		for (Direction support : Direction.values())
			for (Direction front : Direction.values())
			{
				if (support.getAxis() == front.getAxis())
					continue;
				DirectionalPlaceContext context = new DirectionalPlaceContext(test.getLevel(), pos, front.getOpposite(), new ItemStack(block), support.getOpposite())
				{
					@Override
					public Vec3 getClickLocation()
					{
						return Vec3.atCenterOf(pos).relative(support, 0.5).relative(front, 0.4);
					}
				};
				BlockState state = block.getStateForPlacement(context);
				test.assertTrue(state.getValue(BioFluidTransmitterBlock.FACING) == support && BioFluidTransmitterBlock.front(state) == front,
						"Incorrect transmitter placement " + support + " / " + front);
				List<AABB> boxes = state.getShape(test.getLevel(), pos).toAabbs();
				Vec3 normal = Vec3.atLowerCornerOf(support.getNormal()).scale(0.47);
				Vec3 corner = new Vec3(0.05, 0.05, 0.05).with(support.getAxis(), 0.5);
				test.assertTrue(boxes.stream().anyMatch(box -> box.contains(corner.add(normal))) &&
						boxes.stream().noneMatch(box -> box.contains(corner.subtract(normal))),
						"Transmitter base faces away from " + support);
				Vec3 tip = new Vec3(0.5, 0.5, 0.5).subtract(normal);
				test.assertTrue(boxes.stream().anyMatch(box -> box.contains(tip.relative(front, -0.1))) &&
						boxes.stream().noneMatch(box -> box.contains(tip.relative(front, 0.1))),
						"Transmitter tip rotated away from " + front);
				for (Rotation rotation : Rotation.values())
					test.assertTrue(BioFluidTransmitterBlock.front(state.rotate(rotation)) == rotation.rotate(front),
							"Incorrect transmitter rotation " + rotation);
				for (Mirror mirror : Mirror.values())
					test.assertTrue(BioFluidTransmitterBlock.front(state.mirror(mirror)) == mirror.mirror(front),
							"Incorrect transmitter mirror " + mirror);
			}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void transmitterPower(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos first = test.absolutePos(new BlockPos(2, 2, 4));
		BlockPos second = first.east(7);
		BlockPos isolated = first.south(2);
		for (int offset = 1; offset < 7; offset++)
			level.setBlockAndUpdate(first.east(offset).below(), Blocks.STONE.defaultBlockState());
		for (BlockPos pos : List.of(first, second, isolated))
		{
			level.setBlockAndUpdate(pos.below(), BlockReg.NORPH.get().defaultBlockState());
			level.setBlockAndUpdate(pos, BlockReg.FLUID_TRANSMITTER.get().defaultBlockState().
					setValue(BioFluidTransmitterBlock.FACING, Direction.DOWN));
		}
		List<Attachments.Surface> anchors = List.of(new Attachments.Surface(first, Direction.EAST, new Vec3(15.0 / 16, 0.15, 0.5)),
				new Attachments.Surface(second, Direction.WEST, new Vec3(1.0 / 16, 0.15, 0.5)));
		VesselObject vessel = VesselConstruction.planVessel(level, UUID.randomUUID(), UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		WorldObjectManager.get(level).add(vessel).orElseThrow();
		PeristalticNetwork network = PeristalticNetwork.get(level);
		double unit = VesselProfiles.peristalsis(level).transmitterPower();
		test.runAfterDelay(4, () -> network.powerAt(first));
		test.runAfterDelay(7, () ->
		{
			PeristalticNetwork.PowerStatus idle = network.powerAt(first).orElseThrow();
			test.assertTrue(network.powerAt(second).orElseThrow().equals(idle) && idle.generated() == 2 * unit,
					"Transmitters disagree on total generation");
			test.assertTrue(network.powerAt(isolated).isEmpty(), "Unconnected transmitter shared a network");
			test.assertTrue(Math.abs(idle.load() - vessel.path().length() * vessel.tissue().maintenance()) < 1e-8, "Idle load");
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			network.enqueueFree(vessel.id(), 1, true, new StackResources.Item(Items.DIAMOND.getDefaultInstance()), origin, 0).orElseThrow();
		});
		test.runAfterDelay(11, () ->
		{
			PeristalticNetwork.PowerStatus busy = network.powerAt(first).orElseThrow();
			test.assertTrue(busy.movement() > 0 && network.powerAt(second).orElseThrow().equals(busy), "Missing shared transport load");
			test.assertTrue(Math.abs(busy.load() + busy.remaining() - 2 * unit) < 1e-8, "Power query changed budget");
			((BioFluidTransmitter)level.getBlockEntity(first)).setEnabled(false);
		});
		test.runAfterDelay(14, () ->
		{
			PeristalticNetwork.PowerStatus reduced = network.powerAt(first).orElseThrow();
			test.assertTrue(reduced.generated() == unit && network.powerAt(second).orElseThrow().equals(reduced), "Disabled generator counted");
			((BioFluidTransmitter)level.getBlockEntity(second)).setEnabled(false);
		});
		test.runAfterDelay(17, () ->
		{
			PeristalticNetwork.PowerStatus off = network.powerAt(second).orElseThrow();
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			test.assertTrue(network.enqueueFree(vessel.id(), 1, true, new StackResources.Item(Items.BEEF.getDefaultInstance()),
					origin, 0).isEmpty(), "Unpowered network admitted cargo");
			test.assertTrue(off.generated() == 0 && off.remaining() == 0 && off.load() > 0 && off.movement() == 0, "Unpowered upkeep missing");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void receptorModeSettings(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		GlobalPos pos = GlobalPos.of(level.dimension(), test.absolutePos(new BlockPos(3, 1, 4)));
		List<BlockTransportEndpoint> sources = List.of(BlockTransportEndpoint.items(pos, Direction.NORTH), BlockTransportEndpoint.items(pos, Direction.SOUTH));
		ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.empty(), Optional.empty(), List.of(),
				4, 20, 0, 0, ReceptorSettings.Direction.REVERSE, false, sources);
		ReceptorConfiguration servo = new ReceptorConfiguration(ReceptorTypes.SERVO.get(), settings);
		CompoundTag encoded = (CompoundTag)ReceptorConfiguration.CODEC.encodeStart(ops, servo).getOrThrow();
		test.assertTrue(!servo.mode().fields().contains(ReceptorMode.Field.DIRECTION) && !encoded.contains("direction"),
				"Servo retained direction");
		ReceptorConfiguration filter = new ReceptorConfiguration(ReceptorTypes.FILTER.get(), settings);
		Tag saved = ReceptorConfiguration.CODEC.encodeStart(ops, filter).getOrThrow();
		ReceptorSettings.Direction direction = ReceptorConfiguration.CODEC.parse(ops, saved).getOrThrow().settings().direction();
		test.assertTrue(filter.mode().fields().contains(ReceptorMode.Field.DIRECTION) &&
				!direction.allows(true) && direction.allows(false), "Filter direction lost");
		ReceptorConfiguration retriever = new ReceptorConfiguration(ReceptorTypes.RETRIEVER.get(), settings);
		Tag data = ReceptorConfiguration.CODEC.encodeStart(ops, retriever).getOrThrow();
		test.assertTrue(ReceptorConfiguration.CODEC.parse(ops, data).getOrThrow().settings().sources().equals(sources),
				"Retriever lost distinct source faces");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void sampleTagRules(GameTestHelper test)
	{
		List<ReceptorFilterRules.Rule> tags = ReceptorTool.sampleTags(Items.BIRCH_LOG.getDefaultInstance());
		ReceptorFilterRules.Rule logs = ReceptorFilterRules.Rule.parse(ReceptorFilterRules.Kind.TAG, "minecraft:logs").orElseThrow();
		ReceptorFilterRules.Rule birch = ReceptorFilterRules.Rule.parse(ReceptorFilterRules.Kind.TAG, "minecraft:birch_logs").orElseThrow();
		test.assertTrue(tags.containsAll(List.of(logs, birch)), "Missing log tags");
		ReceptorFilterRules any = new ReceptorFilterRules(List.of(logs, birch), false);
		ReceptorFilterRules all = new ReceptorFilterRules(List.of(logs, birch), true);
		StackResources.Item oak = new StackResources.Item(Items.OAK_LOG.getDefaultInstance());
		test.assertTrue(any.test(oak) && !all.test(oak), "Tag match mode ignored");
		test.assertTrue(all.test(new StackResources.Item(Items.BIRCH_WOOD.getDefaultInstance())), "Birch wood should match both tags");
		ReceptorFilterRules.Rule water = ReceptorFilterRules.Rule.parse(ReceptorFilterRules.Kind.TAG, "minecraft:water").orElseThrow();
		test.assertTrue(ReceptorTool.sampleTags(Items.WATER_BUCKET.getDefaultInstance()).contains(water), "Missing fluid tag");
		test.assertTrue(ReceptorTool.sampleTags(ItemStack.EMPTY).isEmpty(), "Empty sample supplied tags");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void removeOverlappingReceptor(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		SpatialAttachment.Frame base = vessel.along(3, 0).orElseThrow();
		double roll = Math.atan2(base.forward().cross(base.up()).z, base.up().z);
		ReceptorObject receptor = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 3, roll, vessel.geometryVersion()), base.rolled(roll),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.FILTER.get(), ReceptorSettings.DEFAULT));
		WorldObjectManager objects = WorldObjectManager.get(level);
		WorldObjectIndex index = new WorldObjectIndex();
		WorldObjectSnapshot parent = objects.find(vessel.id()).orElseThrow();
		index.put(parent);
		index.put(objects.add(receptor).orElseThrow());
		FakePlayer player = new FakePlayer(level, new GameProfile(vessel.owner(), "ReceptorTester"));
		Vec3 center = receptor.geometry().center();
		player.setYRot(0);
		player.setXRot(0);
		Vec3 eye = center.subtract(player.getViewVector(1).scale(2));
		player.moveTo(eye.x, eye.y - player.getEyeHeight() + ReceptorObject.RADIUS * 1.5, eye.z, 0, 0);
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> true).isEmpty(),
				"Closed receptor should not intercept the petal ray");
		ItemStack wrench = new ItemStack(ItemReg.WRENCH.get());
		player.setItemInHand(InteractionHand.OFF_HAND, wrench);
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> true).orElseThrow().snapshot().id().equals(receptor.id()),
				"Offhand manipulator missed an open petal");
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> true).orElseThrow().snapshot().id().equals(receptor.id()) &&
				receptor.geometry().radius() == ReceptorObject.RADIUS, "Petal selection changed physical geometry");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z, 0, 0);
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> snapshot.id().equals(receptor.id())).isPresent(),
				"Test ray must intersect the receptor " + player.getViewVector(1) + " " + player.getEyePosition(1) + " " + center);
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> true).orElseThrow().snapshot().equals(parent),
				"Test ray must hit the wall before the receptor");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemReg.WRENCH.get()));
		WorldObjectRaycast.Hit hit = WorldObjectRaycast.pick(index, player, 1, snapshot -> true).orElseThrow();
		test.assertTrue(hit.snapshot().id().equals(receptor.id()), "Manipulator selected the mounting vessel");
		WorldObject.ObjectContext context = new WorldObject.ObjectContext(objects, level, hit.snapshot().revision());
		receptor.interact(WorldObject.Action.DESTROY, new WorldObject.PlayerInteraction(context, player, hit.position()));
		test.assertTrue(objects.find(receptor.id()).isEmpty() && objects.find(vessel.id()).orElseThrow().equals(parent),
				"Removing a receptor changed its vessel");
		index.remove(receptor.id());
		test.assertTrue(WorldObjectRaycast.pick(index, player, 1, snapshot -> true).orElseThrow().snapshot().equals(parent),
				"Vessel should be selectable after removing the receptor");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void servoRoundRobin(GameTestHelper test)
	{
		servoExtraction(test, ReceptorSettings.Extraction.ROUND_ROBIN);
	}

	@GameTest(template = "vessel")
	public static void servoRandom(GameTestHelper test)
	{
		servoExtraction(test, ReceptorSettings.Extraction.RANDOM);
	}

	private static void servoExtraction(GameTestHelper test, ReceptorSettings.Extraction mode)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint source = barrel(test, start.east(7));
		Container storage = (Container)level.getBlockEntity(start.east(7));
		List<Item> items = List.of(Items.COAL, Items.DIAMOND, Items.DIAMOND, Items.STICK, Items.GOLD_INGOT, Items.IRON_INGOT);
		for (int i = 0; i < items.size(); i++)
			storage.setItem(i, new ItemStack(items.get(i), i == 4 ? 1 : 8));
		List<Optional<TransportResource>> samples = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND).stream().
				map(item -> Optional.<TransportResource>of(new StackResources.Item(item.getDefaultInstance()))).toList();
		ReceptorSettings settings = new ReceptorSettings(Optional.of(source), Optional.empty(), Optional.empty(), samples,
				ReceptorFilterRules.EMPTY, 1, 4, 0, 0, ReceptorSettings.Direction.FORWARD, false, List.of(), mode);
		List<TransportResource> variants = source.variants(level, settings.filterPredicate(), 1);
		test.assertTrue(variants.size() == 3 && storage.countItem(Items.DIAMOND) == 16, "Filtered variants duplicated or consumed");
		ReceptorConfiguration config = new ReceptorConfiguration(ReceptorTypes.SERVO.get(), settings);
		RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ReceptorConfiguration decoded = ReceptorConfiguration.CODEC.parse(ops, ReceptorConfiguration.CODEC.encodeStart(ops, config).getOrThrow()).getOrThrow();
		test.assertTrue(decoded.settings().extraction() == mode, "Lost extraction mode");
		ReceptorObject servo = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), decoded);
		test.runAfterDelay(5, () -> WorldObjectManager.get(level).add(servo).orElseThrow());
		test.onEachTick(() ->
		{
			int diamonds = 16 - storage.countItem(Items.DIAMOND);
			int gold = 1 - storage.countItem(Items.GOLD_INGOT);
			int iron = 8 - storage.countItem(Items.IRON_INGOT);
			int sent = diamonds + gold + iron;
			test.assertTrue(storage.countItem(Items.COAL) == 8 && storage.countItem(Items.STICK) == 8,
					"Servo bypassed its filter");
			if (mode == ReceptorSettings.Extraction.ROUND_ROBIN)
			{
				test.assertTrue(diamonds == (sent >= 4 ? 2 : sent >= 1 ? 1 : 0), "Expected diamond first and fourth");
				test.assertTrue(gold == (sent >= 2 ? 1 : 0), "Duplicate diamond stack received a second turn");
				test.assertTrue(iron == (sent >= 3 ? 1 : 0), "Skipped iron after gold ran out");
			}
			if (sent == 4)
				test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void receiverPages(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		WorldObjectManager objects = WorldObjectManager.get(level);
		VesselTopology graph = new VesselTopology(level);
		ReceptorPlanner planner = new ReceptorPlanner(level, graph, PeristalticNetwork.get(level), new PeristalticData());
		graph.update();
		VesselTopology.Edge edge = graph.edge(vessel.id());
		graph.component(edge);
		graph.update();
		long prefix = vessel.id().getMostSignificantBits();
		for (int i = 0; i < 65; i++)
		{
			ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.of(destination), Optional.empty(),
					List.of(), i == 12 ? 8 : 1, 20, 0, 0, ReceptorSettings.Direction.BOTH, false, List.of());
			ReceptorObject receiver = ReceptorObject.mount(new UUID(prefix, i), vessel.owner(),
					new Attachments.Along(vessel.id(), 1, 0, vessel.geometryVersion()), vessel.along(1, 0).orElseThrow(),
					vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.RETRIEVER.get(), settings));
			if (i < 13)
				objects.add(receiver).orElseThrow();
			planner.restrict(receiver, (world, resource, forward) -> true);
		}
		TransportLocation at = new TransportLocation(level.dimension(), vessel.path().position(1));
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(new ItemStack(Items.DIAMOND, 4)),
				new TransportCargo.Origin(at, Optional.empty()), Optional.empty(), 0);
		PeristalticMedium.Leg leg = new PeristalticMedium.Leg(vessel.id(), vessel.topologyVersion(), true);
		test.assertTrue(planner.passage(cargo, leg, vessel, 0, 2).pending(), "Exceeded passage budget");
		ReceptorPlanner.PassageCheck check = planner.passage(cargo, leg, vessel, 0, 2);
		test.assertTrue(!check.pending() && check.rejected().isEmpty(), "Allowed passage rejected after budget exhaustion");
		test.assertTrue(planner.claim(cargo, edge, leg, Set.of()).pending(), "Skipped candidate budget");
		planner.served(new UUID(prefix, 0));
		UUID last = new UUID(prefix, 12);
		test.assertTrue(planner.claim(cargo, edge, leg, Set.of()).target().orElseThrow().receptor().id().equals(last),
				"Service order change skipped the thirteenth receiver");
		planner.served(last);
		test.assertTrue(planner.claim(cargo, edge, leg, Set.of()).pending(), "Expected another page");
		TransportCargo smaller = cargo.revise(cargo.resource().withAmount(1), Optional.empty(), at, false, Optional.empty());
		test.assertTrue(!planner.claim(smaller, edge, leg, Set.of()).target().orElseThrow().receptor().id().equals(last),
				"Amount change continued an obsolete search");
		test.assertTrue(planner.claim(cargo, edge, leg, Set.of()).pending(), "Expected pending removal");
		PeristalticMedium.Leg reverse = new PeristalticMedium.Leg(vessel.id(), vessel.topologyVersion(), false);
		UUID collector = UUID.randomUUID();
		test.assertTrue(planner.product(collector, cargo, edge, reverse).pending(), "Missing product page");
		TransportCargo draft = TransportCargo.create(cargo.resource(), cargo.origin(), Optional.empty(), 0);
		test.assertTrue(planner.product(collector, draft, edge, reverse).pending(), "Missing deferred route");
		graph.update();
		test.assertTrue(!planner.product(collector, draft, edge, reverse).pending() &&
				!planner.product(collector, draft, edge, reverse).pending(), "Completed direction restarted during opposite search");
		planner.expireSearches(level.getGameTime() + 1200);
		test.assertTrue(!planner.product(collector, draft, edge, reverse).pending(), "Active search expired too early");
		planner.expireSearches(level.getGameTime() + 2400);
		test.assertTrue(planner.product(collector, draft, edge, reverse).pending(), "Abandoned product search retained its page");
		planner.finishProducts(collector);
		test.assertTrue(planner.product(collector, cargo, edge, reverse).pending(), "New product reused an exhausted search");
		planner.forget(collector);
		objects.remove(last, objects.find(last).orElseThrow().revision());
		ReceptorPlanner.ReceiverSearch result = planner.claim(cargo, edge, leg, Set.of());
		test.assertTrue(!result.pending() && result.target().isEmpty(), "Removed receiver remained eligible");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void temporaryReturns(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint source = barrel(test, start.east(7));
		Container storage = (Container)level.getBlockEntity(start.east(7));
		storage.setItem(0, new ItemStack(Items.DIAMOND));
		ReceptorSettings settings = new ReceptorSettings(Optional.of(source), Optional.empty(), Optional.empty(), List.of(),
				1, 2, 0, 0, ReceptorSettings.Direction.BOTH, false, List.of());
		ReceptorObject servo = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.SERVO.get(), settings));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () -> WorldObjectManager.get(level).add(servo).orElseThrow());
		double distance = vessel.path().length() - 1.2;
		ReceptorSettings directional = new ReceptorSettings(Optional.empty(), Optional.empty(), Optional.empty(), List.of(),
				4, 20, 0, 0, ReceptorSettings.Direction.FORWARD, false, List.of());
		ReceptorObject filter = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), distance, 0, vessel.geometryVersion()), vessel.along(distance, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.FILTER.get(), directional));
		WorldObjectManager objects = WorldObjectManager.get(level);
		test.startSequence().
				thenWaitUntil(() -> test.assertTrue(network.inLumen(vessel.id()).size() == 1, "Missing outbound shipment")).
				thenExecute(() -> objects.add(filter).orElseThrow()).
				thenExecuteAfter(17, () ->
				{
					test.assertTrue(storage.countItem(Items.DIAMOND) == 1 && network.inLumen(vessel.id()).isEmpty() &&
							!PeristalticData.get(level).pausedReceptors.contains(servo.id()), "Filter caused a permanent pause or immediate resend");
					objects.remove(filter.id(), objects.find(filter.id()).orElseThrow().revision());
				}).
				thenWaitUntil(() -> test.assertTrue(network.inLumen(vessel.id()).size() == 1, "No retry after filter removal")).
				thenExecute(() ->
				{
					UUID id = network.inLumen(vessel.id()).iterator().next();
					for (int slot = 0; slot < storage.getContainerSize(); slot++)
						storage.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
					PeristalticData.Shipment shipment = network.shipment(id).orElseThrow();
					network.beginReturn(shipment);
					network.beginReturn(shipment);
					test.runAfterDelay(18, () ->
					{
						TransportCargo held = network.shipment(id).orElseThrow().cargo();
						test.assertTrue(held.movement().isEmpty() && held.resource().amount() == 1 &&
								PeristalticData.get(level).pausedReceptors.contains(servo.id()) && network.inLumen(vessel.id()).isEmpty() &&
								network.inspect(servo, 1).active() == 0, "Refused return lost cargo or retained active indices");
						objects.remove(servo.id(), objects.find(servo.id()).orElseThrow().revision());
						test.succeed();
					});
				});
	}

	@GameTest(template = "vessel")
	public static void receptorDiagnostics(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint source = barrel(test, start.east(7));
		Container storage = (Container)level.getBlockEntity(start.east(7));
		StackResources.Item sample = new StackResources.Item(Items.DIAMOND.getDefaultInstance());
		ReceptorSettings settings = new ReceptorSettings(Optional.of(source), Optional.empty(), Optional.empty(), List.of(Optional.of(sample)),
				16, 2, 0, 0, ReceptorSettings.Direction.BOTH, false, List.of());
		ReceptorObject servo = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.SERVO.get(), settings));
		long revision = WorldObjectManager.get(level).add(servo).orElseThrow().revision();
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(8, () ->
		{
			S2CReceptorStatus report = network.inspect(servo, revision);
			test.assertTrue(report.status() == ReceptorStatus.EMPTY && report.amount() == 16 && report.limit() == 10,
					"Wrong empty servo diagnostics " + report);
			test.assertTrue(report.sources().equals(List.of(S2CReceptorStatus.Face.of(source))) && report.route().isEmpty(),
					"Idle servo should only mark the configured source");
			storage.setItem(0, new ItemStack(Items.COAL, 7));
		});
		test.runAfterDelay(13, () ->
		{
			test.assertTrue(network.inspect(servo, revision).status() == ReceptorStatus.NO_MATCH &&
					storage.countItem(Items.COAL) == 7, "Filter mismatch changed storage");
			storage.setItem(0, new ItemStack(Items.DIAMOND, 7));
		});
		test.runAfterDelay(17, () ->
		{
			S2CReceptorStatus report = network.inspect(servo, revision);
			test.assertTrue(report.active() == 1 && report.route().size() == 1 &&
					report.route().getFirst().vessel().equals(vessel.id()) && !report.route().getFirst().forward() &&
					report.route().getFirst().topologyVersion() == vessel.topologyVersion(), "Wrong active route " + report);
			RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
			try
			{
				S2CReceptorStatus.STREAM_CODEC.encode(buffer, report);
				test.assertTrue(report.equals(S2CReceptorStatus.STREAM_CODEC.decode(buffer)), "Receptor status changed on wire");
			}
			finally
			{
				buffer.release();
			}
			((BioFluidTransmitter)level.getBlockEntity(start.above())).setEnabled(false);
		});
		test.runAfterDelay(21, () ->
		{
			test.assertTrue(network.inspect(servo, revision).status() == ReceptorStatus.NO_POWER, "No power not reported");
			test.succeed();
		});
	}

	@GameTest(template = "vessel")
	public static void unlimitedRetriever(GameTestHelper test)
	{
		checkRetrieverStock(test, 0, 16);
	}

	@GameTest(template = "vessel")
	public static void limitedRetriever(GameTestHelper test)
	{
		checkRetrieverStock(test, 12, 12);
	}

	private static void checkRetrieverStock(GameTestHelper test, int target, int expected)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockPos end = start.east(7);
		level.setBlockAndUpdate(end, Blocks.BARREL.defaultBlockState());
		Container barrel = (Container)level.getBlockEntity(end);
		barrel.setItem(0, new ItemStack(Items.DIAMOND, 8));
		BlockTransportEndpoint endpoint = new BlockTransportEndpoint(GlobalPos.of(level.dimension(), end), Direction.UP, TransportReg.BLOCK_ITEM.get());
		ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.of(endpoint), Optional.empty(), List.of(),
				4, 20, 0, target, ReceptorSettings.Direction.BOTH, false, List.of());
		ReceptorObject receptor = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.RETRIEVER.get(), settings));
		WorldObjectManager.get(level).add(receptor).orElseThrow();
		test.runAfterDelay(5, () ->
		{
			PeristalticNetwork network = PeristalticNetwork.get(level);
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(3)), Optional.empty());
			StackResources.Item diamonds = new StackResources.Item(new ItemStack(Items.DIAMOND, 4));
			network.enqueueFree(vessel.id(), 3, true, diamonds, origin, 0).orElseThrow();
			network.enqueueFree(vessel.id(), 4, true, diamonds, origin, 0).orElseThrow();
			test.runAfterDelay(35, () ->
			{
				int stored = barrel.countItem(Items.DIAMOND);
				S2CReceptorStatus report = network.inspect(receptor, WorldObjectManager.get(level).find(receptor.id()).orElseThrow().revision());
				test.assertTrue(report.destination().equals(Optional.of(S2CReceptorStatus.Face.of(endpoint))) &&
						report.sources().isEmpty(), "Retriever must mark its destination and accept all sources");
				test.assertTrue(report.stored() == stored && report.target() == target && report.incoming() == 0 &&
						(target == 0 || report.status() == ReceptorStatus.STOCK), "Wrong stock report " + report);
				test.assertTrue(stored == expected, "Target " + target + " expected " + expected + " diamonds, got " + stored);
				test.succeed();
			});
		});
	}

	private static ItemEntity looseItem(GameTestHelper test, Vec3 position, ItemStack stack)
	{
		ItemEntity drop = new ItemEntity(test.getLevel(), position.x, position.y, position.z, stack);
		drop.setDeltaMovement(Vec3.ZERO);
		drop.setNoPickUpDelay();
		test.getLevel().addFreshEntity(drop);
		return drop;
	}

	private static void collectTo(GameTestHelper test, VesselObject vessel, BlockTransportEndpoint endpoint, int amount, TransportResource... samples)
	{
		ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.of(endpoint), Optional.empty(),
				Arrays.stream(samples).map(Optional :: of).toList(), amount, 20, 0, 0, ReceptorSettings.Direction.BOTH, false, List.of());
		ReceptorObject receptor = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.RETRIEVER.get(), settings));
		WorldObjectManager.get(test.getLevel()).add(receptor).orElseThrow();
	}

	private static BlockTransportEndpoint barrel(GameTestHelper test, BlockPos pos)
	{
		ServerLevel level = test.getLevel();
		level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
		return BlockTransportEndpoint.items(GlobalPos.of(level.dimension(), pos), Direction.UP);
	}

	@GameTest(template = "vessel")
	public static void pickupFollowsCollector(GameTestHelper test)
	{
		checkWallPickup(test, VesselWall.OPEN, true);
	}

	@GameTest(template = "vessel")
	public static void closedWallDelivery(GameTestHelper test)
	{
		checkWallPickup(test, VesselWall.CLOSED, false);
	}

	@GameTest(template = "vessel")
	public static void selectiveWallPickup(GameTestHelper test)
	{
		checkWallPickup(test, new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("items"))), true);
	}

	@GameTest(template = "vessel")
	public static void selectiveWallDeniesPickup(GameTestHelper test)
	{
		checkWallPickup(test, new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("heat"))), false);
	}

	private static void checkWallPickup(GameTestHelper test, VesselWall wall, boolean pickup)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		StackResources.Item slime = new StackResources.Item(Items.SLIME_BALL.getDefaultInstance());
		collectTo(test, vessel, destination, 1, slime);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			network.enqueueFree(vessel.id(), 1, true, slime, origin, 0).orElseThrow();
			WorldObjectManager objects = WorldObjectManager.get(level);
			WorldObjectSnapshot original = objects.find(vessel.id()).orElseThrow();
			FakePlayer owner = new FakePlayer(level, new GameProfile(vessel.owner(), "WallTester"));
			owner.setItemInHand(InteractionHand.MAIN_HAND, ItemReg.WRENCH.get().getDefaultInstance());
			Vec3 at = vessel.path().position(3);
			owner.moveTo(at.x, at.y + 1, at.z, 0, 90);
			S2CVesselWall view = new S2CVesselWall(level.dimension().location(), vessel.id(), original.revision(), 3,
					vessel.wall(), InteractionCatalog.get(level).wallGroups());
			C2SVesselWall edit = new C2SVesselWall(view.dimension(), view.id(), view.revision(), view.distance(), wall);
			FakePlayer stranger = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherPlayer"));
			stranger.moveTo(at.x, at.y + 1, at.z, 0, 90);
			stranger.setItemInHand(InteractionHand.MAIN_HAND, ItemReg.WRENCH.get().getDefaultInstance());
			test.assertTrue(!edit.apply(stranger), "Another player could configure the wall");
			VesselWall missing = new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("missing_wall_group")));
			test.assertTrue(!new C2SVesselWall(view.dimension(), view.id(), view.revision(), 3, missing).apply(owner),
					"Accepted an unknown wall group");
			RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
			try
			{
				S2CVesselWall.STREAM_CODEC.encode(buffer, view);
				test.assertTrue(view.equals(S2CVesselWall.STREAM_CODEC.decode(buffer)), "Wall view changed on wire");
				C2SVesselWall.STREAM_CODEC.encode(buffer, edit);
				test.assertTrue(C2SVesselWall.STREAM_CODEC.decode(buffer).apply(owner), "Owner could not set wall " + wall);
			}
			finally
			{
				buffer.release();
			}
			if (!wall.equals(VesselWall.OPEN))
				test.assertTrue(!edit.apply(owner), "Accepted a stale wall edit");
			VesselObject updated = (VesselObject)objects.find(vessel.id()).orElseThrow().object();
			test.assertTrue(updated.wall().equals(wall) && updated.geometryVersion() == vessel.geometryVersion() &&
					updated.topologyVersion() == vessel.topologyVersion(), "Wall changed connectivity or geometry");
			RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
			Codec<VesselObject> codec = VesselObject.CODEC.codec();
			Tag saved = codec.encodeStart(ops, updated).getOrThrow();
			test.assertTrue(codec.parse(ops, saved).getOrThrow().wall().equals(wall), "Vessel lost wall settings on reload");
			ItemEntity drop = looseItem(test, vessel.path().position(4), new ItemStack(Items.DIAMOND, 8));
			test.runAfterDelay(45, () ->
			{
				Container storage = (Container)level.getBlockEntity(start.east(7));
				test.assertTrue(drop.isAlive() != pickup && storage.countItem(Items.DIAMOND) == (pickup ? 8 : 0) &&
						storage.countItem(Items.SLIME_BALL) == 1, "Wrong pickup or delivery for " + wall);
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel", timeoutTicks = 180)
	public static void partialDeliveryReservations(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint source = barrel(test, start.east(7));
		BlockTransportEndpoint destination = barrel(test, start.south(3));
		BlockTransportEndpoint side = BlockTransportEndpoint.items(destination.block(), Direction.DOWN);
		VesselObject branch = addBranch(level, vessel, start);
		Container input = (Container)level.getBlockEntity(start.east(7));
		Container output = (Container)level.getBlockEntity(start.south(3));
		input.setItem(0, new ItemStack(Items.DIAMOND, 4));
		StackResources.Item diamonds = new StackResources.Item(new ItemStack(Items.DIAMOND, 4));
		ResourcePredicates.Sample sample = new ResourcePredicates.Sample(diamonds);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () -> network.route(source, destination, diamonds));
		test.runAfterDelay(8, () ->
		{
			test.assertTrue(network.send(UUID.randomUUID(), source, Optional.of(destination), sample, 4, 0, 1) == ReceptorStatus.SENT,
					"Could not dispatch reserved shipment");
			test.assertTrue(network.inbound(destination, sample, 8) == 4 && network.capacity(side, diamonds) == 0,
					"Missing or duplicate reservation across faces");
			for (int slot = 1; slot < output.getContainerSize(); slot++)
				output.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
			output.setItem(0, new ItemStack(Items.DIAMOND, 62));
		});
		test.succeedWhen(() ->
		{
			test.assertTrue(input.countItem(Items.DIAMOND) == 2 && output.countItem(Items.DIAMOND) == 64,
					"Expected only the rejected portion back");
			test.assertTrue(network.inbound(destination, sample, 8) == 0 && network.inLumen(vessel.id()).isEmpty() &&
					network.inLumen(branch.id()).isEmpty(), "Stale shipment after partial delivery");
			output.setItem(0, ItemStack.EMPTY);
			test.assertTrue(network.capacity(side, diamonds) == 4, "Other face remained reserved after return");
		});
	}

	@GameTest(template = "vessel")
	public static void directionalRouteCache(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint source = barrel(test, start.east(7));
		BlockTransportEndpoint destination = barrel(test, start.south(3));
		addBranch(level, vessel, start);
		WorldObjectManager objects = WorldObjectManager.get(level);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		StackResources.Item diamonds = new StackResources.Item(new ItemStack(Items.DIAMOND));
		ReceptorSettings settings = new ReceptorSettings(Optional.empty(), Optional.empty(), Optional.empty(), List.of(),
				4, 20, 0, 0, ReceptorSettings.Direction.FORWARD, false, List.of());
		ReceptorObject filter = ReceptorObject.mount(UUID.randomUUID(), vessel.owner(),
				new Attachments.Along(vessel.id(), 2, 0, vessel.geometryVersion()), vessel.along(2, 0).orElseThrow(),
				vessel.path().radius(), new ReceptorConfiguration(ReceptorTypes.FILTER.get(), settings));
		test.runAfterDelay(5, () -> network.route(source, destination, diamonds));
		test.runAfterDelay(8, () ->
		{
			test.assertTrue(network.route(source, destination, diamonds).isPresent(), "Initial route missing");
			objects.add(filter).orElseThrow();
			network.route(source, destination, diamonds);
			network.route(destination, source, diamonds);
		});
		test.runAfterDelay(12, () ->
		{
			test.assertTrue(network.route(source, destination, diamonds).isEmpty() &&
					network.route(destination, source, diamonds).isPresent(), "Filter reused the wrong direction");
			objects.remove(filter.id(), objects.find(filter.id()).orElseThrow().revision());
			test.assertTrue(network.route(source, destination, diamonds).isPresent(), "Unrestricted route invalidated");
			test.succeed();
		});
	}

	private static VesselObject addBranch(ServerLevel level, VesselObject vessel, BlockPos start)
	{
		List<Attachments.Surface> anchors = List.of(new Attachments.Surface(start.above(), Direction.SOUTH, new Vec3(0.5, 0.15, 15.0 / 16)),
				new Attachments.Surface(start.south(3), Direction.UP, new Vec3(0.5, 1, 0.5)));
		VesselObject branch = VesselConstruction.planVessel(level, UUID.randomUUID(), vessel.owner(), VesselProfiles.DEFAULT,
				anchors, pos -> true).orElseThrow();
		WorldObjectManager.get(level).add(branch).orElseThrow();
		return branch;
	}

	@GameTest(template = "vessel")
	public static void pickupPrefersRetriever(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		BlockTransportEndpoint other = barrel(test, start.south(3));
		VesselObject branch = addBranch(level, vessel, start);
		StackResources.Item slime = new StackResources.Item(Items.SLIME_BALL.getDefaultInstance());
		collectTo(test, vessel, destination, 1, slime);
		collectTo(test, branch, other, 64, new StackResources.Item(Items.DIAMOND.getDefaultInstance()));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			network.enqueueFree(vessel.id(), 1, true, slime, origin, 0).orElseThrow();
			looseItem(test, vessel.path().position(4), new ItemStack(Items.DIAMOND, 8));
			test.runAfterDelay(17, () ->
			{
				ResourcePredicates.Sample diamonds = new ResourcePredicates.Sample(new StackResources.Item(Items.DIAMOND.getDefaultInstance()));
				test.assertTrue(network.inbound(other, diamonds, 64) == 8 && network.inbound(destination, diamonds, 64) == 0,
						"Retriever did not take precedence over collector address");
				StackResources.Item sample = new StackResources.Item(Items.DIAMOND.getDefaultInstance());
				test.assertTrue(network.capacity(other, sample, 128) == 128, "Multiple barrel slots unavailable");
			});
			test.runAfterDelay(55, () ->
			{
				Container storage = (Container)level.getBlockEntity(start.south(3));
				test.assertTrue(storage.countItem(Items.DIAMOND) == 8, "Missing delivery to the branch");
				test.succeed();
			});
		});
	}

	private static BlockTransportEndpoint tank(GameTestHelper test, BlockPos pos)
	{
		ServerLevel level = test.getLevel();
		level.setBlockAndUpdate(pos.below(), BlockReg.NORPH.get().defaultBlockState());
		level.setBlockAndUpdate(pos, BlockReg.FLUID_STORAGE.get().defaultBlockState());
		return BlockTransportEndpoint.fluids(GlobalPos.of(level.dimension(), pos), Direction.UP);
	}

	@GameTest(template = "vessel")
	public static void fluidFollowsCollector(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint destination = tank(test, start.east(7));
		StackResources.Fluid biomass = new StackResources.Fluid(new FluidStack(FluidReg.BIOMASS.still(), 1));
		collectTo(test, vessel, destination, 1, biomass);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(5, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			network.enqueueFree(vessel.id(), 1, true, biomass, origin, 0).orElseThrow();
			BlockPos source = BlockPos.containing(vessel.path().position(4));
			level.setBlockAndUpdate(source, FluidReg.BIOMASS.still().get().defaultFluidState().createLegacyBlock());
			test.runAfterDelay(45, () ->
			{
				test.assertTrue(destination.stock(level, new ResourcePredicates.Sample(biomass), 2000, true) == 1001,
						"Collector and source fluid did not reach the same tank");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void pickupWithoutAddress(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		Vec3 position = vessel.path().position(3);
		BlockPos source = BlockPos.containing(position);
		level.setBlockAndUpdate(source, Blocks.WATER.defaultBlockState());
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), position), Optional.empty());
			ItemEntity drop = looseItem(test, position, new ItemStack(Items.DIAMOND));
			StackResources.Fluid biomass = new StackResources.Fluid(new FluidStack(FluidReg.BIOMASS.still(), 1));
			network.enqueueFree(vessel.id(), 3, true, biomass, origin, 0).orElseThrow();
			network.enqueueFree(vessel.id(), 2, true, new StackResources.Item(Items.SLIME_BALL.getDefaultInstance()), origin, 0).orElseThrow();
			test.runAfterDelay(9, () ->
			{
				test.assertTrue(drop.isAlive() && level.getFluidState(source).isSource(), "Unaddressed collection removed a resource");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void fluidCollector(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		BlockTransportEndpoint destination = tank(test, start.east(7));
		collectTo(test, vessel, destination, 1000, new StackResources.Fluid(new FluidStack(Fluids.WATER, 1)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		Vec3 position = vessel.path().position(3);
		BlockPos source = BlockPos.containing(position);
		BlockPos nextSource = source.east();
		level.setBlockAndUpdate(source, Blocks.WATER.defaultBlockState());
		level.setBlockAndUpdate(nextSource, Blocks.WATER.defaultBlockState());
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), position), Optional.empty());
			StackResources.Item slime = new StackResources.Item(Items.SLIME_BALL.getDefaultInstance());
			network.enqueueFree(vessel.id(), 3, true, slime, origin, 0).orElseThrow();
			test.runAfterDelay(12, () ->
			{
				test.assertTrue(level.getFluidState(source).isSource() && level.getFluidState(nextSource).isSource(), "Item collector drained a source");
				ItemEntity drop = looseItem(test, position, new ItemStack(Items.DIAMOND));
				StackResources.Fluid biomass = new StackResources.Fluid(new FluidStack(FluidReg.BIOMASS.still(), 1));
				UUID id = network.enqueueFree(vessel.id(), 3, true, biomass, origin, 0).orElseThrow();
				test.runAfterDelay(10, () ->
				{
					List<S2CVesselContents.Entry> entries = network.contents(vessel.id()).entries();
					test.assertTrue(!level.getFluidState(source).isSource() && !level.getFluidState(nextSource).isSource(),
							"Water sources were not collected");
					test.assertTrue(drop.isAlive(), "Fluid collector picked up a dropped item");
					test.assertTrue(entries.stream().anyMatch(entry -> entry.fluid() && entry.amount() == 2000),
							"Missing water shipment");
					test.assertTrue(network.cargo(id).orElseThrow().resource().amount() == 1, "Collection consumed biomass");
					test.succeed();
				});
			});
		});
	}

	@GameTest(template = "vessel")
	public static void slimePickup(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		collectTo(test, vessel, destination, 64, new StackResources.Item(Items.DIAMOND.getDefaultInstance()),
				new StackResources.Item(Items.IRON_INGOT.getDefaultInstance()));
		BioFluidTransmitter transmitter = (BioFluidTransmitter)level.getBlockEntity(start.above());
		test.runAfterDelay(4, () ->
		{
			Vec3 position = vessel.path().position(3);
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), position), Optional.empty());
			StackResources.Item slime = new StackResources.Item(Items.SLIME_BALL.getDefaultInstance());
			UUID id = network.enqueueFree(vessel.id(), 3, true, slime, origin, 0).orElseThrow();
			transmitter.setEnabled(false);
			ItemEntity drop = looseItem(test, position.add(0, 0, 0.7), new ItemStack(Items.DIAMOND, 3));
			ItemEntity second = looseItem(test, vessel.path().position(4.5), new ItemStack(Items.IRON_INGOT, 2));
			ItemEntity owned = looseItem(test, position, new ItemStack(Items.EMERALD));
			owned.setTarget(UUID.randomUUID());
			test.runAfterDelay(5, () ->
			{
				test.assertTrue(drop.isAlive(), "Stationary slime collected loot");
				transmitter.setEnabled(true);
				test.runAfterDelay(6, () ->
				{
					List<S2CVesselContents.Entry> entries = network.contents(vessel.id()).entries();
					test.assertTrue(!drop.isAlive() && !second.isAlive() && owned.isAlive(), "Only free loot should be collected");
					test.assertTrue(network.cargo(id).orElseThrow().resource().amount() == 1, "Collection consumed slime");
					test.assertTrue(entries.size() == 3 && entries.stream().anyMatch(entry -> entry.amount() == 2) &&
							entries.stream().anyMatch(entry -> entry.amount() == 3),
							"Expected the entire stack in transit");
					test.succeed();
				});
			});
		});
	}

	@GameTest(template = "vessel")
	public static void pickupNeedsPower(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		BlockTransportEndpoint destination = barrel(test, start.east(7));
		collectTo(test, vessel, destination, 64, new StackResources.Item(Items.DIAMOND.getDefaultInstance()));
		test.runAfterDelay(4, () ->
		{
			Vec3 position = vessel.path().position(3);
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), position), Optional.empty());
			ItemEntity drop = looseItem(test, position, new ItemStack(Items.DIAMOND, 64));
			StackResources.Item slime = new StackResources.Item(Items.SLIME_BALL.getDefaultInstance());
			StackResources.Item load = new StackResources.Item(new ItemStack(Items.COBBLESTONE, 64));
			for (int index = 0; index < 4; index++)
				network.enqueueFree(vessel.id(), 4, true, load, origin, 0).orElseThrow();
			network.enqueueFree(vessel.id(), 3, true, slime, origin, 0).orElseThrow();
			test.runAfterDelay(6, () ->
			{
				test.assertTrue(drop.isAlive() && drop.getItem().getCount() == 64, "Rejected pickup changed the drop");
				test.assertTrue(network.contents(vessel.id()).entries().stream().anyMatch(entry ->
						!entry.fluid() && entry.amount() == 1), "Rejected pickup consumed slime");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void pickupRequiresItemCollector(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(4, () ->
		{
			Vec3 position = vessel.path().position(3);
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), position), Optional.empty());
			ItemEntity drop = looseItem(test, position, new ItemStack(Items.DIAMOND));
			StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 250));
			StackResources.Fluid biomass = new StackResources.Fluid(new FluidStack(FluidReg.BIOMASS.still(), 4));
			network.enqueueFree(vessel.id(), 3, true, water, origin, 0).orElseThrow();
			network.enqueueFree(vessel.id(), 2, true, biomass, origin, 0).orElseThrow();
			test.runAfterDelay(9, () ->
			{
				test.assertTrue(drop.isAlive(), "Water or biomass collected loot");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void vesselContents(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		UUID id = vessel.id();
		test.runAfterDelay(4, () ->
		{
			test.assertTrue(network.contents(id).entries().isEmpty(), "New vessel must be empty");
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(1)), Optional.empty());
			StackResources.Item diamonds = new StackResources.Item(new ItemStack(Items.DIAMOND, 3));
			ItemStack named = Items.DIAMOND.getDefaultInstance();
			named.set(DataComponents.CUSTOM_NAME, Component.literal("Sample"));
			StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 125));
			network.enqueueFree(id, 1, true, diamonds, origin, 0).orElseThrow();
			UUID returning = network.enqueueFree(id, 2, true, diamonds.withAmount(4), origin, 0).orElseThrow();
			network.beginReturn(network.shipment(returning).orElseThrow());
			network.enqueueFree(id, 3, true, new StackResources.Item(named), origin, 0).orElseThrow();
			UUID freezing = network.enqueueFree(id, 4, true, water, origin, 0).orElseThrow();
			network.recordExposure(freezing, new TransportCargo.Exposure(Database.rl("thermal/freeze"), 3, level.getGameTime()));
			Vec3 point = vessel.path().position(3);
			BlockPos support = BlockPos.containing(point).below();
			Vec3 end = vessel.path().position(0);
			BlockPos lava = BlockPos.containing(point);
			level.setBlock(lava, Blocks.LAVA.defaultBlockState(), 2);
			test.assertTrue(network.contents(vessel, end).conditions().contains(S2CVesselContents.Condition.HEATED),
					"Empty vessel lost lava heat");
			level.setBlock(lava, Blocks.AIR.defaultBlockState(), 2);
			test.assertTrue(!network.contents(vessel, end).conditions().contains(S2CVesselContents.Condition.HEATED),
					"Removed lava still heats the vessel");
			level.setBlock(support, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
			test.assertTrue(network.contents(vessel, point).conditions().contains(S2CVesselContents.Condition.HEATED),
					"Missing heat at inspected segment");
			level.setBlock(support, Blocks.PACKED_ICE.defaultBlockState(), 2);
			network.stimulate(id, 1.5);
			S2CVesselContents contents = network.contents(vessel, point);
			test.assertTrue(contents.conditions().equals(List.of(S2CVesselContents.Condition.CHILLED, S2CVesselContents.Condition.STIMULATED)),
					"Wrong conditions after changing support");
			test.assertTrue(contents.entries().size() == 3 && contents.omittedShipments() == 0, "Mixed cargo grouped incorrectly");
			test.assertTrue(contents.entries().stream().anyMatch(entry -> entry.fluid() && entry.amount() == 125), "Fluid amount");
			test.assertTrue(contents.entries().stream().anyMatch(entry -> !entry.fluid() && entry.amount() == 7), "Missing returning items");
			test.assertTrue(contents.entries().stream().anyMatch(entry -> entry.name().getString().equals("Sample") &&
					entry.amount() == 1), "Custom name lost");
			test.assertTrue(network.contents(UUID.randomUUID()).entries().isEmpty(), "Cargo leaked into another vessel");
			RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
			try
			{
				S2CVesselContents.STREAM_CODEC.encode(buffer, contents);
				test.assertTrue(contents.equals(S2CVesselContents.STREAM_CODEC.decode(buffer)), "Vessel contents packet round trip");
			}
			finally
			{
				buffer.release();
			}
			for (Item item : List.of(Items.COAL, Items.APPLE, Items.CARROT, Items.STICK, Items.STRING, Items.BEEF))
				network.enqueueFree(id, 1, true, new StackResources.Item(item.getDefaultInstance()), origin, 0).orElseThrow();
			network.enqueueFree(id, 1, true, diamonds, origin, 0).orElseThrow();
			S2CVesselContents limited = network.contents(id);
			test.assertTrue(limited.entries().size() == S2CVesselContents.MAX_ENTRIES && limited.omittedShipments() == 1,
					"Unreported vessel contents overflow");
			test.assertTrue(limited.entries().stream().anyMatch(entry -> entry.amount() == 10), "Visible total truncated");
			test.succeed();
		});
	}

	@GameTest(template = "vessel", batch = "load_interactions")
	public static void coldAcrossBlocks(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		for (int x = 1; x <= 6; x++)
			level.setBlock(start.east(x), Blocks.PACKED_ICE.defaultBlockState(), 2);
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(2)),
					Optional.empty(), Optional.of(vessel.owner()));
			StackResources.Fluid water = new StackResources.Fluid(new FluidStack(Fluids.WATER, 1000));
			UUID id = network.enqueueFree(vessel.id(), 2, true, water, origin, 0).orElseThrow();
			test.runAfterDelay(7, () ->
			{
				TransportCargo cargo = network.cargo(id).orElseThrow();
				TransportCargo.Exposure cold = cargo.exposure(Database.rl("thermal/freeze")).orElseThrow();
				test.assertTrue(cold.stored() >= 6 && cold.stored() <= 8, "Wrong tick count across overlapping blocks " + cold);
				S2CVesselContents.Progress progress = network.contents(vessel.id()).entries().getFirst().progress().orElseThrow();
				test.assertTrue(progress.reaction().equals(cold.reaction()) && progress.percent() >= 55 && progress.percent() <= 80,
						"Unexpected inspection progress " + progress);
				test.assertTrue(cold.sample(cold.tick(), 10, 0.25) == cold, "Duplicate exposure in one tick");
				test.assertTrue(cold.sample(cold.tick() + 9, 10, 0.25).stored() == cold.stored() - 1, "Wrong idle decay");
				RegistryAccess registry = level.registryAccess();
				CompoundTag saved = PeristalticData.get(level).save(new CompoundTag(), registry);
				TransportCargo loaded = PeristalticData.load(saved, registry).shipments.get(id).cargo();
				test.assertTrue(loaded.exposures().equals(cargo.exposures()) && loaded.origin().equals(origin), "Lost treatment or owner");
			});
			test.runAfterDelay(14, () ->
			{
				TransportCargo cargo = network.cargo(id).orElseThrow();
				test.assertTrue(cargo.resource() instanceof StackResources.Item ice && ice.stack().is(Items.ICE) &&
						ice.amount() == 1 && cargo.exposures().isEmpty(), "Freezing did not convert and clear exposure");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void recoverOwnedCargo(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RecoveryTester"));
		FakePlayer other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherPlayer"));
		TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), Vec3.atCenterOf(pos)),
				Optional.empty(), Optional.of(owner.getUUID()));
		ItemStack named = new ItemStack(Items.DIAMOND, 5);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Recovered"));
		TransportCargo cargo = TransportCargo.create(new StackResources.Item(named), origin, Optional.empty(), 0);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		PeristalticData ledger = PeristalticData.get(level);
		ledger.shipments.put(cargo.id(), new PeristalticData.Shipment(Optional.empty(), cargo, 0));
		TransportCargo stranger = TransportCargo.create(cargo.resource(), new TransportCargo.Origin(origin.position(),
				Optional.empty(), Optional.of(other.getUUID())), Optional.empty(), 0);
		ledger.shipments.put(stranger.id(), new PeristalticData.Shipment(Optional.empty(), stranger, 0));
		SpleenInventory organ = induce(test, owner, pos);
		test.assertTrue(!network.storeInSpleen(organ.node().id(), 0, stranger), "Foreign owner bypassed collection checks");
		test.runAfterDelay(42, () ->
		{
			test.assertTrue(organ.occupied() == 1 && !organ.accessible(other) && network.cargo(stranger.id()).isPresent(),
					"Wrong owner or count in spleen");
			test.assertTrue(network.cargo(cargo.id()).isEmpty(), "Stored cargo also available to recovery commands");
			revert(organ, owner);
			test.assertTrue(organ.valid(), "Occupied spleen reverted");
			SpleenInventory handler = organ;
			test.assertTrue(handler.insertItem(1, named, false).getCount() == 5 && handler.extractItem(0, 2, true).getCount() == 2 &&
					handler.getStackInSlot(0).getCount() == 5, "Spleen accepted normal input or simulated a real extraction");
			owner.moveTo(pos.getX(), pos.getY() + 1, pos.getZ(), 0, 90);
			SpleenMenu menu = new SpleenMenu(1, owner.getInventory(), organ);
			test.assertTrue(menu.stillValid(owner) && !menu.stillValid(other) && ItemStack.matches(menu.getSlot(0).getItem(), named),
					"Wrong contents or permissions in spleen menu");
			menu.clicked(0, 1, ClickType.PICKUP, owner);
			test.assertTrue(ItemStack.matches(menu.getCarried(), named.copyWithCount(3)) &&
					handler.getStackInSlot(0).getCount() == 2, "Partial retrieval");
			RegistryAccess registry = level.registryAccess();
			PeristalticData loaded = PeristalticData.load(ledger.save(new CompoundTag(), registry), registry);
			test.assertTrue(loaded.spleens.get(organ.node().id(), 0).id().equals(cargo.id()) && !loaded.shipments.containsKey(cargo.id()) &&
					loaded.spleens.get(organ.node().id(), 0).resource().amount() == 2, "Spleen contents changed on reload");
			removeOrgan(organ);
			TransportCargo remainder = network.cargo(cargo.id()).orElseThrow();
			test.assertTrue(!menu.stillValid(owner) && remainder.resource().amount() == 2 && remainder.resource().sameVariant(cargo.resource()) &&
					handler.extractItem(0, 3, false).isEmpty(), "Broken organ lost or duplicated the remainder");
			ledger.shipments.remove(stranger.id());
			ledger.shipments.remove(cargo.id());
			test.succeed();
		});
	}

	@GameTest(template = "vessel", timeoutTicks = 300)
	public static void spleenOverflow(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		FakePlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OverflowTester"));
		TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), Vec3.atCenterOf(pos)),
				Optional.empty(), Optional.of(owner.getUUID()));
		SpleenInventory organ = induce(test, owner, pos);
		PeristalticData data = PeristalticData.get(level);
		ArrayList<UUID> ids = new ArrayList<UUID>();
		for (int i = 0; i <= CargoRecovery.SLOTS; i++)
		{
			TransportCargo cargo = TransportCargo.create(new StackResources.Item(Items.COAL.getDefaultInstance()), origin, Optional.empty(), 0);
			data.shipments.put(cargo.id(), new PeristalticData.Shipment(Optional.empty(), cargo, 0));
			ids.add(cargo.id());
		}
		test.runAfterDelay(205, () ->
		{
			test.assertTrue(organ.occupied() == CargoRecovery.SLOTS, "Spleen stopped at " + organ.occupied() +
					" slots, block " + level.getBlockState(pos) + ", pending " + ids.stream().filter(data.shipments :: containsKey).count());
			test.assertTrue(data.shipments.containsKey(ids.getLast()), "Full organ discarded overflow");
			organ.extractItem(0, 1, false);
			test.runAfterDelay(22, () ->
			{
				test.assertTrue(organ.occupied() == CargoRecovery.SLOTS && !data.shipments.containsKey(ids.getLast()),
						"Overflow was not retried");
				removeOrgan(organ);
				test.assertTrue(ids.stream().filter(data.shipments :: containsKey).count() == CargoRecovery.SLOTS, "Duplicate recovery");
				ids.forEach(data.shipments :: remove);
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel", batch = "load_interactions")
	public static void heatAcrossBlocks(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		for (int x = 2; x <= 6; x++)
			level.setBlock(start.east(x).above(), Blocks.LAVA.defaultBlockState(), 2);
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(2)), Optional.empty());
			test.assertTrue(network.contents(vessel, vessel.path().position(3)).conditions().contains(S2CVesselContents.Condition.HEATED),
					"Missing lava heat on submerged segment");
			test.assertTrue(network.contents(vessel, vessel.path().position(0)).conditions().contains(S2CVesselContents.Condition.HEATED),
					"Missing lava heat when inspecting exposed end");
			StackResources.Item raw = new StackResources.Item(new ItemStack(Items.BEEF, 3));
			UUID cargo = network.enqueueFree(vessel.id(), 2, true, raw, origin, 0).orElseThrow();
			test.runAfterDelay(8, () ->
			{
				PeristalticData.Shipment shipment = network.shipment(cargo).orElseThrow();
				PeristalticData.Heat heat = shipment.heat();
				test.assertTrue(heat.stored() >= 6 && heat.stored() <= 9 && shipment.cargo().resource().sameVariant(raw),
						"Expected partial heating without double counting, got " + heat);
				RegistryAccess registry = level.registryAccess();
				CompoundTag saved = PeristalticData.get(level).save(new CompoundTag(), registry);
				PeristalticData loaded = PeristalticData.load(saved, registry);
				test.assertTrue(loaded.shipments.get(cargo).heat().equals(heat), "Heat lost on reload");
			});
			test.runAfterDelay(16, () ->
			{
				PeristalticData.Shipment shipment = network.shipment(cargo).orElseThrow();
				StackResources.Item output = (StackResources.Item)shipment.cargo().resource();
				test.assertTrue(output.stack().is(Items.COOKED_BEEF) && output.amount() == 3, "Beef failed to cook across lava blocks");
				test.assertTrue(!shipment.cargo().returning() && shipment.cargo().movement().isPresent(), "Cooking interrupted transport");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void lavaFuel(GameTestHelper test)
	{
		checkInternalHeat(test, VesselWall.OPEN);
	}

	@GameTest(template = "vessel")
	public static void closedWallInternalHeat(GameTestHelper test)
	{
		checkInternalHeat(test, VesselWall.CLOSED);
	}

	private static void checkInternalHeat(GameTestHelper test, VesselWall wall)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(4, () ->
		{
			WorldObjectManager objects = WorldObjectManager.get(level);
			objects.replace(vessel.withWall(wall), objects.find(vessel.id()).orElseThrow().revision()).orElseThrow();
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(3)), Optional.empty());
			StackResources.Item raw = new StackResources.Item(new ItemStack(Items.PORKCHOP, 2));
			StackResources.Fluid lava = new StackResources.Fluid(new FluidStack(Fluids.LAVA, 250));
			UUID cargo = network.enqueueFree(vessel.id(), 3, true, raw, origin, 0).orElseThrow();
			UUID fuel = network.enqueueFree(vessel.id(), 3, false, lava, origin, 0).orElseThrow();
			test.runAfterDelay(3, () ->
			{
				StackResources.Item output = (StackResources.Item)network.cargo(cargo).orElseThrow().resource();
				test.assertTrue(output.stack().is(Items.COOKED_PORKCHOP) && output.amount() == 2, "Lava contact did not cook pork");
				test.assertTrue(network.cargo(fuel).orElseThrow().resource().amount() == 125, "Incorrect lava consumption");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void invalidFuelPair(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(3)), Optional.empty());
			StackResources.Item diamond = new StackResources.Item(Items.DIAMOND.getDefaultInstance());
			StackResources.Fluid lava = new StackResources.Fluid(new FluidStack(Fluids.LAVA, 250));
			UUID cargo = network.enqueueFree(vessel.id(), 3, true, diamond, origin, 0).orElseThrow();
			UUID fuel = network.enqueueFree(vessel.id(), 3, false, lava, origin, 1).orElseThrow();
			test.runAfterDelay(2, () ->
			{
				test.assertTrue(network.cargo(fuel).orElseThrow().resource().amount() == 250, "Lava consumed without recipe");
				test.assertTrue(network.cargo(cargo).orElseThrow().returning(), "Failed heating hid a collision");
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void magmaContact(GameTestHelper test)
	{
		checkMagma(test, VesselWall.OPEN, true);
	}

	@GameTest(template = "vessel")
	public static void selectiveHeating(GameTestHelper test)
	{
		checkMagma(test, new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("heat"))), true);
	}

	@GameTest(template = "vessel")
	public static void selectiveNoHeating(GameTestHelper test)
	{
		// Both groups sample blocks, so this exercises reaction matching, not just the spatial query.
		checkMagma(test, new VesselWall(VesselWall.Mode.SELECTIVE, Set.of(Database.rl("farming"))), false);
	}

	private static void checkMagma(GameTestHelper test, VesselWall wall, boolean heated)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		for (int x = 1; x <= 6; x++)
			level.setBlock(start.east(x), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
		test.runAfterDelay(4, () ->
		{
			WorldObjectManager objects = WorldObjectManager.get(level);
			objects.replace(vessel.withWall(wall), objects.find(vessel.id()).orElseThrow().revision()).orElseThrow();
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(2)), Optional.empty());
			StackResources.Item raw = new StackResources.Item(Items.BEEF.getDefaultInstance());
			UUID cargo = network.enqueueFree(vessel.id(), 2, true, raw, origin, 0).orElseThrow();
			test.runAfterDelay(12, () ->
			{
				PeristalticData.Heat heat = network.shipment(cargo).orElseThrow().heat();
				test.assertTrue(heated ? heat.stored() >= 2.75 && heat.stored() <= 3.25 : heat.stored() == 0,
						"Unexpected magma heat " + heat + " for " + wall);
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void litHeatSources(GameTestHelper test)
	{
		InteractionCatalog catalog = InteractionCatalog.get(test.getLevel());
		for (Block block : List.of(Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER))
		{
			boolean campfire = block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE;
			ResourceLocation id = Database.rl(campfire ? "thermal/campfire_heat" : "thermal/furnace");
			InteractionPredicate source = catalog.get(id).orElseThrow().participants().get(1).predicate().orElseThrow();
			BlockState lit = block.defaultBlockState().setValue(BlockStateProperties.LIT, true);
			test.assertTrue(source.test(new InteractionParticipant.BlockView(BlockPos.ZERO, lit)), "Missing heat from " + block);
			test.assertTrue(!source.test(new InteractionParticipant.BlockView(BlockPos.ZERO, lit.setValue(BlockStateProperties.LIT, false))),
					"Heat from unlit " + block);
		}
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void heatAccounting(GameTestHelper test)
	{
		PeristalticData.Heat heat = PeristalticData.Heat.COLD.expose(10, 0.25).expose(10, 1).expose(10, 0.75);
		test.assertTrue(heat.stored() == 1, "Multiple sources stacked in a tick");
		heat = heat.expose(11, 0.75).expose(12, 0.5);
		test.assertTrue(heat.stored() == 2.25, "Lost heat when changing sources");
		test.assertTrue(heat.expose(17, 0.25).stored() == 1.5, "Incorrect cooling over four idle ticks");
		test.assertTrue(heat.expose(100, 0.5).stored() == 0.5, "Cold cargo retained heat");
		test.succeed();
	}

	@GameTest(template = "vessel")
	public static void poweredReturn(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		VesselObject vessel = poweredVessel(test, start);
		UUID id = vessel.id();
		WorldObjectManager objects = WorldObjectManager.get(level);
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(0)), Optional.empty());
			UUID cargo = network.enqueueFree(id, 0, true, new StackResources.Item(Items.DIAMOND.getDefaultInstance()), origin, 0).orElseThrow();
			test.runAfterDelay(15, () ->
			{
				PeristalticData.Shipment shipment = network.shipment(cargo).orElseThrow();
				PeristalticMedium.State before = (PeristalticMedium.State)shipment.cargo().movement().orElseThrow();
				test.assertTrue(before.distance() > 1.5, "No powered movement");
				network.beginReturn(shipment);
				level.setBlockAndUpdate(start.east(5).above(), Blocks.STONE.defaultBlockState());
				test.runAfterDelay(5, () ->
				{
					TransportCargo moved = network.cargo(cargo).orElseThrow();
					PeristalticMedium.State after = (PeristalticMedium.State)moved.movement().orElseThrow();
					VesselObject repaired = (VesselObject)objects.find(id).orElseThrow().object();
					test.assertTrue(repaired.geometryVersion() == 2 && moved.returning(), "Return interrupted");
					RegistryAccess registry = level.registryAccess();
					CompoundTag saved = PeristalticData.get(level).save(new CompoundTag(), registry);
					PeristalticData loaded = PeristalticData.load(saved, registry);
					test.assertTrue(loaded.writable() && loaded.shipments.get(cargo).cargo().movement().equals(moved.movement()) &&
							loaded.shipments.get(cargo).cargo().returning(), "Saved movement lost");
					test.assertTrue(after.distance() < before.distance() && moved.position().position().
							distanceToSqr(repaired.path().position(after.distance())) < 1e-8, "Return position stale");
					test.succeed();
				});
			});
		});
	}

	@GameTest(template = "vessel")
	public static void passingShears(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		VesselObject vessel = poweredVessel(test, test.absolutePos(new BlockPos(2, 1, 4)));
		Vec3 at = vessel.path().position(3);
		Sheep sheep = new Sheep(EntityType.SHEEP, level);
		sheep.setNoAi(true);
		sheep.setPos(at.add(0, 0, 0.3));
		level.addFreshEntity(sheep);
		test.runAfterDelay(5, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), at), Optional.empty());
			StackResources.Item shears = new StackResources.Item(Items.SHEARS.getDefaultInstance());
			PeristalticNetwork.get(level).enqueueFree(vessel.id(), 3, true, shears, origin, 0).orElseThrow();
			test.runAfterDelay(6, () ->
			{
				List<ItemEntity> wool = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(2),
						item -> item.getItem().is(Items.WHITE_WOOL));
				test.assertTrue(sheep.isSheared() && !wool.isEmpty(), "Shearing produced no wool");
				for (ItemEntity drop : wool)
				{
					test.assertTrue(drop.position().distanceToSqr(at) < 0.01, "Wool missed the contact point");
					test.assertTrue(drop.getDeltaMovement().horizontalDistanceSqr() < 1e-8, "Shearing scattered wool");
				}
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void passingAxe(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos start = test.absolutePos(new BlockPos(2, 1, 4));
		for (BlockPos pos : BlockPos.betweenClosed(start.offset(-1, 0, -3), start.offset(8, 0, 3)))
			level.setBlockAndUpdate(pos.immutable(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(start, BlockReg.NORPH.get().defaultBlockState());
		level.setBlockAndUpdate(start.above(), BlockReg.FLUID_TRANSMITTER.get().defaultBlockState().
				setValue(BioFluidTransmitterBlock.FACING, Direction.DOWN));
		BlockPos tree = start.east(4).south().above();
		Vec3 nearby = Vec3.atCenterOf(tree.west());
		ItemEntity existing = looseItem(test, nearby, new ItemStack(Items.DIAMOND));
		existing.setNoGravity(true);
		level.setBlockAndUpdate(tree.below(), Blocks.DIRT.defaultBlockState());
		for (int i = 0; i < 3; i++)
			level.setBlockAndUpdate(tree.above(i), Blocks.OAK_LOG.defaultBlockState());
		for (Direction face : Direction.Plane.HORIZONTAL)
			level.setBlockAndUpdate(tree.above(2).relative(face), Blocks.OAK_LEAVES.defaultBlockState().
					setValue(BlockStateProperties.DISTANCE, 1));
		BlockPos top = tree.above(2);
		BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.DISTANCE, 2);
		level.setBlockAndUpdate(top.north(2), leaves);
		level.setBlockAndUpdate(top.south(2), leaves.setValue(BlockStateProperties.PERSISTENT, true));
		level.setBlockAndUpdate(top.east(4), Blocks.OAK_LOG.defaultBlockState());
		level.setBlockAndUpdate(top.east(3), leaves.setValue(BlockStateProperties.DISTANCE, 1));
		level.setBlockAndUpdate(top.east(2), leaves);
		List<Attachments.Surface> anchors = List.of(new Attachments.Surface(start.above(), Direction.EAST, new Vec3(15.0 / 16, 0.15, 0.5)),
				new Attachments.Surface(start.east(7), Direction.UP, new Vec3(0.5, 1, 0.5)));
		UUID id = UUID.randomUUID();
		VesselObject vessel = VesselConstruction.planVessel(level, id, UUID.randomUUID(), VesselProfiles.DEFAULT, anchors, pos -> true).orElseThrow();
		WorldObjectManager objects = WorldObjectManager.get(level);
		objects.add(vessel).orElseThrow();
		PeristalticNetwork network = PeristalticNetwork.get(level);
		test.runAfterDelay(2, () -> network.powerAt(start.above()));
		test.runAfterDelay(4, () ->
		{
			TransportCargo.Origin origin = new TransportCargo.Origin(new TransportLocation(level.dimension(), vessel.path().position(0)), Optional.empty());
			StackResources.Item axe = new StackResources.Item(Items.IRON_AXE.getDefaultInstance());
			UUID cargo = network.enqueueFree(id, 3.5, true, axe, origin, 0).orElseThrow();
			test.runAfterDelay(10, () ->
			{
				for (int i = 0; i < 3; i++)
					test.assertTrue(level.isEmptyBlock(tree.above(i)), "Trunk left standing");
				StackResources.Item item = (StackResources.Item)network.cargo(cargo).orElseThrow().resource();
				test.assertTrue(item.stack().getDamageValue() == 3, "Incorrect wear for three logs");
				for (Direction face : Direction.Plane.HORIZONTAL)
					test.assertTrue(level.isEmptyBlock(top.relative(face)), "Crown still attached");
				test.assertTrue(level.isEmptyBlock(top.north(2)), "Outer leaf left behind");
				test.assertTrue(level.getBlockState(top.south(2)).is(Blocks.OAK_LEAVES), "Persistent leaf removed");
				test.assertTrue(level.getBlockState(top.east(2)).is(Blocks.OAK_LEAVES) &&
						level.getBlockState(top.east(3)).is(Blocks.OAK_LEAVES), "Neighbouring crown damaged");
				test.assertTrue(level.getBlockState(tree.below()).is(Blocks.DIRT), "Soil removed");
				test.assertTrue(existing.position().distanceToSqr(nearby) < 1e-8, "Pre-existing drop moved");
				List<ItemEntity> loot = level.getEntitiesOfClass(ItemEntity.class, new AABB(tree.above()).inflate(4), entity -> entity != existing);
				int dropped = loot.stream().map(ItemEntity :: getItem).filter(stack -> stack.is(Items.OAK_LOG)).
						mapToInt(ItemStack :: getCount).sum();
				test.assertTrue(dropped == 3, "Unexpected log drops");
				Vec3 point = loot.getFirst().position();
				Vec3 contact = vessel.path().position(vessel.path().distanceAt(point));
				test.assertTrue(point.distanceToSqr(contact) < 0.02,
						"Loot did not land at the vessel");
				for (ItemEntity drop : loot)
				{
					test.assertTrue(drop.position().distanceToSqr(point) < 1e-6, "Tree drops scattered");
					test.assertTrue(drop.getDeltaMovement().horizontalDistanceSqr() < 1e-8, "Loot has horizontal velocity");
				}
				test.succeed();
			});
		});
	}

	@GameTest(template = "vessel")
	public static void inductionRoundTrip(GameTestHelper test)
	{
		ServerLevel level = test.getLevel();
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "InductionTester"));
		SpleenInventory organ = induce(test, player, pos);
		WorldObjectManager objects = WorldObjectManager.get(level);
		UUID id = organ.node().id();
		revert(organ, player);
		WorldObjectSnapshot snapshot = objects.find(id).orElseThrow();
		TrophicNodeObject node = (TrophicNodeObject)snapshot.object();
		test.assertTrue(!organ.valid() && node.induction().isEmpty() && player.getInventory().countItem(Items.CHEST) == 1,
				"Reverting an empty organ failed to return its chest");
		level.setBlock(pos, Blocks.STONE_SLAB.defaultBlockState().
				setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP), 2);
		player.getInventory().setItem(0, Items.CHEST.getDefaultInstance());
		node.interact(WorldObject.Action.USE, new WorldObject.PlayerInteraction(
				new WorldObject.ObjectContext(objects, level, snapshot.revision()), player, node.center()));
		test.assertTrue(objects.find(id).orElseThrow().revision() == snapshot.revision() && player.getMainHandItem().is(Items.CHEST),
				"Obstructed induction consumed the item or replaced the node");
		removeOrgan(organ);
		test.succeed();
	}

	private static void revert(SpleenInventory organ, FakePlayer owner)
	{
		WorldObjectManager objects = WorldObjectManager.get(organ.level());
		TrophicNodeObject node = organ.node();
		owner.getInventory().setItem(0, ItemReg.WRENCH.get().getDefaultInstance());
		node.interact(WorldObject.Action.EDIT, new WorldObject.PlayerInteraction(
				new WorldObject.ObjectContext(objects, organ.level(), objects.find(node.id()).orElseThrow().revision()), owner, node.center()));
	}

	public static SpleenInventory induce(GameTestHelper test, FakePlayer owner, BlockPos pos)
	{
		ServerLevel level = test.getLevel();
		level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
		Attachments.Surface surface = new Attachments.Surface(pos.below(), Direction.UP, new Vec3(0.5, 1, 0.5));
		TrophicNodeObject node = VesselConstruction.planNode(level, UUID.randomUUID(), owner.getUUID(), VesselProfiles.DEFAULT,
				surface, ignored -> true).orElseThrow();
		WorldObjectManager objects = WorldObjectManager.get(level);
		WorldObjectSnapshot initial = objects.add(node).orElseThrow();
		owner.getInventory().setItem(0, new ItemStack(Items.CHEST, 2));
		test.assertTrue(node.accepts(WorldObject.Action.USE, owner.getMainHandItem(), level.registryAccess()), "Missing induction rule");
		node.interact(WorldObject.Action.USE, new WorldObject.PlayerInteraction(
				new WorldObject.ObjectContext(objects, level, initial.revision()), owner, node.center()));
		TrophicNodeObject result = (TrophicNodeObject)objects.find(node.id()).orElseThrow().object();
		test.assertTrue(result.induction().isPresent() && owner.getMainHandItem().getCount() == 1 &&
				result.port(0, 0).equals(node.port(0, 0)), "Induction changed port or failed to consume chest");
		return new SpleenInventory(level, result);
	}

	public static void removeOrgan(SpleenInventory organ)
	{
		WorldObjectManager objects = WorldObjectManager.get(organ.level());
		UUID id = organ.node().id();
		objects.remove(id, objects.find(id).orElseThrow().revision());
	}
}
