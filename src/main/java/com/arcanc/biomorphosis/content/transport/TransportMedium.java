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
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/** Medium behavior runs on the server thread. Planning never consumes the cargo. */
public interface TransportMedium<S extends TransportMedium.State>
{
	MapCodec<S> stateCodec();

	boolean canSend(ServerLevel level, TransportCargo cargo, Launch launch);

	Optional<S> begin(ServerLevel level, TransportCargo cargo, Launch launch);

	Step<S> advance(ServerLevel level, TransportCargo cargo, S state);

	/** Supplies at most limit potential contacts for a later interaction pass. */
	List<? extends Contact> contacts(ServerLevel level, TransportCargo cargo, Step<S> step, int limit);

	default Optional<TransportCargo> start(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		if (cargo.movement().isPresent() || !cargo.position().isAvailable(level) || !canSend(level, cargo, launch))
			return Optional.empty();
		return begin(level, cargo, launch).map(state ->
		{
			if (state.medium() != this)
				throw new IllegalStateException("Movement state belongs to another medium");
			return cargo.withMovement(state);
		});
	}

	default TransportCargo finish(TransportCargo cargo)
	{
		return cargo.withoutMovement();
	}

	default TransportCargo cancel(TransportCargo cargo)
	{
		return cargo.withoutMovement();
	}

	/** The owner replaces the original cargo only after the receiving medium accepts it. */
	default Optional<TransportCargo> handOff(ServerLevel level, TransportCargo cargo, TransportMedium<?> target, Launch launch)
	{
		if (cargo.movement().filter(state -> state.medium() == this).isEmpty())
			return Optional.empty();
		return target.start(level, finish(cargo), launch);
	}

	interface State
	{
		Codec<State> CODEC = Codec.lazyInitialized(() -> TransportReg.MEDIA.byNameCodec().
				dispatch(State :: medium, TransportMedium :: stateCodec));

		TransportMedium<?> medium();
	}

	interface Contact
	{
		TransportLocation position();
	}

	record Launch(Optional<TransportEndpoint> recipient, Vec3 direction)
	{
		public Launch
		{
			if (!TransportLocation.valid(direction))
				throw new IllegalArgumentException("Invalid launch direction");
		}
	}

	/** Ordered sweep in the cargo's dimension, including the initial and final positions. */
	record Step<S extends State>(S state, List<Vec3> sweep, boolean arrived)
	{
		public Step
		{
			if (sweep.isEmpty() || sweep.size() > 64 || !sweep.stream().allMatch(TransportLocation :: valid))
				throw new IllegalArgumentException("A movement step needs 1 to 64 finite sweep points");
			sweep = List.copyOf(sweep);
		}
	}
}
