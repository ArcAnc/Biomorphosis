/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity;

import com.arcanc.biomorphosis.content.entity.squad.SwarmArmy;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import com.arcanc.biomorphosis.content.entity.squad.SwarmUnit;
import com.arcanc.biomorphosis.content.registration.Registration;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public final class SwarmOwnership
{
	private SwarmOwnership()
	{
	}

	public static boolean assignOwner(Mob mob, UUID owner)
	{
		if (!(mob.level() instanceof ServerLevel level) || !mob.isAlive() || !SwarmUnit.allows(level, mob.getType()))
			return false;
		@Nullable UUID previous = getOwner(mob).orElse(null);
		if (owner.equals(previous))
			return true;
		SwarmArmy army = SwarmArmy.get(level);
		if (!army.canAcquire(owner, mob))
			return false;
		if (previous != null)
		{
			army.release(previous, mob.getUUID());
			SwarmSquads.removeFromExistingData(level, previous, mob.getUUID());
		}
		mob.setData(Registration.DataAttachmentsReg.SWARM_OWNER, owner);
		mob.setPersistenceRequired();
		if (mob.isAddedToLevel())
			army.track(mob, owner);
		return true;
	}

	public static Optional<UUID> getOwner(Entity entity)
	{
		return getStoredOwner(entity).filter(owner -> SwarmUnit.allows(entity.level(), entity.getType()));
	}

	public static Optional<UUID> getStoredOwner(Entity entity)
	{
		return entity.getExistingData(Registration.DataAttachmentsReg.SWARM_OWNER);
	}

	public static boolean isOwnedBy(Entity entity, UUID owner)
	{
		return getOwner(entity).filter(owner :: equals).isPresent();
	}

	public static boolean protects(@Nullable Entity attacker, Entity target)
	{
		return attacker != null && getOwner(attacker).
				filter(owner -> owner.equals(target.getUUID()) || isOwnedBy(target, owner)).
				isPresent();
	}
}
