/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.util.Database;

import java.util.Locale;

/** Outcome of the last scheduling attempt, or a current condition that prevents dispatch. */
public enum ReceptorStatus
{
	WAITING,
	SENT,
	FILTER,
	PAUSED,
	UNCONFIGURED,
	INVALID_FILTER,
	UNLOADED,
	SEARCHING,
	NO_POWER,
	POWER_LIMIT,
	LIMIT,
	NETWORK_LIMIT,
	SOURCE,
	DESTINATION,
	EMPTY,
	NO_MATCH,
	RESERVE,
	FULL,
	STOCK,
	NO_ROUTE,
	BLOCKED,
	NO_SOURCE,
	READ_ONLY;

	public String translationKey()
	{
		return Database.GUI.Receptors.STATUS + name().toLowerCase(Locale.ROOT);
	}
}
