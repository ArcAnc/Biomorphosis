/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor.client;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SInspectTransport;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class ReceptorInspection
{
	private static @Nullable ClientLevel level;
	private static @Nullable UUID target;
	private static @Nullable S2CReceptorStatus status;
	private static long nextRequest;
	private static long received;

	private ReceptorInspection()
	{
	}

	public static void clear()
	{
		level = null;
		target = null;
		status = null;
		nextRequest = 0;
	}

	public static @Nullable S2CReceptorStatus inspect(WorldObjectSnapshot snapshot)
	{
		ClientLevel current = RenderHelper.mc().level;
		if (current != level)
		{
			clear();
			level = current;
		}
		if (current == null)
			return null;
		if (!snapshot.id().equals(target))
		{
			target = snapshot.id();
			status = null;
		}
		long now = current.getGameTime();
		if (now >= nextRequest)
		{
			nextRequest = now + 6;
			NetworkEngine.sendToServer(new C2SInspectTransport(current.dimension().location(), snapshot.id()));
		}
		return status != null && status.revision() == snapshot.revision() && now - received <= 15 ? status : null;
	}

	public static void receive(S2CReceptorStatus reply)
	{
		if (level != null && level == RenderHelper.mc().level && reply.dimension().equals(level.dimension().location()) &&
				reply.id().equals(target))
		{
			status = reply;
			received = level.getGameTime();
		}
	}
}
