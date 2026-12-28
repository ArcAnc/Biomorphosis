/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public record ReceptorSettings(Optional<BlockTransportEndpoint> source, Optional<BlockTransportEndpoint> recipient,
							   Optional<ResourceLocation> predicate, List<Optional<TransportResource>> samples,
							   ReceptorFilterRules rules,
							   int amount, int interval, int priority, int stock, Direction direction,
							   boolean deny, List<BlockTransportEndpoint> sources, Extraction extraction)
{
	public static final int MAX_SOURCES = 16;
	public static final int MAX_SAMPLES = 9;
	public static final ReceptorSettings DEFAULT = new ReceptorSettings(Optional.empty(), Optional.empty(), Optional.empty(),
			List.of(), 4, 20, 0, 0, Direction.BOTH, false, List.of());
	private static final Codec<BlockTransportEndpoint> ENDPOINT = TransportEndpoint.CODEC.comapFlatMap(endpoint ->
			endpoint instanceof BlockTransportEndpoint block ? DataResult.success(block) :
					DataResult.error(() -> "Receptors require a vessel terminal on a block face"), endpoint -> endpoint);
	public static final MapCodec<ReceptorSettings> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			ENDPOINT.optionalFieldOf("source").forGetter(ReceptorSettings :: source),
			ENDPOINT.optionalFieldOf("recipient").forGetter(ReceptorSettings :: recipient),
			ResourceLocation.CODEC.optionalFieldOf("predicate").forGetter(ReceptorSettings :: predicate),
			TransportResource.CODEC.optionalFieldOf("sample").forGetter(settings -> Optional.<TransportResource>empty()),
			TransportResource.CODEC.optionalFieldOf("resource").codec().sizeLimitedListOf(MAX_SAMPLES).
					optionalFieldOf("samples", List.of()).forGetter(ReceptorSettings :: samples),
			ReceptorFilterRules.CODEC.optionalFieldOf("filter_rules", ReceptorFilterRules.EMPTY).forGetter(ReceptorSettings :: rules),
			Codec.intRange(1, 64000).optionalFieldOf("amount", 4).forGetter(ReceptorSettings :: amount),
			Codec.intRange(1, 1200).optionalFieldOf("interval", 20).forGetter(ReceptorSettings :: interval),
			Codec.intRange(-1000, 1000).optionalFieldOf("priority", 0).forGetter(ReceptorSettings :: priority),
			Codec.intRange(0, 64000).optionalFieldOf("stock", 0).forGetter(ReceptorSettings :: stock),
			Direction.CODEC.optionalFieldOf("direction", Direction.BOTH).forGetter(ReceptorSettings :: direction),
			Codec.BOOL.optionalFieldOf("deny", false).forGetter(ReceptorSettings :: deny),
			ENDPOINT.sizeLimitedListOf(MAX_SOURCES).optionalFieldOf("sources", List.of()).forGetter(ReceptorSettings :: sources),
			Extraction.CODEC.optionalFieldOf("extraction", Extraction.FIRST).forGetter(ReceptorSettings :: extraction)).
			apply(instance, (source, recipient, predicate, legacy, samples, rules, amount, interval, priority, stock, direction, deny, sources, extraction) ->
					new ReceptorSettings(source, recipient, predicate, samples.isEmpty() && legacy.isPresent() ? List.of(legacy) : samples,
							rules, amount, interval, priority, stock, direction, deny, sources, extraction)));

	public ReceptorSettings(Optional<BlockTransportEndpoint> source, Optional<BlockTransportEndpoint> recipient,
							Optional<ResourceLocation> predicate, List<Optional<TransportResource>> samples, ReceptorFilterRules rules,
							int amount, int interval, int priority, int stock, Direction direction, boolean deny, List<BlockTransportEndpoint> sources)
	{
		this(source, recipient, predicate, samples, rules, amount, interval, priority, stock, direction, deny, sources, Extraction.FIRST);
	}

	public ReceptorSettings(Optional<BlockTransportEndpoint> source, Optional<BlockTransportEndpoint> recipient,
							Optional<ResourceLocation> predicate, List<Optional<TransportResource>> samples, int amount,
							int interval, int priority, int stock, Direction direction, boolean deny, List<BlockTransportEndpoint> sources)
	{
		this(source, recipient, predicate, samples, ReceptorFilterRules.EMPTY, amount, interval, priority, stock, direction, deny, sources);
	}

	public ReceptorSettings
	{
		samples = List.copyOf(samples);
		sources = List.copyOf(sources);
		if (amount < 1 || amount > 64000 || interval < 1 || interval > 1200 || priority < -1000 || priority > 1000 ||
				stock < 0 || stock > 64000 || sources.size() > MAX_SOURCES || samples.size() > MAX_SAMPLES)
			throw new IllegalArgumentException("Receptor settings out of range");
		int size = samples.size();
		while (size > 0 && samples.get(size - 1).isEmpty())
			size--;
		samples = samples.subList(0, size);
	}

	public Optional<TransportResource> sample(int slot)
	{
		return slot < this.samples.size() ? this.samples.get(slot) : Optional.empty();
	}

	public Stream<TransportResource> sampleResources()
	{
		return this.samples.stream().flatMap(Optional :: stream);
	}

	public boolean matches(ServerLevel level, TransportResource resource)
	{
		return matchesFilter(resource) &&
				this.predicate.map(id -> TransportDefinitions.get(level).predicate(id).filter(rule -> rule.test(resource)).isPresent()).orElse(true);
	}

	private boolean matchesFilter(TransportResource resource)
	{
		if (this.samples.isEmpty())
			return this.rules.test(resource);
		boolean sample = sampleResources().anyMatch(entry -> entry.type() == resource.type() && entry.sameVariant(resource));
		if (this.rules.entries().isEmpty())
			return sample;
		return this.rules.requireAll() ? sample && this.rules.test(resource) : sample || this.rules.test(resource);
	}

	public ResourcePredicate filterPredicate()
	{
		return this.rules.withSamples(sampleResources().<ResourcePredicate>map(ResourcePredicates.Sample :: new).toList());
	}

	public boolean defined(ServerLevel level)
	{
		return this.predicate.map(id -> TransportDefinitions.get(level).predicate(id).isPresent()).orElse(true);
	}

	public ReceptorSettings withDirection(Direction direction)
	{
		return new ReceptorSettings(this.source, this.recipient, this.predicate, this.samples, this.rules, this.amount,
				this.interval, this.priority, this.stock, direction, this.deny, this.sources, this.extraction);
	}

	public ReceptorSettings withSamples(List<Optional<TransportResource>> samples)
	{
		return withFilter(this.predicate, samples, this.rules);
	}

	public ReceptorSettings withFilter(Optional<ResourceLocation> legacy, List<Optional<TransportResource>> samples, ReceptorFilterRules rules)
	{
		return new ReceptorSettings(this.source, this.recipient, legacy, samples, rules, this.amount, this.interval,
				this.priority, this.stock, this.direction, this.deny, this.sources, this.extraction);
	}

	public enum Extraction implements StringRepresentable
	{
		FIRST, ROUND_ROBIN, RANDOM;

		private static final Codec<Extraction> CODEC = StringRepresentable.fromEnum(Extraction :: values);

		public String translationKey()
		{
			return Database.GUI.Receptors.EXTRACTION + "." + getSerializedName();
		}

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public enum Direction implements StringRepresentable
	{
		BOTH(Database.GUI.Receptors.BOTH), FORWARD(Database.GUI.Receptors.FORWARD), REVERSE(Database.GUI.Receptors.REVERSE);

		private static final Codec<Direction> CODEC = StringRepresentable.fromEnum(Direction :: values);
		private final String translationKey;

		Direction(String translationKey)
		{
			this.translationKey = translationKey;
		}

		public String translationKey()
		{
			return this.translationKey;
		}

		public boolean allows(boolean forward)
		{
			return this == BOTH || (this == FORWARD) == forward;
		}

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
