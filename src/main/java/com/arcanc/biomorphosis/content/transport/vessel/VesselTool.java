/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CTransportSourceChoice;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselPreview;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

public final class VesselTool
{
	private static final int SEARCH_COOLDOWN = 8;
	private static final double COVER_DEPTH = 0.125;

	private VesselTool()
	{
	}

	public static boolean isWrench(ItemStack stack)
	{
		return stack.is(Registration.ItemReg.WRENCH.get());
	}

	public static Mode mode(ItemStack stack)
	{
		return stack.getOrDefault(Registration.DataComponentsReg.VESSEL_TOOL_MODE, Mode.NORMAL);
	}

	public static void use(ServerPlayer player, UseOnContext context)
	{
		Mode mode = mode(player.getMainHandItem());
		if (mode == Mode.NORMAL || mode == Mode.RECEPTOR || !canBuild(player))
			return;

		Vec3 eye = player.getEyePosition();
		Vec3 direction = player.calculateViewVector(player.getXRot(), player.getYRot());
		Vec3 end = eye.add(direction.scale(Math.min(16, player.blockInteractionRange())));
		Optional<BlockHitResult> hit = LoadedBlockShapes.clip(player.serverLevel(),
				new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).
				filter(target -> target.getType() == HitResult.Type.BLOCK && target.getBlockPos().equals(context.getClickedPos()) &&
						target.getDirection() == context.getClickedFace());

		if (hit.isEmpty())
		{
			message(player, Database.GUI.Construction.INVALID_SURFACE);
			return;
		}

		BlockHitResult target = hit.get();
		ServerLevel level = player.serverLevel();
		boolean transport = mode == Mode.TRANSPORT;
		var attachment = surface(level, target, !transport);
		if (!level.mayInteract(player, target.getBlockPos()) || attachment.isEmpty() ||
				!level.mayInteract(player, attachment.get().block()))
		{
			message(player, Database.GUI.Construction.INVALID_SURFACE);
			return;
		}
		if (transport)
			selectTerminal(player, attachment.get());
		else
			select(player, mode, attachment.get(), mode == Mode.NODE || player.isShiftKeyDown());
	}

	private static Optional<Attachments.Surface> surface(ServerLevel level, BlockHitResult hit, boolean allowCover)
	{
		Attachments.Surface surface = surfaceAt(hit);
		if (surface.frame(level).isPresent())
			return Optional.of(surface);
		if (!allowCover)
			return Optional.empty();

		Direction backing = hit.getDirection().getOpposite();
		var cover = LoadedBlockShapes.state(level, hit.getBlockPos());
		if (cover.isEmpty() || !(cover.get().getBlock() instanceof MultifaceBlock) ||
				!MultifaceBlock.hasFace(cover.get(), backing) || !cover.get().getCollisionShape(level, hit.getBlockPos()).isEmpty())
			return Optional.empty();

		BlockPos support = hit.getBlockPos().relative(backing);
		Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(COVER_DEPTH);
		Vec3 point = hit.getLocation();
		return LoadedBlockShapes.collision(level, support).
				map(shape -> shape.clip(point.add(normal), point.subtract(normal), support)).
				filter(backingHit -> backingHit.getDirection() == hit.getDirection()).
				map(VesselTool :: surfaceAt);
	}

	private static Attachments.Surface surfaceAt(BlockHitResult hit)
	{
		BlockPos block = hit.getBlockPos();
		return new Attachments.Surface(block, hit.getDirection(), hit.getLocation().subtract(Vec3.atLowerCornerOf(block)));
	}

	private static void selectTerminal(ServerPlayer player, Attachments.Surface surface)
	{
		var level = player.serverLevel();
		var block = GlobalPos.of(level.dimension(), surface.block());
		var network = PeristalticNetwork.get(level);
		var draft = draft(player, Mode.TRANSPORT);
		var source = draft.transportSource;
		boolean fluid = source != null && source.adapter() == TransportRegistries.BLOCK_FLUID.get();
		var endpoint = endpoint(block, surface.face(), fluid);
		if (source == null || source.sameFace(endpoint))
		{
			selectSource(player, surface, draft, network);
			return;
		}

		if (!network.canConnect(endpoint))
			endpoint = endpoint(block, surface.face(), !fluid);
		if (!network.canConnect(endpoint))
		{
			message(player, Database.GUI.Peristalsis.INVALID_TERMINAL);
			return;
		}
		if (!level.mayInteract(player, source.block().pos()))
		{
			draft.transportSource = null;
			message(player, Database.GUI.Peristalsis.CONFIGURE_FAILED);
			return;
		}
		if (player.isShiftKeyDown())
		{
			if (network.removeOrder(player.getUUID(), source, endpoint))
			{
				draft.transportSource = null;
				message(player, Database.GUI.Peristalsis.ORDER_REMOVED);
			}
			else
				message(player, Database.GUI.Peristalsis.CONFIGURE_FAILED);
			return;
		}
		var id = network.configure(player.getUUID(), source, endpoint, ResourcePredicates.Any.INSTANCE, fluid ? 250 : 4, 20, 0);
		if (id.isPresent())
		{
			draft.transportSource = null;
			message(player, Database.GUI.Peristalsis.CONFIGURED, id.get().toString());
		}
		else
			message(player, Database.GUI.Peristalsis.CONFIGURE_FAILED);
	}

	private static void selectSource(ServerPlayer player, Attachments.Surface surface, Draft draft, PeristalticNetwork network)
	{
		draft.transportSource = null;
		draft.pendingSource = null;
		var level = player.serverLevel();
		var block = GlobalPos.of(level.dimension(), surface.block());
		var items = BlockTransportEndpoint.items(block, surface.face());
		var fluids = BlockTransportEndpoint.fluids(block, surface.face());
		boolean hasItems = network.canConnect(items);
		boolean hasFluids = network.canConnect(fluids);
		if (hasItems && hasFluids)
		{
			draft.pendingSource = surface;
			NetworkEngine.sendToPlayer(player, new S2CTransportSourceChoice(block, surface.face()));
		}
		else if (hasItems || hasFluids)
			setSource(player, draft, hasItems ? items : fluids);
		else
			message(player, Database.GUI.Peristalsis.INVALID_TERMINAL);
	}

	public static void chooseTransportSource(ServerPlayer player, GlobalPos source, Direction face, boolean fluid)
	{
		if (!canBuild(player) || mode(player.getMainHandItem()) != Mode.TRANSPORT)
			return;
		var level = player.serverLevel();
		var draft = draft(player, Mode.TRANSPORT);
		var pending = draft.pendingSource;
		if (pending == null || !level.dimension().equals(source.dimension()) ||
				!pending.block().equals(source.pos()) || pending.face() != face)
			return;
		draft.pendingSource = null;

		double reach = Math.min(16, player.blockInteractionRange()) + 0.3;
		var endpoint = endpoint(source, face, fluid);
		if (!level.mayInteract(player, pending.block()) || pending.frame(level).filter(frame ->
				player.getEyePosition().distanceToSqr(frame.position()) <= reach * reach).isEmpty() ||
				!PeristalticNetwork.get(level).canConnect(endpoint))
		{
			message(player, Database.GUI.Peristalsis.INVALID_TERMINAL);
			return;
		}
		setSource(player, draft, endpoint);
	}

	private static BlockTransportEndpoint endpoint(GlobalPos block, Direction side, boolean fluid)
	{
		return fluid ? BlockTransportEndpoint.fluids(block, side) : BlockTransportEndpoint.items(block, side);
	}

	private static void setSource(ServerPlayer player, Draft draft, BlockTransportEndpoint endpoint)
	{
		draft.transportSource = endpoint;
		boolean fluid = endpoint.adapter() == TransportRegistries.BLOCK_FLUID.get();
		message(player, Database.GUI.Peristalsis.SOURCE_SELECTED,
				Component.translatable(fluid ? Database.GUI.Receptors.FLUID : Database.GUI.Receptors.ITEM));
	}

	static void selectPort(ServerPlayer player, TrophicNodeObject node, int port, boolean finish)
	{
		if (!canBuild(player) || mode(player.getMainHandItem()) != Mode.VESSEL)
			return;
		Draft draft = draft(player, Mode.VESSEL);
		if (!draft.waypoints.isEmpty() && !finish)
		{
			message(player, Database.GUI.Construction.PORT_ENDPOINT);
			return;
		}
		if (!node.connections(WorldObjectManager.get(player.serverLevel()), port).isEmpty())
		{
			message(player, Database.GUI.Construction.PORT_BUSY);
			return;
		}
		select(player, Mode.VESSEL, new Attachments.Port(node.id(), port, node.geometryVersion(), 0), finish);
	}

	static void selectSplice(ServerPlayer player, VesselObject vessel, long revision, Vec3 hit)
	{
		if (!canBuild(player) || mode(player.getMainHandItem()) != Mode.NODE ||
				!player.hasPermissions(2) && !player.getUUID().equals(vessel.owner()))
			return;
		if (!storageAvailable(player))
			return;
		var draft = draft(player, Mode.NODE);
		if (!allowSearch(player, draft))
			return;
		draft.request = List.of();
		draft.splice = new SpliceRequest(vessel.id(), revision, vessel.path().distanceAt(hit), UUID.randomUUID(), UUID.randomUUID());
		draft.preview = null;
		var plan = planSplice(player, draft.splice);
		if (plan.isEmpty())
		{
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.SPLICE_BLOCKED);
			return;
		}
		draft.preview = preview(plan.get().splice().node());
		draft.nextConfirmation = Long.MIN_VALUE;
		send(player, draft.preview);
		message(player, Database.GUI.Construction.PREVIEW);
	}

	private static Optional<SplicePlan> planSplice(ServerPlayer player, SpliceRequest request)
	{
		var level = player.serverLevel();
		var objects = WorldObjectManager.get(level);
		var snapshot = objects.find(request.vessel()).filter(entry -> entry.revision() == request.revision()).orElse(null);
		if (snapshot == null || !(snapshot.object() instanceof VesselObject vessel) || !objects.isActive(vessel.id()) ||
				!player.hasPermissions(2) && !player.getUUID().equals(vessel.owner()))
			return Optional.empty();
		return VesselConstruction.planSplice(level, vessel, request.distance(), request.node(), request.second(),
				pos -> level.mayInteract(player, pos)).flatMap(splice ->
		{
			var updates = new ArrayList<WorldObjectManager.Update>();
			updates.add(new WorldObjectManager.Update(splice.node(), OptionalLong.empty()));
			updates.add(new WorldObjectManager.Update(splice.first(), OptionalLong.of(snapshot.revision())));
			updates.add(new WorldObjectManager.Update(splice.second(), OptionalLong.empty()));
			for (WorldObjectSnapshot dependent : objects.dependents(vessel.id()))
			{
				var receptor = reattach(vessel, splice, dependent, player);
				if (receptor.isEmpty())
					return Optional.empty();
				updates.add(new WorldObjectManager.Update(receptor.get(), OptionalLong.of(dependent.revision())));
			}
			return Optional.of(new SplicePlan(vessel, splice, List.copyOf(updates)));
		});
	}

	private static Optional<ReceptorObject> reattach(VesselObject old, VesselConstruction.Splice splice,
													 WorldObjectSnapshot dependent, ServerPlayer player)
	{
		if (!(dependent.object() instanceof ReceptorObject receptor) || !receptor.permitted(player) ||
				receptor.anchor().geometryVersion() != old.geometryVersion())
			return Optional.empty();
		double distance = receptor.anchor().distance();
		boolean left = distance < splice.firstEnd();
		if (!left && distance <= splice.secondStart())
			return Optional.empty();
		var vessel = left ? splice.first() : splice.second();
		double along = left ? distance : vessel.path().length() - (old.path().length() - distance);
		return Optional.of(VesselConstruction.remount(receptor, vessel, Math.clamp(along, 0, vessel.path().length())));
	}

	private static boolean storageAvailable(ServerPlayer player)
	{
		if (WorldObjectManager.get(player.serverLevel()).writable())
			return true;
		clearDraft(player);
		send(player, Preview.EMPTY);
		message(player, Database.GUI.Construction.READ_ONLY);
		return false;
	}

	private static void select(ServerPlayer player, Mode selected, SpatialAttachment anchor, boolean finish)
	{
		if (!storageAvailable(player))
			return;
		Draft draft = draft(player, selected);
		draft.splice = null;
		if (!finish)
		{
			if (draft.waypoints.size() >= VesselObject.MAX_ANCHORS - 1 || draft.waypoints.contains(anchor))
			{
				message(player, Database.GUI.Construction.WAYPOINT_LIMIT);
				return;
			}
			draft.waypoints.add(anchor);
			draft.preview = null;
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.WAYPOINT_ADDED, draft.waypoints.size());
			return;
		}
		if (selected == Mode.VESSEL && draft.waypoints.isEmpty())
		{
			message(player, Database.GUI.Construction.SELECT_START);
			return;
		}
		if (!allowSearch(player, draft))
			return;

		List<SpatialAttachment> anchors = new ArrayList<>(draft.waypoints);
		anchors.add(anchor);
		draft.request = List.copyOf(anchors);
		draft.preview = null;
		Optional<WorldObject> planned = plan(player, selected, draft.request);
		if (planned.isEmpty())
		{
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.BLOCKED);
			return;
		}
		draft.preview = preview(planned.get());
		draft.nextConfirmation = Long.MIN_VALUE;
		send(player, draft.preview);
		message(player, Database.GUI.Construction.PREVIEW);
	}

	public static void handle(ServerPlayer player, byte action)
	{
		ItemStack wrench = player.getMainHandItem();
		if (!isWrench(wrench) || !canBuild(player))
			return;

		switch (action)
		{
			case 0 ->
			{
				Mode next = switch (mode(wrench))
				{
					case NORMAL -> Mode.VESSEL;
					case VESSEL -> Mode.NODE;
					case NODE -> Mode.TRANSPORT;
					case TRANSPORT -> Mode.RECEPTOR;
					case RECEPTOR -> Mode.NORMAL;
				};
				wrench.set(Registration.DataComponentsReg.VESSEL_TOOL_MODE, next);
				clearDraft(player);
				send(player, Preview.EMPTY);
				message(player, Database.GUI.Construction.MODE, Component.translatable(next.translationKey));
			}
			case 1 -> confirm(player, mode(wrench));
			case 2 ->
			{
				clearDraft(player);
				send(player, Preview.EMPTY);
				message(player, Database.GUI.Construction.CLEARED);
			}
		}
	}

	private static void confirm(ServerPlayer player, Mode mode)
	{
		Draft draft = draft(player, mode);
		long now = player.serverLevel().getGameTime();
		if (draft.preview == null || draft.request.isEmpty() && draft.splice == null || now < draft.nextConfirmation ||
				!storageAvailable(player))
			return;

		Vec3 terminal = draft.preview.points().getLast();
		Vec3 eye = player.getEyePosition();
		double reach = Math.min(16, player.blockInteractionRange()) + 0.3;
		Optional<BlockHitResult> obstacle = LoadedBlockShapes.clip(player.serverLevel(),
				new ClipContext(eye, terminal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (eye.distanceToSqr(terminal) > reach * reach || obstacle.isEmpty() || obstacle.get().getType() != HitResult.Type.MISS)
		{
			message(player, Database.GUI.Construction.UNREACHABLE);
			return;
		}

		draft.nextConfirmation = now + SEARCH_COOLDOWN;
		if (draft.splice != null)
		{
			confirmSplice(player, draft, draft.splice);
			return;
		}
		Optional<WorldObject> planned = plan(player, mode, draft.request);
		if (planned.isEmpty())
		{
			draft.preview = null;
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.BLOCKED);
			return;
		}
		WorldObject object = planned.get();
		Preview current = preview(object);
		if (!current.equals(draft.preview))
		{
			draft.preview = current;
			send(player, current);
			message(player, Database.GUI.Construction.CHANGED);
			return;
		}
		if (WorldObjectManager.get(player.serverLevel()).add(object).isEmpty())
		{
			message(player, Database.GUI.Construction.CAPACITY);
			return;
		}
		clearDraft(player);
		send(player, Preview.EMPTY);
		message(player, Database.GUI.Construction.BUILT);
	}

	private static void confirmSplice(ServerPlayer player, Draft draft, SpliceRequest request)
	{
		var planned = planSplice(player, request);
		if (planned.isEmpty())
		{
			clearDraft(player);
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.SPLICE_BLOCKED);
			return;
		}
		var plan = planned.get();
		var splice = plan.splice();
		var current = preview(splice.node());
		if (!current.equals(draft.preview))
		{
			draft.preview = current;
			send(player, current);
			message(player, Database.GUI.Construction.CHANGED);
			return;
		}
		var level = player.serverLevel();
		var transfer = PeristalticNetwork.get(level).prepareSplice(plan.original(), splice.first(), splice.second(),
				splice.firstEnd(), splice.secondStart());
		if (transfer.isEmpty() || !WorldObjectManager.get(level).apply(plan.updates(), List.of(), transfer.get()))
		{
			message(player, Database.GUI.Construction.CAPACITY);
			return;
		}
		clearDraft(player);
		send(player, Preview.EMPTY);
		message(player, Database.GUI.Construction.BUILT);
	}

	private static Optional<WorldObject> plan(ServerPlayer player, Mode mode, List<SpatialAttachment> anchors)
	{
		ServerLevel level = player.serverLevel();
		Predicate<BlockPos> permitted = pos -> level.mayInteract(player, pos);
		UUID id = UUID.randomUUID();
		if (mode == Mode.NODE && anchors.size() == 1 && anchors.getFirst() instanceof Attachments.Surface surface)
			return VesselConstruction.planNode(level, id, player.getUUID(), VesselProfiles.DEFAULT, surface, permitted).map(node -> node);
		if (mode == Mode.VESSEL)
			return VesselConstruction.planVessel(level, id, player.getUUID(), VesselProfiles.DEFAULT, anchors, permitted).map(vessel -> vessel);
		return Optional.empty();
	}

	private static Preview preview(WorldObject object)
	{
		if (object instanceof VesselObject vessel)
			return new Preview(vessel.path().points(), vessel.path().radius());
		TrophicNodeObject node = (TrophicNodeObject)object;
		return new Preview(List.of(node.center()), node.tissue().radius());
	}

	private static Draft draft(ServerPlayer player, Mode mode)
	{
		Draft draft = player.getData(Registration.DataAttachmentsReg.VESSEL_DRAFT);
		ResourceLocation dimension = player.serverLevel().dimension().location();
		if (mode != draft.mode || !dimension.equals(draft.dimension))
		{
			clearDraft(player);
			draft.mode = mode;
			draft.dimension = dimension;
		}
		return draft;
	}

	private static void clearDraft(ServerPlayer player)
	{
		Draft draft = player.getData(Registration.DataAttachmentsReg.VESSEL_DRAFT);
		draft.waypoints.clear();
		draft.request = List.of();
		draft.preview = null;
		draft.transportSource = null;
		draft.pendingSource = null;
		draft.splice = null;
	}

	private static boolean allowSearch(ServerPlayer player, Draft draft)
	{
		long now = player.serverLevel().getGameTime();
		if (now < draft.nextSearch)
			return false;
		draft.nextSearch = now + SEARCH_COOLDOWN;
		return true;
	}

	private static boolean canBuild(ServerPlayer player)
	{
		return player.isAlive() && !player.isSpectator() && player.mayBuild() && !ChrysalisOccupant.isLocked(player);
	}

	private static void send(ServerPlayer player, Preview preview)
	{
		NetworkEngine.sendToPlayer(player, new S2CVesselPreview(player.serverLevel().dimension().location(), preview.points(), preview.radius()));
	}

	private static void message(ServerPlayer player, String key, Object... arguments)
	{
		player.displayClientMessage(Component.translatable(key, arguments), true);
	}

	public enum Mode implements StringRepresentable
	{
		NORMAL(Database.GUI.Construction.MODE_NORMAL),
		VESSEL(Database.GUI.Construction.MODE_VESSEL),
		NODE(Database.GUI.Construction.MODE_NODE),
		TRANSPORT(Database.GUI.Construction.MODE_TRANSPORT),
		RECEPTOR(Database.GUI.Construction.MODE_RECEPTOR);

		private static final Function<String, Mode> MODES = StringRepresentable.createNameLookup(values(), Function.identity());
		public static final Codec<Mode> CODEC = Codec.stringResolver(Mode :: getSerializedName, name -> switch (name)
		{
			case "transport_item", "transport_fluid" -> TRANSPORT;
			default -> MODES.apply(name);
		});

		private final String translationKey;

		Mode(String translationKey)
		{
			this.translationKey = translationKey;
		}

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final class Draft
	{
		private Mode mode = Mode.NORMAL;
		private @Nullable ResourceLocation dimension;
		private final List<SpatialAttachment> waypoints = new ArrayList<>();
		private List<SpatialAttachment> request = List.of();
		private @Nullable Preview preview;
		private @Nullable BlockTransportEndpoint transportSource;
		private @Nullable Attachments.Surface pendingSource;
		private @Nullable SpliceRequest splice;
		private long nextSearch;
		private long nextConfirmation;
	}

	private record SpliceRequest(UUID vessel, long revision, double distance, UUID node, UUID second)
	{
	}

	private record SplicePlan(VesselObject original, VesselConstruction.Splice splice, List<WorldObjectManager.Update> updates)
	{
	}

	private record Preview(List<Vec3> points, double radius)
	{
		private static final Preview EMPTY = new Preview(List.of(), 0);
	}
}
