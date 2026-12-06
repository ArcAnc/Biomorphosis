/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.mutations;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

public record PausedMutation(GlobalPos chrysalis, GenomeInstance fromGenome, GenomeInstance toGenome,
							 int remainingTicks, int duration)
{
	private static final Codec<PausedMutation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			GlobalPos.CODEC.fieldOf("chrysalis").forGetter(PausedMutation :: chrysalis),
			GenomeInstance.CODEC.fieldOf("from_genome").forGetter(PausedMutation :: fromGenome),
			GenomeInstance.CODEC.fieldOf("to_genome").forGetter(PausedMutation :: toGenome),
			Codec.INT.fieldOf("remaining_ticks").forGetter(PausedMutation :: remainingTicks),
			Codec.INT.fieldOf("duration").forGetter(PausedMutation :: duration)).
			apply(instance, PausedMutation :: new));

	public static final Codec<Optional<PausedMutation>> ATTACHMENT_CODEC = CODEC.optionalFieldOf("mutation").codec();
}
