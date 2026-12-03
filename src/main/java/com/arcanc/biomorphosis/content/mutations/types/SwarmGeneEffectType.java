/**
 * @author ArcAnc
 * Created at: 30.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.mutations.types;

import com.arcanc.biomorphosis.content.mutations.GenomeEffectsHolder;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public enum SwarmGeneEffectType implements IGeneEffectType<SwarmGeneEffectType>, StringRepresentable
{
	CONTROL("swarm_control"),
	DAMAGE("swarm_damage"),
	HEALTH("swarm_health"),
	SPEED("swarm_speed"),
	KNOCKBACK_RESISTANCE("swarm_knockback_resistance"),
	COOLDOWN("swarm_cooldown");

	private final ResourceLocation id;
	private final MapCodec<SwarmGeneEffectType> codec = MapCodec.unit(this);

	SwarmGeneEffectType(String id)
	{
		this.id = Database.rl(id);
	}

	@Override
	public MapCodec<SwarmGeneEffectType> mapCodec()
	{
		return this.codec;
	}

	@Override
	public ResourceLocation getId()
	{
		return this.id;
	}

	@Override
	public String getSerializedName()
	{
		return this.id.getPath();
	}

	public record Modifiers(Map<SwarmGeneEffectType, Integer> values)
	{
		public static final Modifiers EMPTY = new Modifiers(Map.of());
		public static final Codec<Modifiers> CODEC = Codec.unboundedMap(StringRepresentable.fromEnum(SwarmGeneEffectType :: values), Codec.INT).
				xmap(Modifiers :: new, Modifiers :: values);

		public Modifiers
		{
			values = Map.copyOf(values);
		}

		public static Modifiers from(List<GenomeEffectsHolder.GeneEffectInstance> effects)
		{
			Map<SwarmGeneEffectType, Integer> values = new EnumMap<>(SwarmGeneEffectType.class);
			for (GenomeEffectsHolder.GeneEffectInstance effect : effects)
				if (effect.entry().type() instanceof SwarmGeneEffectType type)
					values.merge(type, effect.entry().params().getInt("amount", 0),
							(first, second) -> (int) Math.clamp((long) first + second, Integer.MIN_VALUE, Integer.MAX_VALUE));
			values.values().removeIf(value -> value == 0);
			return values.isEmpty() ? EMPTY : new Modifiers(values);
		}

		public int amount(SwarmGeneEffectType type)
		{
			return this.values.getOrDefault(type, 0);
		}

		public double fraction(SwarmGeneEffectType type)
		{
			return this.amount(type) / 100.0;
		}
	}
}
