/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class SquadEntityPushMixin
{
	@Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
	private void biomorphosis$avoidSquadGridlock(Entity other, CallbackInfo callback)
	{
		if ((Object) this instanceof Mob mob && other instanceof Mob squadmate && mob.level() instanceof ServerLevel level &&
				(mob.getNavigation().isInProgress() || squadmate.getNavigation().isInProgress()))
		{
			SquadOrders.Order order = SquadOrders.resolve(level, mob);
			if (order != null && order.travelling() && order == SquadOrders.resolve(level, squadmate))
				callback.cancel();
		}
	}
}
