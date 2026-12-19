/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin.client;

import com.arcanc.biomorphosis.util.Database;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Options;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(Options.class)
public abstract class OptionsKeyMappingMixin
{
	@ModifyExpressionValue(method = "load(Z)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/Options;dataFix(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"))
	private CompoundTag biomorphosis$restoreKeyMappings(CompoundTag options)
	{
		for (String oldName : Set.copyOf(options.getAllKeys()))
		{
			String name = Database.HotKeys.normalizeOptionName(oldName);
			if (!name.equals(oldName) && !options.contains(name) && options.contains(oldName, Tag.TAG_STRING))
				options.putString(name, options.getString(oldName));
		}
		return options;
	}
}
