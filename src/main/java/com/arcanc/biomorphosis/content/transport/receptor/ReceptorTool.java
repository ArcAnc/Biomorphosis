/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.item.ReceptorFilterItem;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorView;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.vessel.VesselConstruction;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.helper.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

public final class ReceptorTool
{
	public static final int KEEP_SAMPLE = -2;
	public static final int CLEAR_SAMPLE = -1;

	private ReceptorTool()
	{
	}

	public static void place(ServerPlayer player, VesselObject vessel, Vec3 hit)
	{
		if (!player.mayBuild())
			return;
		double distance = vessel.path().distanceAt(hit);
		SpatialAttachment.Frame frame = vessel.along(distance, 0).orElseThrow();
		Vec3 relative = hit.subtract(frame.position());
		Vec3 sideways = frame.forward().cross(frame.up());
		double roll = Math.atan2(relative.dot(sideways), relative.dot(frame.up()));
		Attachments.Along anchor = new Attachments.Along(vessel.id(), distance, roll, vessel.geometryVersion());
		ReceptorConfiguration config = new ReceptorConfiguration(ReceptorTypes.SERVO.get(), ReceptorSettings.DEFAULT);
		SpatialAttachment.Frame mounted = vessel.along(distance, roll).orElseThrow();
		ReceptorObject placed = ReceptorObject.mount(UUID.randomUUID(), player.getUUID(), anchor, mounted, vessel.path().radius(), config);
		ServerLevel level = player.serverLevel();
		if (!VesselConstruction.receptorFits(level, vessel, placed.geometry().center(), pos -> level.mayInteract(player, pos)))
		{
			player.displayClientMessage(Component.translatable(Database.GUI.Construction.BLOCKED), true);
			return;
		}
		WorldObjectManager.get(level).add(placed).ifPresentOrElse(snapshot -> open(player, placed, snapshot.revision()),
				() -> player.displayClientMessage(Component.translatable(Database.GUI.Construction.CAPACITY), true));
	}

	public static void open(ServerPlayer player, ReceptorObject object, long revision)
	{
		ServerLevel level = player.serverLevel();
		PeristalticNetwork.ReceptorNetwork network = PeristalticNetwork.get(level).receptorNetwork(object.id(), object.anchor().object());
		NetworkEngine.sendToPlayer(player, new S2CReceptorView(level.dimension().location(), object.id(), revision,
				object.configuration(), network.id(), network.powered(), network.paused(), network.endpoints()));
	}

	public static void edit(ServerPlayer player, ResourceLocation dimension, UUID id, long revision,
							ReceptorConfiguration proposed, int sampleSlot, boolean refresh)
	{
		ServerLevel level = player.serverLevel();
		if (!player.mayBuild() || player.isSpectator() || !player.isAlive() || !dimension.equals(level.dimension().location()))
			return;
		WorldObjectManager objects = WorldObjectManager.get(level);
		WorldObjectSnapshot snapshot = objects.find(id).orElse(null);
		if (snapshot == null || !(snapshot.object() instanceof ReceptorObject object) || !object.permitted(player) || !objects.isActive(id) ||
				!visible(player, object))
			return;
		if (refresh || snapshot.revision() != revision)
		{
			open(player, object, snapshot.revision());
			return;
		}

		ReceptorSettings old = object.configuration().settings();
		Optional<List<Optional<TransportResource>>> samples = resolveSamples(player.getInventory(), old, proposed.settings(), sampleSlot);
		if (samples.isEmpty())
		{
			player.displayClientMessage(Component.translatable(Database.GUI.Receptors.INVALID), true);
			return;
		}
		ReceptorFilterRules rules = sampleSlot == KEEP_SAMPLE ? old.rules() : sampleSlot == CLEAR_SAMPLE ? ReceptorFilterRules.EMPTY :
				ReceptorFilterItem.rules(player.getInventory().getItem(sampleSlot));
		if (sampleSlot >= 0 && !rules.equals(proposed.settings().rules()))
		{
			player.displayClientMessage(Component.translatable(Database.GUI.Receptors.INVALID), true);
			return;
		}
		ReceptorSettings options = proposed.settings().withFilter(sampleSlot == KEEP_SAMPLE ? old.predicate() : Optional.empty(), samples.get(), rules);

		PeristalticNetwork network = PeristalticNetwork.get(level);
		List<BlockTransportEndpoint> oldEndpoints = endpoints(old).toList();
		if (endpoints(options).anyMatch(endpoint -> !oldEndpoints.contains(endpoint) &&
				(!network.inReceptorNetwork(object.anchor().object(), endpoint) || !endpoint.available(level) ||
						!level.mayInteract(player, endpoint.block().pos()))))
		{
			player.displayClientMessage(Component.translatable(Database.GUI.Receptors.INVALID), true);
			return;
		}
		ReceptorObject updated = object.configured(new ReceptorConfiguration(proposed.mode(), options));
		objects.replace(updated, revision).ifPresent(current -> open(player, updated, current.revision()));
	}

	private static Stream<BlockTransportEndpoint> endpoints(ReceptorSettings options)
	{
		return Stream.concat(Stream.concat(options.source().stream(), options.recipient().stream()), options.sources().stream());
	}

	private static boolean visible(ServerPlayer player, ReceptorObject object)
	{
		Vec3 eye = player.getEyePosition();
		Vec3 point = object.interactionPoint();
		double reach = Math.min(16, player.blockInteractionRange()) + ReceptorObject.RADIUS;
		if (eye.distanceToSqr(point) > reach * reach ||
				!player.serverLevel().mayInteract(player, BlockPos.containing(point)))
			return false;
		ClipContext ray = new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
		return LoadedBlockShapes.clip(player.serverLevel(), ray).filter(hit -> hit.getType() == HitResult.Type.MISS).isPresent();
	}

	private static Optional<List<Optional<TransportResource>>> resolveSamples(Inventory inventory, ReceptorSettings old,
																 ReceptorSettings proposed, int slot)
	{
		if (slot == KEEP_SAMPLE)
			return Optional.of(old.samples());
		if (slot == CLEAR_SAMPLE)
			return Optional.of(List.of());
		if (slot < 0 || slot >= Inventory.INVENTORY_SIZE || inventory.getItem(slot).isEmpty())
			return Optional.empty();
		List<Optional<TransportResource>> samples = readSamples(inventory.getItem(slot));
		if (proposed.samples().size() != samples.size())
			return Optional.empty();
		for (int index = 0; index < samples.size(); index++)
		{
			TransportResource actual = samples.get(index).orElse(null);
			TransportResource expected = proposed.sample(index).orElse(null);
			if (actual == null ? expected != null : expected == null || expected.type() != actual.type() || !expected.sameVariant(actual))
				return Optional.empty();
		}
		return Optional.of(samples);
	}

	public static List<Optional<TransportResource>> readSamples(ItemStack stack)
	{
		if (stack.is(Registration.ItemReg.RECEPTOR_FILTER))
			return ReceptorFilterItem.samples(stack).stream().limit(ReceptorSettings.MAX_SAMPLES).map(ReceptorTool :: sample).toList();
		Optional<TransportResource> sample = sample(stack);
		return sample.isPresent() ? List.of(sample) : List.of();
	}

	public static List<ReceptorFilterRules.Rule> sampleTags(ItemStack stack)
	{
		TransportResource resource = sample(stack).orElse(null);
		Stream<ResourceLocation> tags;
		if (resource instanceof StackResources.Fluid fluid)
			tags = fluid.stack().getFluid().builtInRegistryHolder().tags().map(tag -> tag.location());
		else if (resource instanceof StackResources.Item)
			tags = stack.getTags().map(tag -> tag.location());
		else
			return List.of();
		return tags.sorted().map(id -> new ReceptorFilterRules.Rule(ReceptorFilterRules.Kind.TAG, id)).toList();
	}

	private static Optional<TransportResource> sample(ItemStack stack)
	{
		if (stack.isEmpty())
			return Optional.empty();
		IFluidHandlerItem handler = FluidHelper.getFluidHandler(stack.copy()).orElse(null);
		if (handler != null)
			for (int i = 0; i < handler.getTanks(); i++)
			{
				FluidStack fluid = handler.getFluidInTank(i);
				if (!fluid.isEmpty())
					return Optional.of(new StackResources.Fluid(fluid.copyWithAmount(1)));
			}
		return Optional.of(new StackResources.Item(stack.copyWithCount(1)));
	}
}
