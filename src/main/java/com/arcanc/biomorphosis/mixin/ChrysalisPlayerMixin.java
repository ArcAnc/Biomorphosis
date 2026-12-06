/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class ChrysalisPlayerMixin implements ChrysalisOccupant
{
	@Unique
	private static final EntityDataAccessor<Boolean> BIOMORPHOSIS_IN_CHRYSALIS =
			SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void biomorphosis$defineChrysalisState(SynchedEntityData.Builder builder, CallbackInfo ci)
	{
		builder.define(BIOMORPHOSIS_IN_CHRYSALIS, false);
	}

	@Override
	public boolean biomorphosis$isInChrysalis()
	{
		return ((Player) (Object) this).getEntityData().get(BIOMORPHOSIS_IN_CHRYSALIS);
	}

	@Override
	public void biomorphosis$setInChrysalis(boolean inChrysalis)
	{
		((Player) (Object) this).getEntityData().set(BIOMORPHOSIS_IN_CHRYSALIS, inChrysalis);
	}

	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void biomorphosis$freezeInChrysalis(Vec3 input, CallbackInfo ci)
	{
		Player player = (Player) (Object) this;
		if (!ChrysalisOccupant.isLocked(player))
			return;

		player.setDeltaMovement(Vec3.ZERO);
		ci.cancel();
	}
}
