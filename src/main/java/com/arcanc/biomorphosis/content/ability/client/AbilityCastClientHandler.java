/**
 * @author ArcAnc
 * Created at: 29.07.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.util.Database;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class AbilityCastClientHandler
{
	public static final ResourceLocation PLAYER_MODEL_DUMMY_TEXTURE = Database.rl("player/abilities/0");
	private static final Map<UUID, ClientCast> ACTIVE_CASTS = new Object2ObjectOpenHashMap<>();

	private AbilityCastClientHandler()
	{
	}

	public static void start(UUID playerId, ResourceLocation abilityId, ResourceLocation animationId, long startedAt, int castTimeTicks)
	{
		ACTIVE_CASTS.put(playerId, new ClientCast(abilityId, animationId, startedAt, castTimeTicks));
	}

	public static void clear()
	{
		ACTIVE_CASTS.clear();
	}

	public static void stop(UUID playerId)
	{
		ACTIVE_CASTS.remove(playerId);
	}

	public static boolean isCasting(Player player, ResourceLocation animationId)
	{
		return getCast(player).filter(cast -> cast.animationId.equals(animationId)).isPresent();
	}

	public static Optional<ClientCast> getCast(Player player)
	{
		return getCast(player.getUUID(), player.level().getGameTime());
	}

	static Optional<ClientCast> getCast(UUID playerId, long gameTime)
	{
		ClientCast cast = ACTIVE_CASTS.get(playerId);
		if (cast != null && gameTime >= cast.startedAt + cast.castTimeTicks)
		{
			ACTIVE_CASTS.remove(playerId, cast);
			return Optional.empty();
		}
		return Optional.ofNullable(cast);
	}

	public static long castStartedAt(Player player, ResourceLocation animationId)
	{
		ClientCast cast = getCast(player).orElse(null);
		return cast != null && cast.animationId.equals(animationId) ? cast.startedAt : -1L;
	}

	public record ClientCast(ResourceLocation abilityId, ResourceLocation animationId, long startedAt, int castTimeTicks)
	{
		public float progress(long gameTime, float partialTick)
		{
			return Mth.clamp((gameTime - this.startedAt + partialTick) / Math.max(1, this.castTimeTicks), 0F, 1F);
		}
	}
}
