/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SwarmArmy extends SavedData
{
	private static final String FILE_NAME = Database.MOD_ID + "_swarm_army";
	private static final Factory<SwarmArmy> FACTORY = new Factory<>(SwarmArmy :: new, SwarmArmy :: load);
	private final Map<UUID, Roster> owners = new HashMap<>();
	private final Map<UUID, Mob> loaded = new HashMap<>();

	public static SwarmArmy get(ServerLevel level)
	{
		return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_NAME);
	}

	public Budget budget(ServerLevel level, UUID owner)
	{
		return this.budget(level.registryAccess(), owner);
	}

	private Budget budget(RegistryAccess registries, UUID owner)
	{
		Roster roster = this.owners.get(owner);
		long used = roster == null ? 0 : roster.members.values().stream().mapToLong(type -> SwarmUnit.cost(registries, type)).sum();
		return new Budget(used, SwarmControlLimit.baseLimit(registries));
	}

	public boolean canAcquire(ServerLevel level, UUID owner, EntityType<?> type)
	{
		RegistryAccess registries = level.registryAccess();
		int cost = SwarmUnit.cost(registries, EntityType.getKey(type));
		if (cost == 0)
			return false;
		Budget budget = this.budget(registries, owner);
		return budget.used() + cost <= budget.limit();
	}

	public boolean canAcquire(UUID owner, Mob mob)
	{
		return mob.level() instanceof ServerLevel level && SwarmUnit.allows(level, mob.getType()) &&
				(this.isControlled(level, owner, mob.getUUID()) || this.canAcquire(level, owner, mob.getType()));
	}

	boolean isControlled(ServerLevel level, UUID owner, UUID member)
	{
		@Nullable Roster roster = this.owners.get(owner);
		@Nullable ResourceLocation type = roster == null ? null : roster.members.get(member);
		return type != null && SwarmUnit.cost(level.registryAccess(), type) > 0;
	}

	public void track(Mob mob, UUID owner)
	{
		Roster roster = this.owners.computeIfAbsent(owner, ignored -> new Roster());
		ResourceLocation type = EntityType.getKey(mob.getType());
		if (!type.equals(roster.members.put(mob.getUUID(), type)))
			this.setDirty();
		this.loaded.put(mob.getUUID(), mob);
		removeLegacyModifiers(mob);
	}

	public void removed(Mob mob, UUID owner, Entity.RemovalReason reason)
	{
		if (this.loaded.remove(mob.getUUID(), mob) && reason.shouldDestroy())
			this.release(owner, mob.getUUID());
	}

	public void release(UUID owner, UUID member)
	{
		Roster roster = this.owners.get(owner);
		if (roster == null || roster.members.remove(member) == null)
			return;
		if (roster.members.isEmpty())
			this.owners.remove(owner);
		this.setDirty();
	}

	public static int cooldownTicks(LivingEntity caster, int base)
	{
		if (!(caster.level() instanceof ServerLevel level) || base == 0)
			return base;
		@Nullable UUID owner = SwarmOwnership.getOwner(caster).orElse(null);
		if (owner == null)
			return base;
		return get(level).budget(level, owner).overLimit() ? Math.clamp(Math.round(base * 1.5), 1, Integer.MAX_VALUE) : base;
	}

	private static void removeLegacyModifiers(Mob mob)
	{
		float healthFraction = mob.getHealth() / mob.getMaxHealth();
		if (removeLegacyModifier(mob, Attributes.MAX_HEALTH, "swarm_health"))
			mob.setHealth(healthFraction * mob.getMaxHealth());
		removeLegacyModifier(mob, Attributes.ATTACK_DAMAGE, "swarm_damage");
		removeLegacyModifier(mob, Attributes.MOVEMENT_SPEED, "swarm_speed");
		removeLegacyModifier(mob, Attributes.FLYING_SPEED, "swarm_speed");
		removeLegacyModifier(mob, Attributes.KNOCKBACK_RESISTANCE, "swarm_knockback_resistance");
	}

	private static boolean removeLegacyModifier(Mob mob, Holder<Attribute> attribute, String id)
	{
		AttributeInstance instance = mob.getAttribute(attribute);
		return instance != null && instance.removeModifier(Database.rl(id));
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag owners = new ListTag();
		this.owners.forEach((owner, roster) ->
		{
			CompoundTag entry = new CompoundTag();
			entry.putUUID("owner", owner);
			ListTag members = new ListTag();
			roster.members.forEach((id, type) ->
			{
				CompoundTag member = new CompoundTag();
				member.putUUID("id", id);
				member.putString("type", type.toString());
				members.add(member);
			});
			entry.put("members", members);
			owners.add(entry);
		});
		tag.put("owners", owners);
		return tag;
	}

	static SwarmArmy load(CompoundTag tag, HolderLookup.Provider registries)
	{
		SwarmArmy army = new SwarmArmy();
		for (Tag entry : tag.getList("owners", Tag.TAG_COMPOUND))
		{
			CompoundTag owner = (CompoundTag) entry;
			if (!owner.hasUUID("owner"))
				continue;
			Roster roster = new Roster();
			for (Tag memberEntry : owner.getList("members", Tag.TAG_COMPOUND))
			{
				CompoundTag member = (CompoundTag) memberEntry;
				@Nullable ResourceLocation type = ResourceLocation.tryParse(member.getString("type"));
				if (member.hasUUID("id") && type != null)
					roster.members.put(member.getUUID("id"), type);
			}
			if (!roster.members.isEmpty())
				army.owners.put(owner.getUUID("owner"), roster);
		}
		return army;
	}

	public record Budget(long used, int limit)
	{
		public boolean overLimit()
		{
			return this.used > this.limit;
		}
	}

	private static final class Roster
	{
		private final Map<UUID, ResourceLocation> members = new HashMap<>();
	}
}
