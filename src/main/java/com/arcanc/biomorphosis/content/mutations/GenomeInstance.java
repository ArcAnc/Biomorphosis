/**
 * @author ArcAnc
 * Created at: 07.01.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.mutations;


import com.arcanc.biomorphosis.util.helper.GenomeHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record GenomeInstance(List<GeneInstance> geneInstances)
{
	public static final GenomeInstance EMPTY = empty();

	public GenomeInstance
	{
		geneInstances = List.copyOf(geneInstances);
	}

	public static GenomeInstance empty()
	{
		return new GenomeInstance(List.of());
	}

	private static final Codec<GenomeInstance> RAW_CODEC = RecordCodecBuilder.create(instance -> instance.
			group(
					GeneInstance.CODEC.listOf().fieldOf("genes").forGetter(GenomeInstance :: geneInstances)).
			apply(instance, GenomeInstance :: new));

	public static final Codec<GenomeInstance> CODEC = GenomeHelper.filterUnregisteredGenes(RAW_CODEC,
			(genome, exists) -> new GenomeInstance(genome.geneInstances.stream().
					filter(gene -> exists.test(gene.id())).
					toList()));

	public static final StreamCodec<FriendlyByteBuf, GenomeInstance> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.<FriendlyByteBuf, GeneInstance>list().
					apply(GeneInstance.STREAM_CODEC),
			GenomeInstance :: geneInstances,
			GenomeInstance :: new);

	public GenomeInstance copy()
	{
		return new GenomeInstance(List.copyOf(this.geneInstances));
	}

	public int calculateDiff(GenomeInstance other)
	{
		Map<ResourceLocation, GeneRarity> a = new HashMap<>();
		Map<ResourceLocation, GeneRarity> b = new HashMap<>();

		for (GeneInstance g : this.geneInstances())
			a.put(g.id(), g.rarity());

		for (GeneInstance g : other.geneInstances())
			b.put(g.id(), g.rarity());

		int diff = 0;

		Set<ResourceLocation> allKeys = new HashSet<>();
		allKeys.addAll(a.keySet());
		allKeys.addAll(b.keySet());

		for (ResourceLocation id : allKeys)
		{
			GeneRarity ra = a.get(id);
			GeneRarity rb = b.get(id);

			if (ra == null)
				diff += rb.ordinal() + 1;
			else if (rb == null)
				diff += ra.ordinal() + 1;
			else
				diff += Math.abs(ra.ordinal() - rb.ordinal());
		}

		return diff;
	}

	public boolean hasGene(ResourceLocation id)
	{
		if (this.geneInstances().isEmpty())
			return false;
		for (GeneInstance gene : this.geneInstances())
			if (gene.id().equals(id))
				return true;
		return false;
	}

	public Optional<GeneInstance> getGene(ResourceLocation id)
	{
		if (this.geneInstances().isEmpty())
			return Optional.empty();

		for (GeneInstance gene : this.geneInstances())
			if (gene.id().equals(id))
				return Optional.of(gene);
		return Optional.empty();
	}

	public boolean isEmpty()
	{
		return this.geneInstances().isEmpty();
	}
}
