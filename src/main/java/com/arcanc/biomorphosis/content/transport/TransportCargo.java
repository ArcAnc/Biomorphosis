/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** An owned cargo value. Changes replace the authoritative record for its UUID. */
public record TransportCargo(UUID id, TransportResource resource, Origin origin, Optional<TransportEndpoint> recipient,
							 TransportLocation position, int priority, boolean returning, List<Checkpoint> history,
							 Optional<TransportMedium.State> movement)
{
	public static final int MAX_HISTORY = 256;
	public static final Codec<TransportCargo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(TransportCargo :: id),
			TransportResource.CODEC.fieldOf("resource").forGetter(TransportCargo :: resource),
			Origin.CODEC.fieldOf("origin").forGetter(TransportCargo :: origin),
			TransportEndpoint.CODEC.optionalFieldOf("recipient").forGetter(TransportCargo :: recipient),
			TransportLocation.CODEC.fieldOf("position").forGetter(TransportCargo :: position),
			Codec.INT.optionalFieldOf("priority", 0).forGetter(TransportCargo :: priority),
			Codec.BOOL.optionalFieldOf("returning", false).forGetter(TransportCargo :: returning),
			Checkpoint.CODEC.listOf(0, MAX_HISTORY).optionalFieldOf("history", List.of()).forGetter(TransportCargo :: history),
			TransportMedium.State.CODEC.optionalFieldOf("movement").forGetter(TransportCargo :: movement)).
			apply(instance, TransportCargo :: new));
	public static final StreamCodec<RegistryFriendlyByteBuf, TransportCargo> STREAM_CODEC =
			ByteBufCodecs.fromCodecWithRegistries(CODEC);

	public TransportCargo
	{
		if (history.size() > MAX_HISTORY)
			throw new IllegalArgumentException("Too many cargo history entries");
		history = List.copyOf(history);
	}

	public static TransportCargo create(TransportResource resource, Origin origin, Optional<TransportEndpoint> recipient, int priority)
	{
		return new TransportCargo(UUID.randomUUID(), resource, origin, recipient, origin.position(), priority, false,
				List.of(), Optional.empty());
	}

	public TransportCargo withMovement(TransportMedium.State state)
	{
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position, this.priority,
				this.returning, this.history, Optional.of(state));
	}

	public TransportCargo withoutMovement()
	{
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position, this.priority,
				this.returning, this.history, Optional.empty());
	}

	/** Records a return waypoint without discarding older history when the limit is reached. */
	public Optional<TransportCargo> rememberPosition()
	{
		if (this.history.size() == MAX_HISTORY)
			return Optional.empty();
		List<Checkpoint> checkpoints = new ArrayList<>(this.history);
		checkpoints.add(new Checkpoint(this.position, this.movement));
		return Optional.of(new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position,
				this.priority, this.returning, checkpoints, this.movement));
	}

	public TransportCargo advanced(TransportMedium.Step<?> step)
	{
		if (this.movement.filter(state -> state.medium() == step.state().medium()).isEmpty() ||
				!this.position.position().equals(step.sweep().getFirst()))
			throw new IllegalArgumentException("Movement step does not start at this cargo");
		TransportLocation end = new TransportLocation(this.position.dimension(), step.sweep().getLast());
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, end, this.priority,
				this.returning, this.history, Optional.of(step.state()));
	}

	public record Origin(TransportLocation position, Optional<TransportEndpoint> endpoint)
	{
		private static final Codec<Origin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				TransportLocation.CODEC.fieldOf("position").forGetter(Origin :: position),
				TransportEndpoint.CODEC.optionalFieldOf("endpoint").forGetter(Origin :: endpoint)).
				apply(instance, Origin :: new));
	}

	/** The medium can preserve the exact traversed section and orientation in this snapshot. */
	public record Checkpoint(TransportLocation position, Optional<TransportMedium.State> movement)
	{
		private static final Codec<Checkpoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				TransportLocation.CODEC.fieldOf("position").forGetter(Checkpoint :: position),
				TransportMedium.State.CODEC.optionalFieldOf("movement").forGetter(Checkpoint :: movement)).
				apply(instance, Checkpoint :: new));
	}
}
