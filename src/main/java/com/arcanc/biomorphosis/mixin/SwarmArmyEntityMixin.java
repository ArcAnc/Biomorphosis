/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.squad.SwarmArmy;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class SwarmArmyEntityMixin
{
	@Shadow
	private EntityInLevelCallback levelCallback;

	@Inject(method = "setLevelCallback", at = @At("TAIL"))
	private void biomorphosis$trackOwnedMob(EntityInLevelCallback callback, CallbackInfo ci)
	{
		// A real callback is installed only after the level accepts the entity UUID.
		if (callback == EntityInLevelCallback.NULL || !((Object) this instanceof Mob mob) || !(mob.level() instanceof ServerLevel level))
			return;
		SwarmOwnership.getStoredOwner(mob).ifPresent(owner ->
		{
			if (mob.isAlive())
				SwarmArmy.get(level).track(mob, owner);
			else
				SwarmArmy.get(level).release(owner, mob.getUUID());
		});
	}

	@Inject(method = "setRemoved", at = @At("HEAD"))
	private void biomorphosis$removeOwnedMob(Entity.RemovalReason reason, CallbackInfo ci)
	{
		if (this.levelCallback != EntityInLevelCallback.NULL && (Object) this instanceof Mob mob &&
				mob.level() instanceof ServerLevel level && !mob.isRemoved())
			SwarmOwnership.getStoredOwner(mob).ifPresent(owner ->
			{
				SwarmArmy.get(level).removed(mob, owner, reason);
				if (reason.shouldDestroy())
					SwarmSquads.removeFromExistingData(level, owner, mob.getUUID());
			});
	}
}
