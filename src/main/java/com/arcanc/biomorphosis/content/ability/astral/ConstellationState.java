/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.astral;

import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record ConstellationState(List<Member> members, long expiresAt, long pulseAt)
{
	public static final int RANGE = 24;
	private static final int KEEP_RANGE = 32;
	private static final int MAX_MEMBERS = 5;
	private static final int DURATION = 300;

	public static final ConstellationState EMPTY = new ConstellationState(List.of(), 0, -1);
	public static final StreamCodec<RegistryFriendlyByteBuf, ConstellationState> STREAM_CODEC = StreamCodec.composite(
			Member.CODEC.apply(ByteBufCodecs.list(MAX_MEMBERS)), ConstellationState :: members,
			ByteBufCodecs.VAR_LONG, ConstellationState :: expiresAt,
			ByteBufCodecs.VAR_LONG, ConstellationState :: pulseAt,
			ConstellationState :: new);

	public ConstellationState
	{
		members = List.copyOf(members);
	}

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(ConstellationState :: tick);
		NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> clear(event.getEntity()));
		NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> clear(event.getEntity()));
	}

	public static boolean cast(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin)
	{
		if (!(caster.level() instanceof ServerLevel level) || !origin.ownerId().equals(caster.getUUID()) || origin.copy() ||
				!AstralAbilityType.canAffect(caster, target) || caster.distanceToSqr(target) > RANGE * RANGE)
			return false;

		List<Member> selected = new ArrayList<>(MAX_MEMBERS);
		selected.add(new Member(target));
		List<LivingEntity> enemies = AstralAbilityType.nearbyEnemies(caster, RANGE);
		enemies.sort(Comparator.comparingDouble(target :: distanceToSqr));
		for (LivingEntity enemy : enemies)
		{
			if (enemy != target && AstralAbilityType.visible(caster, enemy))
				selected.add(new Member(enemy));
			if (selected.size() == MAX_MEMBERS)
				break;
		}
		caster.setData(DataAttachmentsReg.CONSTELLATION, new ConstellationState(selected, level.getGameTime() + DURATION, -1));
		return true;
	}

	private static void tick(EntityTickEvent.Post event)
	{
		if (event.getEntity() instanceof LivingEntity caster && caster.level() instanceof ServerLevel level &&
				caster.hasData(DataAttachmentsReg.CONSTELLATION))
			current(level, caster);
	}

	private static void clear(Entity caster)
	{
		if (caster.level() instanceof ServerLevel && caster.hasData(DataAttachmentsReg.CONSTELLATION))
			caster.removeData(DataAttachmentsReg.CONSTELLATION);
	}

	private static ConstellationState current(ServerLevel level, LivingEntity caster)
	{
		ConstellationState state = caster.getData(DataAttachmentsReg.CONSTELLATION);
		if (!caster.isAlive() || level.getGameTime() >= state.expiresAt)
		{
			clear(caster);
			return EMPTY;
		}

		@Nullable List<Member> remaining = null;
		for (Member member : state.members)
		{
			@Nullable LivingEntity entity = member.resolve(level);
			if (entity != null && caster.distanceToSqr(entity) <= KEEP_RANGE * KEEP_RANGE && AstralAbilityType.canAffect(caster, entity))
				continue;
			if (remaining == null)
				remaining = new ArrayList<>(state.members);
			remaining.remove(member);
		}
		if (remaining == null)
			return state;
		if (remaining.isEmpty())
		{
			clear(caster);
			return EMPTY;
		}

		ConstellationState updated = new ConstellationState(remaining, state.expiresAt, state.pulseAt);
		caster.setData(DataAttachmentsReg.CONSTELLATION, updated);
		return updated;
	}

	public boolean contains(LivingEntity entity)
	{
		return this.members.contains(new Member(entity));
	}

	public static boolean spread(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin,
								 AstralAbilityType.TargetEffect effect)
	{
		if (!(caster.level() instanceof ServerLevel level) || !origin.ownerId().equals(caster.getUUID()))
			return false;
		if (origin.copy() || !caster.hasData(DataAttachmentsReg.CONSTELLATION))
			return effect.apply(caster, target, origin);

		ConstellationState state = current(level, caster);
		if (state.members.size() < 2 || !state.contains(target))
			return effect.apply(caster, target, origin);

		caster.setData(DataAttachmentsReg.CONSTELLATION, new ConstellationState(state.members, state.expiresAt, level.getGameTime()));
		boolean success = effect.apply(caster, target, origin);
		AbilityCastOrigin copy = origin.derivative();
		for (Member member : state.members)
		{
			@Nullable LivingEntity other = member.resolve(level);
			if (other != null && other != target)
				success |= effect.apply(caster, other, copy);
		}
		return success;
	}

	public record Member(int entityId, UUID uuid)
	{
		private static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Member :: entityId, UUIDUtil.STREAM_CODEC, Member :: uuid, Member :: new);

		private Member(LivingEntity entity)
		{
			this(entity.getId(), entity.getUUID());
		}

		public @Nullable LivingEntity resolve(Level level)
		{
			return level.getEntity(this.entityId) instanceof LivingEntity entity && entity.getUUID().equals(this.uuid) ? entity : null;
		}
	}
}
