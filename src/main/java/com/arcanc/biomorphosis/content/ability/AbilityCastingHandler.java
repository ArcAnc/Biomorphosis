/**
 * @author ArcAnc
 * Created at: 29.07.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability;

import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class AbilityCastingHandler
{
	private AbilityCastingHandler()
	{
	}

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(AbilityCastingHandler :: serverTick);
		NeoForge.EVENT_BUS.addListener(AbilityCastingHandler :: entityTick);
		NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> cancel(event.getEntity()));
		NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> cancel(event.getEntity()));
	}

	private static void entityTick(EntityTickEvent.Post event)
	{
		if (event.getEntity() instanceof LivingEntity caster && caster.level() instanceof ServerLevel level &&
				caster.hasData(DataAttachmentsReg.MOB_ABILITY_CASTS))
			MobAbilityCaster.of(caster).tick(level, caster);
	}

	private static void cancel(Entity entity)
	{
		if (entity instanceof LivingEntity caster && caster.level() instanceof ServerLevel &&
				caster.hasData(DataAttachmentsReg.MOB_ABILITY_CASTS))
			MobAbilityCaster.of(caster).cancel(caster);
	}

	private static void serverTick(ServerTickEvent.Post event)
	{
		for (ServerPlayer player : event.getServer().getPlayerList().getPlayers())
		{
			AbilityCastingState state = player.getData(DataAttachmentsReg.ABILITY_CASTING);
			if (!state.isCasting())
				continue;

			IAbility ability = state.abilityId().flatMap(AbilityHelper :: getAbility).orElse(null);
			if (ability == null)
			{
				AbilityHelper.cancelCast(player, state);
				continue;
			}

			AbilityActivationContext context = new AbilityActivationContext(player, state.slot(), ability);
			if (player.isDeadOrDying() || !ability.getType().value().canContinueCasting(context))
			{
				AbilityHelper.cancelCast(player, state);
				continue;
			}

			long gameTime = player.level().getGameTime();
			if (gameTime >= state.completesAt())
				AbilityHelper.completeCast(player, state, ability);
		}
	}
}
