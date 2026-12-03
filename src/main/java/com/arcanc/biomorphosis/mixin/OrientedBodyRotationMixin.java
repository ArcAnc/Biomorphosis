/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.entity.hitbox.IOrientedHitbox;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BodyRotationControl.class)
public abstract class OrientedBodyRotationMixin
{
	@WrapOperation(method = {"clientTick", "rotateBodyIfNecessary", "rotateHeadTowardsFront"}, at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/Mob;yBodyRot:F", opcode = Opcodes.PUTFIELD), require = 3)
	private void biomorphosis$applyBodyTurn(Mob mob, float yaw, Operation<Void> original)
	{
		if (mob instanceof IOrientedHitbox)
			mob.setYBodyRot(yaw);
		else
			original.call(mob, yaw);
	}
}
