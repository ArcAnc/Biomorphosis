/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;
import java.util.Set;

/** A persistent reference resolved on the server for each operation. */
public interface TransportEndpoint
{
	Codec<TransportEndpoint> CODEC = Codec.lazyInitialized(() -> TransportReg.ENDPOINTS.byNameCodec().
			dispatch(TransportEndpoint :: adapter, Adapter :: codec));

	Adapter adapter();

	TransportLocation connection();

	Set<TransportResourceType<?>> resourceTypes();

	boolean available(ServerLevel level);

	/**
	 * In EXECUTE the returned resource is the actual extraction result. The caller takes
	 * ownership even if an external handler changed since simulation.
	 */
	Optional<TransportResource> extract(ServerLevel level, ResourcePredicate predicate, int limit, Action action);

	/** Returns exactly the unaccepted resource, or empty if the endpoint accepted it all. */
	Optional<TransportResource> insert(ServerLevel level, TransportResource resource, Action action);

	/** Returning resources uses the same access rules as normal insertion. */
	default Optional<TransportResource> returnResource(ServerLevel level, TransportResource resource, Action action)
	{
		return insert(level, resource, action);
	}

	interface Adapter
	{
		MapCodec<? extends TransportEndpoint> codec();
	}

	enum Action
	{
		SIMULATE,
		EXECUTE;

		public boolean simulates()
		{
			return this == SIMULATE;
		}
	}
}
