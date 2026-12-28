/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldobject;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CWorldObject;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

/** Server-thread access to the spatial objects of one dimension. */
public final class WorldObjectManager
{
	private static final int SUPPORT_LIMIT = 256;
	private static final int MAX_DEPENDENTS = 64;
	private static final int MAX_ATTACHMENTS = 32;
	private static final int CHUNK_BUDGET = 32;
	private static final int SUPPORT_BUDGET = 256;
	private static final int REPAIR_BUDGET = 2;
	private static final int TICK_BUDGET = 512;
	private static final int SYNC_BUDGET = 512;
	private static final Map<ServerLevel, WorldObjectManager> LEVELS = new HashMap<>();

	private final ServerLevel level;
	private final WorldObjectSavedData data;
	private final WorldObjectIndex index;
	private final Set<Long> loadedChunks = new HashSet<>();
	private final LinkedHashSet<Long> pendingChunks = new LinkedHashSet<>();
	private final LinkedHashSet<UUID> tickQueue = new LinkedHashSet<>();
	private final Map<BlockPos, Set<UUID>> bySupport = new HashMap<>();
	private final Map<Long, Set<BlockPos>> supportsByChunk = new HashMap<>();
	private final LinkedHashSet<SupportCheck> supportQueue = new LinkedHashSet<>();
	private final LinkedHashSet<BlockPos> changedBlocks = new LinkedHashSet<>();
	private int adaptiveCount;
	private final LinkedHashSet<UUID> repairs = new LinkedHashSet<>();
	private final LinkedHashSet<UUID> inspections = new LinkedHashSet<>();
	private final Map<Long, Set<UUID>> waiting = new HashMap<>();
	private final Map<UUID, Long> waitingChunk = new HashMap<>();
	private final LinkedHashMap<UUID, Long> deferred = new LinkedHashMap<>();
	private final Map<UUID, Set<UUID>> byParent = new HashMap<>();
	private final LinkedHashSet<UUID> attachmentQueue = new LinkedHashSet<>();
	private final WorldObjectTracking<ServerPlayer> tracking = new WorldObjectTracking<>();
	private final LinkedHashMap<ServerPlayer, Map<UUID, Optional<WorldObjectSnapshot>>> syncQueue = new LinkedHashMap<>();
	private final Map<UUID, Long> nextInspection = new HashMap<>();
	private final Set<UUID> actedThisTick = new HashSet<>();
	private final List<Consumer<Change>> observers = new ArrayList<>();

	private WorldObjectManager(ServerLevel level)
	{
		this.level = level;
		this.data = WorldObjectSavedData.get(level);
		this.index = this.data.index();
		for (WorldObjectSnapshot snapshot : this.index.all())
		{
			attach(snapshot.object(), supports(snapshot.object()));
			if (snapshot.object() instanceof WorldObject.Adaptive && isActive(snapshot.id()))
				this.inspections.add(snapshot.id());
		}
	}

	public static WorldObjectManager get(ServerLevel level)
	{
		requireServerThread(level);
		return LEVELS.computeIfAbsent(level, WorldObjectManager :: new);
	}

	static @Nullable WorldObjectManager existing(ServerLevel level)
	{
		requireServerThread(level);
		return LEVELS.get(level);
	}

	static void unload(ServerLevel level)
	{
		requireServerThread(level);
		LEVELS.remove(level);
	}

	private static void requireServerThread(ServerLevel level)
	{
		if (!level.getServer().isSameThread())
			throw new IllegalStateException("World object access must run on the server thread");
	}

	public Optional<WorldObjectSnapshot> find(UUID id)
	{
		requireServerThread(this.level);
		return this.index.get(id);
	}

	/** Subscribes to committed changes for the lifetime of this dimension. */
	public void observe(Consumer<Change> observer)
	{
		requireServerThread(this.level);
		this.observers.add(observer);
	}

	/** A snapshot used to initialize a subsystem index. */
	public List<WorldObjectSnapshot> ofType(WorldObjectType<?> type)
	{
		requireServerThread(this.level);
		return this.index.all().stream().filter(snapshot -> snapshot.object().type() == type).toList();
	}

	/** Includes stored objects in unloaded chunks. */
	public List<WorldObjectSnapshot> query(AABB bounds)
	{
		requireServerThread(this.level);
		return this.index.query(bounds);
	}

	/** Returns only dependents explicitly attached to this parent. */
	public List<WorldObjectSnapshot> dependents(UUID parent)
	{
		requireServerThread(this.level);
		List<WorldObjectSnapshot> result = new ArrayList<>();
		for (UUID id : this.byParent.getOrDefault(parent, Set.of()))
			this.index.get(id).ifPresent(result :: add);
		return List.copyOf(result);
	}

	public Optional<WorldObjectRaycast.Hit> raycast(ClipContext ray)
	{
		requireServerThread(this.level);
		return WorldObjectRaycast.pick(this.index, this.level, ray, snapshot -> isActive(snapshot.id()));
	}

	public boolean isActive(UUID id)
	{
		requireServerThread(this.level);
		for (long chunk : this.index.chunks(id))
			if (this.loadedChunks.contains(chunk))
				return true;
		return false;
	}

	public boolean writable()
	{
		requireServerThread(this.level);
		return this.data.writable();
	}

	public Optional<WorldObjectSnapshot> add(WorldObject object)
	{
		requireServerThread(this.level);
		if (this.index.get(object.id()).isPresent())
			return Optional.empty();
		return write(object, Optional.empty());
	}

	public Optional<WorldObjectSnapshot> replace(WorldObject object, long expectedRevision)
	{
		requireServerThread(this.level);
		Optional<WorldObjectSnapshot> before = this.index.get(object.id()).
				filter(snapshot -> snapshot.revision() == expectedRevision && snapshot.object().type() == object.type());
		if (before.isEmpty())
			return Optional.empty();
		return write(object, before);
	}

	/** Publishes a related set of additions and replacements only after all index limits have been checked. */
	public boolean apply(List<Update> updates)
	{
		return apply(updates, List.of(), () -> {});
	}

	/** Commit prepared dependent state before publishing the new snapshots. */
	public boolean apply(List<Update> updates, List<WorldObjectSnapshot> removals, Runnable commit)
	{
		requireServerThread(this.level);
		if (!this.data.writable() || updates.isEmpty())
			return false;
		Set<UUID> ids = new HashSet<>();
		for (WorldObjectManager.Update update : updates)
			if (!ids.add(update.object().id()))
				return false;

		long revision = this.data.nextRevision();
		List<Change> changes = new ArrayList<>();
		Map<UUID, Set<Long>> previousChunks = new HashMap<>();
		Map<UUID, Integer> parentCounts = new HashMap<>();
		Map<BlockPos, Integer> supportCounts = new HashMap<>();
		for (WorldObjectManager.Update update : updates)
		{
			WorldObject object = update.object();
			Optional<WorldObjectSnapshot> before = this.index.get(object.id());
			if (before.isPresent() != update.expectedRevision().isPresent() ||
					before.filter(old -> old.revision() != update.expectedRevision().orElse(-1) ||
							old.object().type() != object.type()).isPresent() || WorldObjectTypes.REGISTRY.getKey(object.type()) == null)
				return false;
			Set<UUID> parents = parents(object);
			if (parents.stream().anyMatch(parent -> !ids.contains(parent) && this.index.get(parent).isEmpty()))
				return false;
			before.ifPresent(old ->
			{
				parents(old.object()).forEach(parent -> parentCounts.merge(parent, -1, Integer :: sum));
				supports(old.object()).forEach(pos -> supportCounts.merge(pos, -1, Integer :: sum));
			});
			parents.forEach(parent -> parentCounts.merge(parent, 1, Integer :: sum));
			supports(object).forEach(pos -> supportCounts.merge(pos, 1, Integer :: sum));
			changes.add(new Change(before, Optional.of(new WorldObjectSnapshot(object, revision))));
			previousChunks.put(object.id(), this.index.chunks(object.id()));
		}
		for (WorldObjectSnapshot removed : removals)
		{
			if (!ids.add(removed.id()) || this.index.get(removed.id()).orElse(null) != removed)
				return false;
			changes.add(new Change(Optional.of(removed), Optional.empty()));
			previousChunks.put(removed.id(), this.index.chunks(removed.id()));
		}
		if (parentCounts.entrySet().stream().anyMatch(entry ->
				this.byParent.getOrDefault(entry.getKey(), Set.of()).size() + entry.getValue() > MAX_DEPENDENTS) ||
				supportCounts.entrySet().stream().anyMatch(entry ->
						this.bySupport.getOrDefault(entry.getKey(), Set.of()).size() + entry.getValue() > MAX_DEPENDENTS))
			return false;

		List<WorldObjectSnapshot> before = changes.stream().flatMap(change -> change.before().stream()).toList();
		List<WorldObjectSnapshot> after = changes.stream().flatMap(change -> change.after().stream()).toList();
		if (!this.index.apply(before, after))
			return false;
		for (WorldObjectSnapshot snapshot : before)
			detach(snapshot.object());
		for (WorldObjectSnapshot snapshot : after)
			attach(snapshot.object(), supports(snapshot.object()));
		for (WorldObjectSnapshot snapshot : before)
			this.attachmentQueue.addAll(this.byParent.getOrDefault(snapshot.id(), Set.of()));
		this.data.commit(revision);
		commit.run();
		for (WorldObjectSnapshot removed : removals)
			publish(removed.id(), previousChunks.get(removed.id()), Optional.empty());
		for (WorldObjectSnapshot snapshot : after)
			publish(snapshot.id(), previousChunks.get(snapshot.id()), Optional.of(snapshot));
		changes.forEach(this :: notifyObservers);
		return true;
	}

	public record Update(WorldObject object, OptionalLong expectedRevision)
	{
	}

	public boolean remove(UUID id, long expectedRevision)
	{
		requireServerThread(this.level);
		Optional<WorldObjectSnapshot> before = this.index.get(id).filter(snapshot -> snapshot.revision() == expectedRevision);
		if (!this.data.writable() || before.isEmpty())
			return false;

		long revision = this.data.nextRevision();
		Set<Long> previousChunks = this.index.chunks(id);
		detach(before.get().object());
		this.index.remove(id);
		this.attachmentQueue.addAll(this.byParent.getOrDefault(id, Set.of()));
		this.data.commit(revision);
		publish(id, previousChunks, Optional.empty());
		notifyObservers(new Change(before, Optional.empty()));
		return true;
	}

	public boolean damage(UUID id, long expectedRevision, DamageSource source, float amount)
	{
		requireServerThread(this.level);
		Optional<WorldObjectSnapshot> snapshot = this.index.get(id).
				filter(entry -> entry.revision() == expectedRevision && isActive(id));
		if (!this.data.writable() || !Float.isFinite(amount) || amount <= 0 || snapshot.isEmpty() ||
				!(snapshot.get().object() instanceof WorldObject.Damageable damageable))
			return false;
		damageable.damage(context(snapshot.get()), source, amount);
		return true;
	}

	/** Read-only inspection has a separate budget so it cannot block a player's tool action. */
	public Optional<WorldObjectSnapshot> inspect(ServerPlayer player, UUID id)
	{
		return inspectHit(player, id).map(WorldObjectRaycast.Hit :: snapshot);
	}

	public Optional<WorldObjectRaycast.Hit> inspectHit(ServerPlayer player, UUID id)
	{
		requireServerThread(this.level);
		long now = this.level.getGameTime();
		if (player.serverLevel() != this.level || !player.isAlive() ||
				this.nextInspection.getOrDefault(player.getUUID(), Long.MIN_VALUE) > now)
			return Optional.empty();
		this.nextInspection.put(player.getUUID(), now + 2);
		if (!this.tracking.sees(player, this.index.chunks(id), null))
			return Optional.empty();
		return WorldObjectRaycast.pick(this.index, player, 1, snapshot -> isActive(snapshot.id())).
				filter(hit -> hit.snapshot().id().equals(id));
	}

	public boolean interact(ServerPlayer player, UUID id, long revision, WorldObject.Action action)
	{
		requireServerThread(this.level);
		if (player.serverLevel() != this.level || player.isSpectator() || !player.isAlive() ||
				!this.actedThisTick.add(player.getUUID()) ||
				!this.tracking.sees(player, this.index.chunks(id), null))
			return false;

		Optional<WorldObjectRaycast.Hit> hit = WorldObjectRaycast.pick(this.index, player, 1, snapshot -> isActive(snapshot.id()));
		if (hit.isEmpty())
			return false;

		WorldObjectRaycast.Hit target = hit.get();
		WorldObjectSnapshot snapshot = target.snapshot();
		if (!snapshot.id().equals(id) || snapshot.revision() != revision ||
				!(snapshot.object() instanceof WorldObject.Interactable interactable) || !interactable.accepts(action, player.getMainHandItem(), player.registryAccess()))
			return false;

		if ((action == WorldObject.Action.EDIT || action == WorldObject.Action.DESTROY) && !player.mayBuild())
			return false;
		if (!this.level.mayInteract(player, BlockPos.containing(target.position())))
			return false;
		WorldObject.PlayerInteraction interaction = new WorldObject.PlayerInteraction(context(snapshot), player, target.position());
		if (!interactable.canInteract(action, interaction))
			return false;

		player.resetLastActionTime();
		interactable.interact(action, interaction);
		return true;
	}

	private Optional<WorldObjectSnapshot> write(WorldObject object, Optional<WorldObjectSnapshot> before)
	{
		if (!this.data.writable())
			return Optional.empty();
		if (WorldObjectTypes.REGISTRY.getKey(object.type()) == null)
			throw new IllegalArgumentException("World object type is unregistered");
		Set<BlockPos> supports = supports(object);
		for (UUID parent : parents(object))
		{
			Set<UUID> dependents = this.byParent.getOrDefault(parent, Set.of());
			if (this.index.get(parent).isEmpty() || dependents.size() >= MAX_DEPENDENTS && !dependents.contains(object.id()))
				return Optional.empty();
		}
		for (BlockPos position : supports)
		{
			Set<UUID> dependents = this.bySupport.getOrDefault(position, Set.of());
			if (dependents.size() >= MAX_DEPENDENTS && !dependents.contains(object.id()))
				return Optional.empty();
		}
		Set<Long> previousChunks = this.index.chunks(object.id());
		long revision = this.data.nextRevision();
		WorldObjectSnapshot snapshot = new WorldObjectSnapshot(object, revision);
		if (!this.index.put(snapshot))
			return Optional.empty();

		before.ifPresent(previous -> detach(previous.object()));
		attach(object, supports);
		if (before.isPresent())
			this.attachmentQueue.addAll(this.byParent.getOrDefault(object.id(), Set.of()));
		this.data.commit(revision);
		publish(object.id(), previousChunks, Optional.of(snapshot));
		notifyObservers(new Change(before, Optional.of(snapshot)));
		return Optional.of(snapshot);
	}

	private void notifyObservers(Change change)
	{
		for (Consumer<Change> observer : this.observers)
			observer.accept(change);
	}

	public record Change(Optional<WorldObjectSnapshot> before, Optional<WorldObjectSnapshot> after)
	{
	}

	static Set<BlockPos> supports(WorldObject object)
	{
		if (!(object instanceof WorldObject.SupportDependent dependent))
			return Set.of();
		Set<BlockPos> positions = dependent.supports();
		if (positions.size() > SUPPORT_LIMIT)
			throw new IllegalArgumentException("Too many world object supports");
		Set<BlockPos> result = new HashSet<>();
		for (BlockPos position : positions)
			result.add(position.immutable());
		return Set.copyOf(result);
	}

	static Set<UUID> parents(WorldObject object)
	{
		if (!(object instanceof WorldObject.Attachable attachable))
			return Set.of();
		List<? extends WorldObject.Attachment> attachments = attachable.attachments();
		if (attachments.size() > MAX_ATTACHMENTS)
			throw new IllegalArgumentException("Too many spatial attachments");
		Set<UUID> parents = new HashSet<>();
		for (WorldObject.Attachment attachment : attachments)
			attachment.parent().ifPresent(parents :: add);
		if (parents.contains(object.id()))
			throw new IllegalArgumentException("A world object cannot attach to itself");
		return parents;
	}

	private void attach(WorldObject object, Set<BlockPos> supports)
	{
		if (object instanceof WorldObject.Adaptive)
			this.adaptiveCount++;
		for (long chunk : this.index.chunks(object.id()))
			seedLoaded(chunk);
		for (BlockPos support : supports)
		{
			long chunk = chunkAt(support);
			this.bySupport.computeIfAbsent(support, key -> new LinkedHashSet<>()).add(object.id());
			this.supportsByChunk.computeIfAbsent(chunk, key -> new HashSet<>()).add(support);
			seedLoaded(chunk);
			if (this.loadedChunks.contains(chunk))
				this.supportQueue.add(new SupportCheck(object.id(), support));
		}
		Set<UUID> parents = parents(object);
		for (UUID parent : parents)
			this.byParent.computeIfAbsent(parent, key -> new LinkedHashSet<>()).add(object.id());
		if (!parents.isEmpty())
			this.attachmentQueue.add(object.id());
		refreshTick(object);
	}

	private void detach(WorldObject object)
	{
		if (object instanceof WorldObject.Adaptive)
		{
			this.adaptiveCount--;
			if (this.index.get(object.id()).isEmpty())
			{
				clearWait(object.id());
				this.inspections.remove(object.id());
				this.deferred.remove(object.id());
				this.repairs.remove(object.id());
			}
		}
		this.tickQueue.remove(object.id());
		this.attachmentQueue.remove(object.id());
		for (UUID parent : parents(object))
		{
			Set<UUID> dependents = this.byParent.get(parent);
			dependents.remove(object.id());
			if (dependents.isEmpty())
				this.byParent.remove(parent);
		}
		if (object instanceof WorldObject.SupportDependent dependent)
			for (BlockPos support : dependent.supports())
			{
				this.supportQueue.remove(new SupportCheck(object.id(), support));
				Set<UUID> ids = this.bySupport.get(support);
				ids.remove(object.id());
				if (!ids.isEmpty())
					continue;
				this.bySupport.remove(support);
				long chunk = chunkAt(support);
				Set<BlockPos> positions = this.supportsByChunk.get(chunk);
				positions.remove(support);
				if (positions.isEmpty())
					this.supportsByChunk.remove(chunk);
			}
	}

	private void refreshTick(WorldObject object)
	{
		if (object instanceof WorldObject.Tickable && isActive(object.id()))
			this.tickQueue.add(object.id());
		else
			this.tickQueue.remove(object.id());
	}

	private void seedLoaded(long chunk)
	{
		if (chunkReady(chunk))
			this.loadedChunks.add(chunk);
	}

	private boolean chunkReady(long chunk)
	{
		return this.level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
	}

	void chunkLoading(long chunk)
	{
		this.pendingChunks.add(chunk);
	}

	void chunkUnloading(long chunk)
	{
		this.pendingChunks.remove(chunk);
		this.loadedChunks.remove(chunk);
		for (WorldObjectSnapshot snapshot : this.index.inChunk(chunk))
			refreshTick(snapshot.object());
	}

	void supportChanged(BlockPos position)
	{
		if (this.adaptiveCount != 0 && this.index.hasNearbyChunk(position))
			this.changedBlocks.add(position.immutable());
		Set<UUID> dependents = this.bySupport.get(position);
		if (dependents != null)
		{
			BlockPos stable = position.immutable();
			for (UUID id : dependents)
				this.supportQueue.add(new SupportCheck(id, stable));
		}
	}

	void watch(ServerPlayer player, long chunk)
	{
		if (!this.tracking.watch(player, chunk))
			return;
		for (WorldObjectSnapshot object : this.index.inChunk(chunk))
			if (!this.tracking.sees(player, this.index.chunks(object.id()), chunk))
				queueSync(player, object.id(), Optional.of(object));
	}

	void unwatch(ServerPlayer player, long chunk)
	{
		if (!this.tracking.unwatch(player, chunk))
			return;
		for (WorldObjectSnapshot object : this.index.inChunk(chunk))
			if (!this.tracking.sees(player, this.index.chunks(object.id()), null))
				queueSync(player, object.id(), Optional.empty());
	}

	void forget(ServerPlayer player)
	{
		this.tracking.forget(player);
		this.syncQueue.remove(player);
		this.actedThisTick.remove(player.getUUID());
		this.nextInspection.remove(player.getUUID());
	}

	private void publish(UUID id, Set<Long> previous, Optional<WorldObjectSnapshot> snapshot)
	{
		Set<Long> current = this.index.chunks(id);
		for (ServerPlayer player : this.tracking.observing(previous, current))
			queueSync(player, id, this.tracking.sees(player, current, null) ? snapshot : Optional.empty());
	}

	private void queueSync(ServerPlayer player, UUID id, Optional<WorldObjectSnapshot> snapshot)
	{
		this.syncQueue.computeIfAbsent(player, key -> new LinkedHashMap<>()).put(id, snapshot);
	}

	void tick()
	{
		this.actedThisTick.clear();
		int checks = Math.min(CHUNK_BUDGET, this.pendingChunks.size());
		for (int index = 0; index < checks; index++)
		{
			long chunk = this.pendingChunks.removeFirst();
			if (!chunkReady(chunk))
			{
				this.pendingChunks.add(chunk);
				continue;
			}
			this.loadedChunks.add(chunk);
			Set<UUID> waiting = this.waiting.remove(chunk);
			if (waiting != null)
			{
				waiting.forEach(this.waitingChunk :: remove);
				this.repairs.addAll(waiting);
			}
			for (WorldObjectSnapshot snapshot : this.index.inChunk(chunk))
			{
				refreshTick(snapshot.object());
				if (snapshot.object() instanceof WorldObject.Adaptive)
					this.inspections.add(snapshot.id());
			}
			for (BlockPos support : this.supportsByChunk.getOrDefault(chunk, Set.of()))
				supportChanged(support);
		}

		for (int index = 0; index < SUPPORT_BUDGET && !this.supportQueue.isEmpty(); index++)
			checkSupport(this.supportQueue.removeFirst());

		repairObjects();

		for (int index = 0; index < SUPPORT_BUDGET && !this.attachmentQueue.isEmpty(); index++)
		{
			UUID id = this.attachmentQueue.removeFirst();
			this.index.get(id).ifPresent(snapshot ->
			{
				if (snapshot.object() instanceof WorldObject.Attachable attachable)
					attachable.attachmentPolicy().ifPresent(policy -> policy.parentChanged(attachable, context(snapshot)));
			});
		}

		int ticks = Math.min(TICK_BUDGET, this.tickQueue.size());
		List<UUID> due = new ArrayList<>(ticks);
		for (int index = 0; index < ticks; index++)
		{
			UUID id = this.tickQueue.removeFirst();
			due.add(id);
			this.tickQueue.add(id);
		}
		for (UUID id : due)
			this.index.get(id).ifPresent(snapshot ->
			{
				if (snapshot.object() instanceof WorldObject.Tickable tickable && isActive(id))
					tickable.tick(context(snapshot));
			});
		flushSync();
	}

	void requestRepair(UUID id)
	{
		this.repairs.add(id);
	}

	/** Resume only when the missing chunk is available, even outside the old object bounds. */
	public boolean waitForChunk(UUID id, BlockPos position)
	{
		requireServerThread(this.level);
		long chunk = chunkAt(position);
		if (chunkReady(chunk))
			return false;
		clearWait(id);
		this.waitingChunk.put(id, chunk);
		this.waiting.computeIfAbsent(chunk, unused -> new LinkedHashSet<>()).add(id);
		return true;
	}

	private void clearWait(UUID id)
	{
		Long chunk = this.waitingChunk.remove(id);
		if (chunk != null)
			this.waiting.computeIfPresent(chunk, (key, ids) ->
			{
				ids.remove(id);
				return ids.isEmpty() ? null : ids;
			});
	}

	/** Block events queued just before an unload or save may never have been processed. */
	private void inspect(WorldObject.Adaptive adaptive)
	{
		AABB bounds = adaptive.bounds().inflate(1);
		for (BlockPos position : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
				BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ)))
		{
			Optional<VoxelShape> shape = LoadedBlockShapes.collision(this.level, position);
			if (shape.isEmpty() || shape.get().isEmpty())
				continue;
			for (AABB local : shape.get().toAabbs())
			{
				AABB box = local.move(position);
				if (adaptive.bounds().intersects(box) && adaptive.intersects(box))
				{
					this.repairs.add(adaptive.id());
					return;
				}
			}
		}
	}

	private void repairObjects()
	{
		for (int i = 0; i < SUPPORT_BUDGET && !this.changedBlocks.isEmpty(); i++)
		{
			BlockPos position = this.changedBlocks.removeFirst();
			List<WorldObjectSnapshot> nearby = this.index.query(new AABB(position).inflate(1));
			if (nearby.isEmpty())
				continue;
			LoadedBlockShapes.collision(this.level, position).ifPresent(shape ->
			{
				for (AABB box : shape.toAabbs())
				{
					AABB world = box.move(position);
					for (WorldObjectSnapshot snapshot : nearby)
						if (snapshot.object() instanceof WorldObject.Adaptive adaptive && adaptive.bounds().intersects(world) &&
								adaptive.intersects(world))
							this.repairs.add(snapshot.id());
				}
			});
		}
		for (int i = 0; i < REPAIR_BUDGET && !this.inspections.isEmpty(); i++)
		{
			UUID id = this.inspections.removeFirst();
			if (!this.repairs.contains(id) && isActive(id))
				this.index.get(id).map(WorldObjectSnapshot :: object).filter(WorldObject.Adaptive.class :: isInstance).
						map(WorldObject.Adaptive.class :: cast).ifPresent(this :: inspect);
		}
		long now = this.level.getGameTime();
		for (int i = 0; i < SUPPORT_BUDGET && !this.deferred.isEmpty() && this.deferred.firstEntry().getValue() <= now; i++)
			this.repairs.add(this.deferred.pollFirstEntry().getKey());
		for (int i = 0; i < REPAIR_BUDGET && !this.repairs.isEmpty(); i++)
		{
			UUID id = this.repairs.removeFirst();
			clearWait(id);
			this.deferred.remove(id);
			this.index.get(id).ifPresent(snapshot ->
			{
				if (snapshot.object() instanceof WorldObject.Adaptive adaptive && !adaptive.repair(context(snapshot)))
					this.deferred.put(id, now + 100);
			});
		}
	}

	private void checkSupport(SupportCheck check)
	{
		BlockPos position = check.position();
		long chunk = chunkAt(position);
		if (!this.loadedChunks.contains(chunk) || !chunkReady(chunk))
			return;
		this.index.get(check.id()).ifPresent(snapshot ->
		{
			if (snapshot.object() instanceof WorldObject.SupportDependent dependent &&
					this.bySupport.getOrDefault(position, Set.of()).contains(check.id()) && !dependent.isSupported(this.level, position))
				dependent.onSupportLost(context(snapshot), position);
		});
	}

	private void flushSync()
	{
		int budget = SYNC_BUDGET;
		while (budget > 0 && !this.syncQueue.isEmpty())
		{
			Map.Entry<ServerPlayer, Map<UUID, Optional<WorldObjectSnapshot>>> player = this.syncQueue.pollFirstEntry();
			if (player.getKey().serverLevel() != this.level)
				continue;
			Iterator<Map.Entry<UUID, Optional<WorldObjectSnapshot>>> updates = player.getValue().entrySet().iterator();
			for (int quota = Math.min(64, budget); quota > 0 && updates.hasNext(); quota--)
			{
				Map.Entry<UUID, Optional<WorldObjectSnapshot>> update = updates.next();
				NetworkEngine.sendToPlayer(player.getKey(), new S2CWorldObject(this.level.dimension().location(), update.getKey(), update.getValue()));
				updates.remove();
				budget--;
			}
			if (!player.getValue().isEmpty())
				this.syncQueue.put(player.getKey(), player.getValue());
		}
	}

	private WorldObject.ObjectContext context(WorldObjectSnapshot snapshot)
	{
		return new WorldObject.ObjectContext(this, this.level, snapshot.revision());
	}

	private static long chunkAt(BlockPos position)
	{
		return ChunkPos.asLong(SectionPos.blockToSectionCoord(position.getX()), SectionPos.blockToSectionCoord(position.getZ()));
	}

	private record SupportCheck(UUID id, BlockPos position)
	{
	}
}
