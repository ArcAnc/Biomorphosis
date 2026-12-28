/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record ReceptorFilterRules(List<Rule> entries, boolean requireAll) implements ResourcePredicate
{
	public static final int MAX_RULES = 6;
	public static final ReceptorFilterRules EMPTY = new ReceptorFilterRules(List.of(), false);
	public static final MapCodec<ReceptorFilterRules> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			Rule.CODEC.sizeLimitedListOf(MAX_RULES).optionalFieldOf("entries", List.of()).forGetter(ReceptorFilterRules :: entries),
			Codec.BOOL.optionalFieldOf("require_all", false).forGetter(ReceptorFilterRules :: requireAll)).
			apply(instance, ReceptorFilterRules :: new));
	public static final Codec<ReceptorFilterRules> CODEC = MAP_CODEC.codec();
	public static final StreamCodec<RegistryFriendlyByteBuf, ReceptorFilterRules> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

	public ReceptorFilterRules
	{
		entries = List.copyOf(entries);
		if (entries.size() > MAX_RULES)
			throw new IllegalArgumentException("Too many receptor filter rules");
	}

	@Override
	public Type<ReceptorFilterRules> type()
	{
		return TransportRegistries.RECEPTOR_RULES.get();
	}

	@Override
	public boolean test(TransportResource resource)
	{
		if (this.entries.isEmpty())
			return true;
		return this.requireAll ? this.entries.stream().allMatch(rule -> rule.matches(resource)) :
				this.entries.stream().anyMatch(rule -> rule.matches(resource));
	}

	public ResourcePredicate withSamples(List<ResourcePredicate> samples)
	{
		if (samples.isEmpty())
			return this;
		ResourcePredicate sampleGroup = samples.size() == 1 ? samples.getFirst() : new ResourcePredicates.AnyOf(samples);
		if (this.entries.isEmpty())
			return sampleGroup;
		return this.requireAll ? new ResourcePredicates.AllOf(List.of(sampleGroup, this)) :
				new ResourcePredicates.AnyOf(List.of(sampleGroup, this));
	}

	public record Rule(Kind kind, ResourceLocation id)
	{
		private static final Codec<Rule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Kind.CODEC.fieldOf("kind").forGetter(Rule :: kind),
				ResourceLocation.CODEC.fieldOf("id").forGetter(Rule :: id)).apply(instance, Rule :: new));

		public static Optional<Rule> parse(Kind kind, String input)
		{
			String value = input.trim();
			if (kind == Kind.TAG && value.startsWith("#"))
				value = value.substring(1);
			if (value.isEmpty())
				return Optional.empty();
			ResourceLocation id = kind == Kind.MOD_ID ? ResourceLocation.tryBuild(value, "mod") : ResourceLocation.tryParse(value);
			return Optional.ofNullable(id).filter(key -> !key.getPath().isEmpty()).map(key -> new Rule(kind, key));
		}

		public String value()
		{
			return this.kind == Kind.MOD_ID ? this.id.getNamespace() : this.id.toString();
		}

		private boolean matches(TransportResource resource)
		{
			return switch (this.kind)
			{
				case TAG -> resource.isInTag(this.id);
				case MOD_ID -> resource.variant().getNamespace().equals(this.id.getNamespace());
				case ITEM -> resource.type() == TransportRegistries.ITEM.get() && resource.variant().equals(this.id);
				case FLUID -> resource.type() == TransportRegistries.FLUID.get() && resource.variant().equals(this.id);
			};
		}
	}

	public enum Kind implements StringRepresentable
	{
		TAG, MOD_ID, ITEM, FLUID;

		private static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind :: values);

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
