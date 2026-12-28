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
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** An owned cargo value. Changes replace the authoritative record for its UUID. */
public record TransportCargo(UUID id, TransportResource resource, Origin origin, Optional<TransportEndpoint> recipient,
							 TransportLocation position, int priority, boolean returning, List<Checkpoint> history,
							 Optional<TransportMedium.State> movement, List<Exposure> exposures)
{
	private static final int MAX_EXPOSURES = 16;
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
			TransportMedium.State.CODEC.optionalFieldOf("movement").forGetter(TransportCargo :: movement),
			Exposure.CODEC.sizeLimitedListOf(MAX_EXPOSURES).optionalFieldOf("exposures", List.of()).forGetter(TransportCargo :: exposures)).
			apply(instance, TransportCargo :: new));
	public static final StreamCodec<RegistryFriendlyByteBuf, TransportCargo> STREAM_CODEC =
			ByteBufCodecs.fromCodecWithRegistries(CODEC);

	public TransportCargo
	{
		if (history.size() > MAX_HISTORY)
			throw new IllegalArgumentException("Too many cargo history entries");
		history = List.copyOf(history);
		if (exposures.size() > MAX_EXPOSURES)
			throw new IllegalArgumentException("Too many cargo exposures");
		exposures = List.copyOf(exposures);
	}

	public TransportCargo(UUID id, TransportResource resource, Origin origin, Optional<TransportEndpoint> recipient,
						  TransportLocation position, int priority, boolean returning, List<Checkpoint> history,
						  Optional<TransportMedium.State> movement)
	{
		this(id, resource, origin, recipient, position, priority, returning, history, movement, List.of());
	}

	/** Preserve treatment of a remainder, but never apply it to a new variant or newly merged material. */
	public TransportCargo revise(TransportResource resource, Optional<TransportEndpoint> recipient, TransportLocation position,
								 boolean returning, Optional<TransportMedium.State> movement)
	{
		boolean retain = resource == this.resource || resource.amount() <= this.resource.amount() && this.resource.sameVariant(resource);
		return new TransportCargo(this.id, resource, this.origin, recipient, position, this.priority, returning, this.history,
				movement, retain ? this.exposures : List.of());
	}

	public Optional<Exposure> exposure(ResourceLocation reaction)
	{
		return this.exposures.stream().filter(entry -> entry.reaction().equals(reaction)).findFirst();
	}

	/** Only one observation per reaction and tick, even across adjoining blocks or a reload. */
	public Optional<Exposure> sampleExposure(ResourceLocation reaction, long now, int threshold, double decay)
	{
		TransportCargo.Exposure previous = exposure(reaction).orElse(null);
		if (previous != null)
			return previous.tick() == now ? Optional.empty() : Optional.of(previous.sample(now, threshold, decay));
		if (this.exposures.size() == MAX_EXPOSURES && this.exposures.getFirst().tick() == now)
			return Optional.empty();
		return Optional.of(new Exposure(reaction, 1, now));
	}

	public TransportCargo withExposure(Exposure sample)
	{
		ArrayList<TransportCargo.Exposure> updated = new ArrayList<>(this.exposures);
		updated.removeIf(entry -> entry.reaction().equals(sample.reaction()));
		if (updated.size() == MAX_EXPOSURES)
			updated.removeFirst();
		updated.add(sample);
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position, this.priority,
				this.returning, this.history, this.movement, updated);
	}

	public record Exposure(ResourceLocation reaction, double stored, long tick)
	{
		private static final Codec<Exposure> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("reaction").forGetter(Exposure :: reaction),
				Codec.doubleRange(0, 72000).fieldOf("stored").forGetter(Exposure :: stored),
				Codec.LONG.fieldOf("tick").forGetter(Exposure :: tick)).
				apply(instance, Exposure :: new));

		public double remaining(long now, double decay)
		{
			return Math.max(0, this.stored - Math.max(0L, now - this.tick) * decay);
		}

		public Exposure sample(long now, int threshold, double decay)
		{
			if (now == this.tick)
				return this;
			return new Exposure(this.reaction, Math.min(threshold, remaining(now - 1, decay) + 1), now);
		}
	}

	public static TransportCargo create(TransportResource resource, Origin origin, Optional<TransportEndpoint> recipient, int priority)
	{
		return new TransportCargo(UUID.randomUUID(), resource, origin, recipient, origin.position(), priority, false,
				List.of(), Optional.empty());
	}

	public TransportCargo withMovement(TransportMedium.State state)
	{
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position, this.priority,
				this.returning, this.history, Optional.of(state), this.exposures);
	}

	public TransportCargo withoutMovement()
	{
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position, this.priority,
				this.returning, this.history, Optional.empty(), this.exposures);
	}

	/** Records a return waypoint without discarding older history when the limit is reached. */
	public Optional<TransportCargo> rememberPosition()
	{
		if (this.history.size() == MAX_HISTORY)
			return Optional.empty();
		List<Checkpoint> checkpoints = new ArrayList<>(this.history);
		checkpoints.add(new Checkpoint(this.position, this.movement));
		return Optional.of(new TransportCargo(this.id, this.resource, this.origin, this.recipient, this.position,
				this.priority, this.returning, checkpoints, this.movement, this.exposures));
	}

	public TransportCargo advanced(TransportMedium.Step<?> step)
	{
		if (this.movement.filter(state -> state.medium() == step.state().medium()).isEmpty() ||
				!this.position.position().equals(step.sweep().getFirst()))
			throw new IllegalArgumentException("Movement step does not start at this cargo");
		TransportLocation end = new TransportLocation(this.position.dimension(), step.sweep().getLast());
		return new TransportCargo(this.id, this.resource, this.origin, this.recipient, end, this.priority,
				this.returning, this.history, Optional.of(step.state()), this.exposures);
	}

	public record Origin(TransportLocation position, Optional<TransportEndpoint> endpoint, Optional<UUID> owner, TransportDomain domain)
	{
		public Origin(TransportLocation position, Optional<TransportEndpoint> endpoint, Optional<UUID> owner)
		{
			this(position, endpoint, owner, TransportDomain.forOwner(owner));
		}

		public Origin(TransportLocation position, Optional<TransportEndpoint> endpoint)
		{
			this(position, endpoint, Optional.empty());
		}

		private static final Codec<Origin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				TransportLocation.CODEC.fieldOf("position").forGetter(Origin :: position),
				TransportEndpoint.CODEC.optionalFieldOf("endpoint").forGetter(Origin :: endpoint),
				UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Origin :: owner),
				TransportDomain.CODEC.optionalFieldOf("domain").forGetter(origin -> Optional.of(origin.domain()))).
				apply(instance, (position, endpoint, owner, domain) ->
						new Origin(position, endpoint, owner, domain.orElseGet(() -> TransportDomain.forOwner(owner)))));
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
