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
import com.arcanc.biomorphosis.content.network.packets.S2CVesselPreview;
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.arcanc.biomorphosis.content.registration.DataComponentsReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectRaycast;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

public final class VesselTool
{
	private static final int SEARCH_COOLDOWN = 8;
	private static final int PREVIEW_INTERVAL = 3;
	private static final int PREVIEW_REFRESH = 40;
	private static final double COVER_DEPTH = 0.125;

	private VesselTool()
	{
	}

	public static boolean isWrench(ItemStack stack)
	{
		return stack.is(ItemReg.WRENCH.get());
	}

	public static Mode mode(ItemStack stack)
	{
		return stack.getOrDefault(DataComponentsReg.VESSEL_TOOL_MODE, Mode.NORMAL);
	}

	public static void use(ServerPlayer player, UseOnContext context)
	{
		Mode mode = mode(player.getMainHandItem());
		if (mode == Mode.NORMAL || mode == Mode.RECEPTOR || !canBuild(player))
			return;

		Optional<BlockHitResult> hit = LoadedBlockShapes.clip(player.serverLevel(), aimRay(player)).
				filter(target -> target.getType() == HitResult.Type.BLOCK && target.getBlockPos().equals(context.getClickedPos()) &&
						target.getDirection() == context.getClickedFace());

		if (hit.isEmpty())
		{
			message(player, Database.GUI.Construction.INVALID_SURFACE);
			return;
		}

		BlockHitResult target = hit.get();
		ServerLevel level = player.serverLevel();
		Optional<Attachments.Surface> attachment = surface(level, target);
		if (!level.mayInteract(player, target.getBlockPos()) || attachment.isEmpty() ||
				!level.mayInteract(player, attachment.get().block()))
		{
			message(player, Database.GUI.Construction.INVALID_SURFACE);
			return;
		}
		select(player, mode, attachment.get(), mode == Mode.NODE || player.isShiftKeyDown());
	}

	private static ClipContext aimRay(ServerPlayer player)
	{
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1).scale(Math.min(16, player.blockInteractionRange())));
		return new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
	}

	private record Aim(Vec3 hit, @Nullable SpatialAttachment anchor)
	{
		private boolean near(@Nullable Aim other)
		{
			if (other == null)
				return false;
			boolean close = this.hit.distanceToSqr(other.hit) < 1.0 / 4096;
			if (this.anchor instanceof Attachments.Surface a && other.anchor instanceof Attachments.Surface b)
				return a.block().equals(b.block()) && a.face() == b.face() && close;
			return Objects.equals(this.anchor, other.anchor) && (this.anchor != null || close);
		}
	}

	private static @Nullable Aim aim(ServerPlayer player)
	{
		ServerLevel level = player.serverLevel();
		ClipContext ray = aimRay(player);
		WorldObjectRaycast.Hit hit = WorldObjectManager.get(level).raycast(ray).orElse(null);
		if (hit != null && hit.snapshot().object() instanceof TrophicNodeObject node)
		{
			int port = node.closestPort(hit.position());
			return new Aim(hit.position(), player.hasPermissions(2) || player.getUUID().equals(node.owner()) ?
					new Attachments.Port(node.id(), port, node.geometryVersion(), 0) : null);
		}
		BlockHitResult block = LoadedBlockShapes.clip(level, ray).orElse(null);
		if (block == null || block.getType() != HitResult.Type.BLOCK)
			return null;
		return new Aim(block.getLocation(), level.mayInteract(player, block.getBlockPos()) ?
				surface(level, block).orElse(null) : null);
	}

	/** Rotate priority between players and run at most one speculative path search per level tick. */
	public static void updatePreviews(LevelTickEvent.Post event)
	{
		if (!(event.getLevel() instanceof ServerLevel level))
			return;
		List<ServerPlayer> players = level.players();
		long now = level.getGameTime();
		for (int i = 0; i < players.size(); i++)
		{
			ServerPlayer player = players.get((int)((now + i) % players.size()));
			S2CVesselPreview packet = updatePreview(player, now);
			if (packet == null)
				continue;
			VesselTool.Draft draft = player.getData(DataAttachmentsReg.VESSEL_DRAFT);
			if (!packet.equals(draft.lastSent))
				NetworkEngine.sendToPlayer(player, packet);
			draft.lastSent = packet;
			return;
		}
	}

	static @Nullable S2CVesselPreview updatePreview(ServerPlayer player, long now)
	{
		if (!player.hasData(DataAttachmentsReg.VESSEL_DRAFT))
			return null;
		VesselTool.Draft draft = player.getData(DataAttachmentsReg.VESSEL_DRAFT);
		if (!player.serverLevel().dimension().location().equals(draft.dimension))
		{
			if (draft.dimension != null)
			{
				clearDraft(player);
				draft.dimension = null;
			}
			return null;
		}
		if (draft.waypoints.isEmpty() || draft.preview != null || now < draft.nextPreview)
			return null;
		ItemStack stack = player.getMainHandItem();
		if (!isWrench(stack) || mode(stack) != Mode.VESSEL || !canBuild(player))
			return null;

		draft.nextPreview = now + PREVIEW_INTERVAL;
		VesselTool.Aim target = aim(player);
		if (!draft.pendingExtension && draft.pinned != null && now < draft.refresh &&
				(target == null ? draft.aim == null : target.near(draft.aim)))
			return null;
		draft.pendingExtension = false;
		draft.aim = target;
		return livePreview(player, draft, target, now);
	}

	private static S2CVesselPreview livePreview(ServerPlayer player, Draft draft, @Nullable Aim target, long now)
	{
		ServerLevel level = player.serverLevel();
		if (draft.pinned == null || now >= draft.refresh)
		{
			draft.refresh = now + PREVIEW_REFRESH;
			Optional<VesselProfiles.Vessel> profile = VesselProfiles.vessel(level, VesselProfiles.DEFAULT);
			if (profile.isEmpty())
				return unavailable(level, draft);
			double radius = profile.get().radius();
			List<Vec3> markers = new ArrayList<>();
			for (SpatialAttachment anchor : draft.waypoints)
			{
				SpatialAttachment.Frame frame = anchor.frame(level).orElse(null);
				if (frame == null)
					return unavailable(level, draft);
				double offset = radius + (anchor instanceof Attachments.Surface ? VesselConstruction.SURFACE_CLEARANCE : 0);
				markers.add(frame.position().add(frame.forward().scale(offset)));
			}
			List<Vec3> points = draft.waypoints.size() == 1 ? List.of() :
					plan(player, Mode.VESSEL, draft.waypoints).map(object -> preview(object).points()).orElse(List.of());
			boolean blocked = markers.size() > 1 && points.isEmpty();
			draft.pinned = new S2CVesselPreview(draft.dimension, points, radius, List.copyOf(markers),
					blocked ? Optional.of(markers.getLast()) : Optional.empty());
			// Defer the second search without flashing the shorter path on periodic refresh.
			if (markers.size() > 1 && target != null && !blocked && !draft.waypoints.getLast().equals(target.anchor()))
			{
				draft.pendingExtension = true;
				draft.nextPreview = now + 1;
				return draft.lastSent != null && draft.lastSent.live() ? draft.lastSent : draft.pinned;
			}
		}
		S2CVesselPreview pinned = draft.pinned;
		if (target == null || pinned.blocked().isPresent() || draft.waypoints.getLast().equals(target.anchor()))
			return pinned;

		if (target.anchor() != null)
		{
			ArrayList<SpatialAttachment> anchors = new ArrayList<>(draft.waypoints);
			anchors.add(target.anchor());
			Optional<WorldObject> result = plan(player, Mode.VESSEL, anchors);
			if (result.isPresent())
				return new S2CVesselPreview(draft.dimension, preview(result.get()).points(), pinned.radius(), pinned.waypoints(), Optional.empty());
		}
		return new S2CVesselPreview(draft.dimension, pinned.points(), pinned.radius(), pinned.waypoints(), Optional.of(target.hit()));
	}

	private static S2CVesselPreview unavailable(ServerLevel level, Draft draft)
	{
		draft.pinned = null;
		draft.nextPreview = draft.refresh;
		return new S2CVesselPreview(level.dimension().location(), List.of(), 0, List.of(), Optional.empty());
	}

	private static Optional<Attachments.Surface> surface(ServerLevel level, BlockHitResult hit)
	{
		Attachments.Surface surface = surfaceAt(hit);
		if (surface.frame(level).isPresent())
			return Optional.of(surface);

		Direction backing = hit.getDirection().getOpposite();
		Optional<BlockState> cover = LoadedBlockShapes.state(level, hit.getBlockPos());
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
		VesselTool.Draft draft = draft(player, Mode.NODE);
		if (!allowSearch(player, draft))
			return;
		draft.request = List.of();
		draft.splice = new SpliceRequest(vessel.id(), revision, vessel.path().distanceAt(hit), UUID.randomUUID(), UUID.randomUUID());
		draft.preview = null;
		Optional<VesselTool.SplicePlan> plan = planSplice(player, draft.splice);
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
		ServerLevel level = player.serverLevel();
		WorldObjectManager objects = WorldObjectManager.get(level);
		WorldObjectSnapshot snapshot = objects.find(request.vessel()).filter(entry -> entry.revision() == request.revision()).orElse(null);
		if (snapshot == null || !(snapshot.object() instanceof VesselObject vessel) || !objects.isActive(vessel.id()) ||
				!player.hasPermissions(2) && !player.getUUID().equals(vessel.owner()))
			return Optional.empty();
		return VesselConstruction.planSplice(level, vessel, request.distance(), request.node(), request.second(),
				pos -> level.mayInteract(player, pos)).flatMap(splice ->
		{
			ArrayList<WorldObjectManager.Update> updates = new ArrayList<WorldObjectManager.Update>();
			updates.add(new WorldObjectManager.Update(splice.node(), OptionalLong.empty()));
			updates.add(new WorldObjectManager.Update(splice.first(), OptionalLong.of(snapshot.revision())));
			updates.add(new WorldObjectManager.Update(splice.second(), OptionalLong.empty()));
			for (WorldObjectSnapshot dependent : objects.dependents(vessel.id()))
			{
				Optional<ReceptorObject> receptor = reattach(vessel, splice, dependent, player);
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
		VesselObject vessel = left ? splice.first() : splice.second();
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
			draft.request = List.of();
			draft.resetLive();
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
		draft.resetLive();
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
					case NODE -> Mode.RECEPTOR;
					case RECEPTOR -> Mode.NORMAL;
				};
				wrench.set(DataComponentsReg.VESSEL_TOOL_MODE, next);
				clearDraft(player);
				send(player, Preview.EMPTY);
				message(player, Database.GUI.Construction.MODE, next.label());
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
		Optional<VesselTool.SplicePlan> planned = planSplice(player, request);
		if (planned.isEmpty())
		{
			clearDraft(player);
			send(player, Preview.EMPTY);
			message(player, Database.GUI.Construction.SPLICE_BLOCKED);
			return;
		}
		VesselTool.SplicePlan plan = planned.get();
		VesselConstruction.Splice splice = plan.splice();
		VesselTool.Preview current = preview(splice.node());
		if (!current.equals(draft.preview))
		{
			draft.preview = current;
			send(player, current);
			message(player, Database.GUI.Construction.CHANGED);
			return;
		}
		ServerLevel level = player.serverLevel();
		Optional<Runnable> transfer = PeristalticNetwork.get(level).prepareSplice(plan.original(), splice.first(), splice.second(),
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
		Draft draft = player.getData(DataAttachmentsReg.VESSEL_DRAFT);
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
		Draft draft = player.getData(DataAttachmentsReg.VESSEL_DRAFT);
		draft.resetLive();
		draft.waypoints.clear();
		draft.request = List.of();
		draft.preview = null;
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
		NetworkEngine.sendToPlayer(player, new S2CVesselPreview(player.serverLevel().dimension().location(),
				preview.points(), preview.radius(), List.of(), Optional.empty()));
	}

	private static void message(ServerPlayer player, String key, Object... arguments)
	{
		player.displayClientMessage(Component.translatable(key, arguments), true);
	}

	public enum Mode implements StringRepresentable
	{
		NORMAL(Database.GUI.Construction.MODE_NORMAL, 0xffffd54a),
		VESSEL(Database.GUI.Construction.MODE_VESSEL, 0xff53efa7),
		NODE(Database.GUI.Construction.MODE_NODE, 0xffff7350),
		RECEPTOR(Database.GUI.Construction.MODE_RECEPTOR, 0xffe58bff);

		public static final Codec<Mode> CODEC = Codec.withAlternative(StringRepresentable.fromEnum(Mode :: values),
				Codec.STRING.comapFlatMap(name -> "recovery".equals(name) ? DataResult.success(NORMAL) :
						DataResult.error(() -> "Unknown manipulator mode " + name), Mode :: getSerializedName));

		private final String translationKey;
		private final int color;

		Mode(String translationKey, int color)
		{
			this.translationKey = translationKey;
			this.color = color;
		}

		public int color()
		{
			return this.color;
		}

		public Component label()
		{
			return Component.translatable(this.translationKey).withColor(this.color & 0xffffff);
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
		private @Nullable SpliceRequest splice;
		private long nextSearch;
		private long nextConfirmation;
		private long nextPreview;
		private long refresh;
		private @Nullable Aim aim;
		private @Nullable S2CVesselPreview pinned;
		private @Nullable S2CVesselPreview lastSent;
		private boolean pendingExtension;

		private void resetLive()
		{
			this.aim = null;
			this.pinned = null;
			this.lastSent = null;
			this.pendingExtension = false;
			this.refresh = 0;
			this.nextPreview = 0;
		}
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
