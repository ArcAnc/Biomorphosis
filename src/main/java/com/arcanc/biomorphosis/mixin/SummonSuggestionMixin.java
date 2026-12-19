/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.entity.BioEntityType;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SuggestionProviders.class)
public abstract class SummonSuggestionMixin
{
	@ModifyExpressionValue(method = "lambda$static$4", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/Util;makeDescriptionId(Ljava/lang/String;Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/String;"))
	private static String biomorphosis$useEntityDescription(String original, @Local(argsOnly = true) EntityType<?> entityType)
	{
		return entityType instanceof BioEntityType<?> ? entityType.getDescriptionId() : original;
	}
}
