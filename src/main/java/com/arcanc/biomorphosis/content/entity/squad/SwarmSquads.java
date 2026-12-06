/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class SwarmSquads extends SavedData
{
	public static final int MAX_SQUADS = 6;

	private static final String FILE_NAME = Database.MOD_ID + "_swarm_squads";
	private static final Factory<SwarmSquads> FACTORY = new Factory<>(SwarmSquads :: new, SwarmSquads :: load);

	private final Map<UUID, OwnerSquads> owners = new HashMap<>();

	public static SwarmSquads get(ServerLevel level)
	{
		return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_NAME);
	}

	public static void removeFromExistingData(ServerLevel level, UUID owner, UUID member)
	{
		SwarmSquads squads = level.getServer().overworld().getDataStorage().get(FACTORY, FILE_NAME);
		if (squads != null)
			squads.removeMember(owner, member);
	}

	public boolean create(UUID owner, int slot)
	{
		if (slot < 1 || slot > MAX_SQUADS || this.owners.computeIfAbsent(owner, id -> new OwnerSquads()).slots.putIfAbsent(slot, SquadFormation.BLOCK) != null)
			return false;
		setDirty();
		return true;
	}

	public boolean disband(UUID owner, int slot)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null || squads.slots.remove(slot) == null)
			return false;

		squads.members.values().removeIf(memberSlot -> memberSlot == slot);
		if (squads.slots.isEmpty())
			this.owners.remove(owner);
		setDirty();
		return true;
	}

	public boolean exists(UUID owner, int slot)
	{
		OwnerSquads squads = this.owners.get(owner);
		return squads != null && squads.slots.containsKey(slot);
	}

	public SquadFormation formation(UUID owner, int slot)
	{
		OwnerSquads squads = this.owners.get(owner);
		return squads == null ? SquadFormation.BLOCK : squads.slots.getOrDefault(slot, SquadFormation.BLOCK);
	}

	public boolean setFormation(UUID owner, int slot, SquadFormation formation)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null || !squads.slots.containsKey(slot) || squads.slots.put(slot, formation) == formation)
			return false;
		setDirty();
		return true;
	}

	public int slotOf(UUID owner, UUID member)
	{
		OwnerSquads squads = this.owners.get(owner);
		return squads == null ? 0 : squads.members.getOrDefault(member, 0);
	}

	public List<UUID> members(UUID owner, int slot)
	{
		OwnerSquads squads = this.owners.get(owner);
		return squads == null ? List.of() : squads.members.entrySet().stream().
				filter(entry -> entry.getValue() == slot).
				map(Map.Entry :: getKey).
				toList();
	}

	public Map<Integer, Integer> counts(ServerLevel level, UUID owner)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null)
			return Map.of();

		Map<Integer, Integer> counts = new HashMap<>();
		for (int slot : squads.slots.keySet())
			counts.put(slot, 0);
		SwarmArmy army = SwarmArmy.get(level);
		squads.members.forEach((member, slot) ->
		{
			if (army.isControlled(level, owner, member))
				counts.merge(slot, 1, Integer :: sum);
		});
		return counts;
	}

	public Map<Integer, Set<UUID>> snapshot(UUID owner)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null)
			return Map.of();

		Map<Integer, Set<UUID>> groups = new HashMap<>();
		for (int slot : squads.slots.keySet())
			groups.put(slot, new HashSet<>());
		squads.members.forEach((member, slot) -> groups.get(slot).add(member));
		groups.replaceAll((slot, members) -> Set.copyOf(members));
		return Map.copyOf(groups);
	}

	public int assign(UUID owner, int slot, Collection<? extends Entity> candidates)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null || !squads.slots.containsKey(slot))
			return 0;

		int changed = 0;
		for (Entity candidate : candidates)
		{
			if (!(candidate instanceof Mob) || !(candidate.level() instanceof ServerLevel) || !candidate.isAlive() ||
					!SwarmOwnership.isOwnedBy(candidate, owner))
				continue;
			Integer previous = squads.members.put(candidate.getUUID(), slot);
			if (previous == null || previous != slot)
				changed++;
		}
		if (changed > 0)
			setDirty();
		return changed;
	}

	public int remove(UUID owner, int slot, Collection<UUID> members)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads == null)
			return 0;

		int changed = 0;
		for (UUID member : members)
			if (squads.members.remove(member, slot))
				changed++;
		if (changed > 0)
			setDirty();
		return changed;
	}

	private void removeMember(UUID owner, UUID member)
	{
		OwnerSquads squads = this.owners.get(owner);
		if (squads != null && squads.members.remove(member) != null)
			setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag serializedOwners = new ListTag();
		for (UUID owner : this.owners.keySet())
		{
			CompoundTag ownerTag = new CompoundTag();
			ownerTag.putUUID("owner", owner);
			ListTag groups = new ListTag();
			snapshot(owner).forEach((slot, members) ->
			{
				CompoundTag group = new CompoundTag();
				group.putInt("slot", slot);
				group.putString("formation", formation(owner, slot).getSerializedName());
				ListTag ids = new ListTag();
				for (UUID member : members)
					ids.add(NbtUtils.createUUID(member));
				group.put("members", ids);
				groups.add(group);
			});
			ownerTag.put("groups", groups);
			serializedOwners.add(ownerTag);
		}
		tag.put("owners", serializedOwners);
		return tag;
	}

	static SwarmSquads load(CompoundTag tag, HolderLookup.Provider registries)
	{
		SwarmSquads data = new SwarmSquads();
		for (Tag ownerEntry : tag.getList("owners", Tag.TAG_COMPOUND))
		{
			CompoundTag ownerTag = (CompoundTag) ownerEntry;
			if (!ownerTag.hasUUID("owner"))
				continue;
			UUID owner = ownerTag.getUUID("owner");
			for (Tag groupEntry : ownerTag.getList("groups", Tag.TAG_COMPOUND))
				data.loadGroup(owner, (CompoundTag) groupEntry);
		}
		return data;
	}

	private void loadGroup(UUID owner, CompoundTag group)
	{
		int slot = group.getInt("slot");
		if (slot < 1 || slot > MAX_SQUADS)
			return;
		OwnerSquads squads = this.owners.computeIfAbsent(owner, id -> new OwnerSquads());
		squads.slots.putIfAbsent(slot, SquadFormation.read(group.getString("formation")));
		for (Tag id : group.getList("members", Tag.TAG_INT_ARRAY))
			if (id instanceof IntArrayTag array && array.size() == 4)
				squads.members.putIfAbsent(NbtUtils.loadUUID(array), slot);
	}

	private static final class OwnerSquads
	{
		private final Map<Integer, SquadFormation> slots = new HashMap<>();
		private final Map<UUID, Integer> members = new HashMap<>();
	}
}
