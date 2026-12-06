/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.mutations;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChrysalis;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public interface ChrysalisOccupant
{
	boolean biomorphosis$isInChrysalis();

	void biomorphosis$setInChrysalis(boolean inChrysalis);

	static boolean isLocked(@Nullable Player player)
	{
		if (!(player instanceof ChrysalisOccupant occupant) || !player.isAlive())
			return false;
		if (occupant.biomorphosis$isInChrysalis())
			return true;
		
		return player instanceof ServerPlayer serverPlayer &&
				serverPlayer.serverLevel().getBlockEntity(player.blockPosition()) instanceof MultiblockChrysalis chrysalis &&
				chrysalis.isMutating(player);
	}
}
