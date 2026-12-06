/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin.client;

import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class ChrysalisMouseInputMixin
{
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void biomorphosis$disableChrysalisLook(CallbackInfo ci)
	{
		if (ChrysalisOccupant.isLocked(this.minecraft.player))
			ci.cancel();
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void biomorphosis$disableChrysalisHotbarScroll(CallbackInfo ci)
	{
		if (this.minecraft.screen == null && ChrysalisOccupant.isLocked(this.minecraft.player))
			ci.cancel();
	}
}
