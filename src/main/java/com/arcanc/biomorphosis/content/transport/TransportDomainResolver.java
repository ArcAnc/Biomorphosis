/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** Install a provider on the server thread. Already launched cargo keeps its domain. */
public final class TransportDomainResolver
{
	private static final Map<MinecraftServer, Provider> PROVIDERS = new WeakHashMap<>();

	private TransportDomainResolver()
	{
	}

	@FunctionalInterface
	public interface Provider
	{
		TransportDomain resolve(ServerLevel level, BlockPos source, UUID owner);
	}

	public static void install(MinecraftServer server, Provider provider)
	{
		if (!server.isSameThread())
			throw new IllegalStateException("Transport domain registration requires the server thread");
		PROVIDERS.put(server, provider);
	}

	public static void clear(MinecraftServer server)
	{
		PROVIDERS.remove(server);
	}

	public static TransportDomain resolve(ServerLevel level, BlockPos source, Optional<UUID> owner)
	{
		MinecraftServer server = level.getServer();
		if (!server.isSameThread())
			throw new IllegalStateException("Transport domains require the server thread");
		TransportDomainResolver.Provider provider = PROVIDERS.get(server);
		return provider == null || owner.isEmpty() ? TransportDomain.forOwner(owner) : provider.resolve(level, source, owner.get());
	}
}
