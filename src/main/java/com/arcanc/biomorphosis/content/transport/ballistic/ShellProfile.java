/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;
import java.util.Optional;

public record ShellProfile(double capacity,
						   double strength,
						   double elasticity,
						   boolean permeable,
						   double resistance,
						   boolean portal)
{
	public static final ResourceLocation STANDARD = Database.rl("standard");
	public static final Codec<ShellProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.doubleRange(0.01, 1024).fieldOf("capacity").forGetter(ShellProfile :: capacity),
			Codec.doubleRange(0.01, 1024).fieldOf("strength").forGetter(ShellProfile :: strength),
			Codec.doubleRange(0, 1).fieldOf("elasticity").forGetter(ShellProfile :: elasticity),
			Codec.BOOL.fieldOf("permeable").forGetter(ShellProfile :: permeable),
			Codec.doubleRange(0, 1).fieldOf("resistance").forGetter(ShellProfile :: resistance),
			Codec.BOOL.optionalFieldOf("portal", false).forGetter(ShellProfile :: portal)).
			apply(instance, ShellProfile :: new));

	public static Optional<ShellProfile> get(ServerLevel level, ResourceLocation id)
	{
		return level.registryAccess().registryOrThrow(TransportProfileReg.SHELL).getOptional(id);
	}

	@Unmodifiable
	Map<ResourceLocation, Double> properties()
	{
		return Map.of(Database.rl("capacity"), this.capacity,
				Database.rl("strength"), this.strength,
				Database.rl("elasticity"), this.elasticity,
				Database.rl("permeability"), this.permeable ? 1d : 0d,
				Database.rl("resistance"), this.resistance);
	}
}
