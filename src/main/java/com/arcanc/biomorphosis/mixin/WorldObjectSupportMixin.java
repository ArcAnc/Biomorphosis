/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.worldobject.WorldObjectEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class WorldObjectSupportMixin
{
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void biomorphosis$changedSupport(BlockPos position, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> callback)
	{
		if (callback.getReturnValue() != null && ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level &&
				level.getServer().isSameThread())
			WorldObjectEvents.blockChanged(level, position);
	}
}
