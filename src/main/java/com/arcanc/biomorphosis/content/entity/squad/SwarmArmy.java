/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.config.BioConfig;
import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.mutations.GenomeEffectsHolder;
import com.arcanc.biomorphosis.content.mutations.types.SwarmGeneEffectType;
import com.arcanc.biomorphosis.content.mutations.types.SwarmGeneEffectType.Modifiers;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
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

	public Budget budget(UUID owner)
	{
		return this.budget(owner, BioConfig.get().swarmControl());
	}

	private Budget budget(UUID owner, BioConfig.SwarmControl control)
	{
		Roster roster = this.owners.get(owner);
		long used = roster == null ? 0 : roster.members.values().stream().mapToLong(control :: cost).sum();
		int limit = Math.clamp((long) control.baseLimit() + this.modifiers(owner).amount(SwarmGeneEffectType.CONTROL),
				0, Integer.MAX_VALUE);
		return new Budget(used, limit);
	}

	public boolean canAcquire(UUID owner, EntityType<?> type)
	{
		BioConfig.SwarmControl control = BioConfig.get().swarmControl();
		Budget budget = this.budget(owner, control);
		return budget.used() + control.cost(EntityType.getKey(type)) <= budget.limit();
	}

	public boolean canAcquire(UUID owner, Mob mob)
	{
		Roster roster = this.owners.get(owner);
		return (roster != null && roster.members.containsKey(mob.getUUID())) || this.canAcquire(owner, mob.getType());
	}

	public void track(Mob mob, UUID owner)
	{
		Roster roster = this.owners.computeIfAbsent(owner, ignored -> new Roster());
		ResourceLocation type = EntityType.getKey(mob.getType());
		if (!type.equals(roster.members.put(mob.getUUID(), type)))
			this.setDirty();
		this.loaded.put(mob.getUUID(), mob);
		applyModifiers(mob, roster.modifiers);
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
		if (roster.members.isEmpty() && roster.modifiers.equals(Modifiers.EMPTY))
			this.owners.remove(owner);
		this.setDirty();
	}

	public static void updateGenome(ServerPlayer player, List<GenomeEffectsHolder.GeneEffectInstance> effects)
	{
		SwarmArmy army = get(player.serverLevel());
		army.updateModifiers(player.getUUID(), Modifiers.from(effects));
	}

	private void updateModifiers(UUID owner, Modifiers modifiers)
	{
		if (this.modifiers(owner).equals(modifiers))
			return;
		Roster roster = this.owners.computeIfAbsent(owner, ignored -> new Roster());
		roster.modifiers = modifiers;
		for (UUID id : roster.members.keySet())
		{
			Mob tracked = this.loaded.get(id);
			if (tracked != null && tracked.isAlive() && SwarmOwnership.isOwnedBy(tracked, owner))
				applyModifiers(tracked, modifiers);
		}
		if (roster.members.isEmpty() && modifiers.equals(Modifiers.EMPTY))
			this.owners.remove(owner);
		this.setDirty();
	}

	private Modifiers modifiers(UUID owner)
	{
		Roster roster = this.owners.get(owner);
		return roster == null ? Modifiers.EMPTY : roster.modifiers;
	}

	public static int cooldownTicks(LivingEntity caster, int base)
	{
		if (!(caster.level() instanceof ServerLevel level) || base == 0)
			return base;
		@Nullable UUID owner = SwarmOwnership.getOwner(caster).orElse(null);
		if (owner == null)
			return base;
		SwarmArmy army = get(level);
		double factor = Math.clamp(1 - army.modifiers(owner).fraction(SwarmGeneEffectType.COOLDOWN), 0.25, 3.0);
		if (army.budget(owner).overLimit())
			factor += 0.5;
		return Math.clamp(Math.round(base * factor), 1, Integer.MAX_VALUE);
	}

	public static float scaleDamage(@Nullable Entity attacker, float amount)
	{
		if (attacker == null || !(attacker.level() instanceof ServerLevel level))
			return amount;
		@Nullable UUID owner = SwarmOwnership.getOwner(attacker).orElse(null);
		return owner == null ? amount : (float) (amount * (1 + damageModifier(get(level).modifiers(owner))));
	}

	private static double damageModifier(Modifiers modifiers)
	{
		return Math.clamp(modifiers.fraction(SwarmGeneEffectType.DAMAGE), -0.95, 10);
	}

	private static void applyModifiers(Mob mob, Modifiers modifiers)
	{
		double healthFraction = mob.getHealth() / mob.getMaxHealth();
		if (setModifier(mob, Attributes.MAX_HEALTH, SwarmGeneEffectType.HEALTH,
				Math.clamp(modifiers.fraction(SwarmGeneEffectType.HEALTH), -0.95, 10), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
			mob.setHealth((float) (healthFraction * mob.getMaxHealth()));
		setModifier(mob, Attributes.ATTACK_DAMAGE, SwarmGeneEffectType.DAMAGE, damageModifier(modifiers), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		double speed = Math.clamp(modifiers.fraction(SwarmGeneEffectType.SPEED), -0.95, 10);
		setModifier(mob, Attributes.MOVEMENT_SPEED, SwarmGeneEffectType.SPEED, speed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		setModifier(mob, Attributes.FLYING_SPEED, SwarmGeneEffectType.SPEED, speed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		setModifier(mob, Attributes.KNOCKBACK_RESISTANCE, SwarmGeneEffectType.KNOCKBACK_RESISTANCE,
				Math.clamp(modifiers.fraction(SwarmGeneEffectType.KNOCKBACK_RESISTANCE), -1, 1), AttributeModifier.Operation.ADD_VALUE);
	}

	private static boolean setModifier(Mob mob, Holder<Attribute> attribute, SwarmGeneEffectType type, double amount,
									   AttributeModifier.Operation operation)
	{
		AttributeInstance instance = mob.getAttribute(attribute);
		if (instance == null)
			return false;
		ResourceLocation id = type.getId();
		if (amount == 0)
			return instance.removeModifier(id);
		AttributeModifier modifier = new AttributeModifier(id, amount, operation);
		if (modifier.equals(instance.getModifier(id)))
			return false;
		// Keep the max-health modifier through vanilla NBT loading, which also restores current health.
		instance.addOrReplacePermanentModifier(modifier);
		return true;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag owners = new ListTag();
		this.owners.forEach((owner, roster) ->
		{
			CompoundTag entry = new CompoundTag();
			entry.putUUID("owner", owner);
			if (!roster.modifiers.equals(Modifiers.EMPTY))
				entry.put("modifiers", Modifiers.CODEC.encodeStart(NbtOps.INSTANCE, roster.modifiers).getOrThrow());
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
			if (owner.contains("modifiers", Tag.TAG_COMPOUND))
				roster.modifiers = Modifiers.CODEC.parse(NbtOps.INSTANCE, owner.getCompound("modifiers")).
						result().orElse(Modifiers.EMPTY);
			for (Tag memberEntry : owner.getList("members", Tag.TAG_COMPOUND))
			{
				CompoundTag member = (CompoundTag) memberEntry;
				@Nullable ResourceLocation type = ResourceLocation.tryParse(member.getString("type"));
				if (member.hasUUID("id") && type != null)
					roster.members.put(member.getUUID("id"), type);
			}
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
		private Modifiers modifiers = Modifiers.EMPTY;
	}
}
