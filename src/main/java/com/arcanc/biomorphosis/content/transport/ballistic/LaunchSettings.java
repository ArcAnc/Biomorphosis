/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.transport.TransportDefinitions.MassValues;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record LaunchSettings(int items, int fluid, double mass)
{
	public static final LaunchSettings DEFAULT = new LaunchSettings(0, 0, 0);
	public static final double MAX_MASS = 1000000;
	public static final Codec<LaunchSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.intRange(0, BallisticNetwork.ITEM_LIMIT).fieldOf("items").forGetter(LaunchSettings :: items),
			Codec.intRange(0, BallisticNetwork.FLUID_LIMIT).fieldOf("fluid").forGetter(LaunchSettings :: fluid),
			Codec.doubleRange(0, MAX_MASS).fieldOf("mass").forGetter(LaunchSettings :: mass)).
			apply(instance, LaunchSettings :: new));

	public LaunchSettings
	{
		if (!valid(items, fluid, mass))
			throw new IllegalArgumentException("Invalid launch thresholds");
	}

	public static boolean valid(int items, int fluid, double mass)
	{
		return items >= 0 && items <= BallisticNetwork.ITEM_LIMIT && fluid >= 0 && fluid <= BallisticNetwork.FLUID_LIMIT &&
				mass >= 0 && mass <= MAX_MASS;
	}

	public boolean accepts(boolean liquid, int amount, double weight)
	{
		return amount > 0 && amount >= (liquid ? this.fluid : this.items) && weight >= this.mass;
	}

	/** A read-only view of a single variant, limited by both the buffer and the shell. */
	public record Buffer(Component name, int stored, int capacity, MassValues masses)
	{
		static final Buffer EMPTY = new Buffer(Component.empty(), 0, 0, new MassValues(0, 0));
		private static final StreamCodec<RegistryFriendlyByteBuf, Buffer> STREAM_CODEC = StreamCodec.composite(
				ComponentSerialization.STREAM_CODEC, Buffer :: name,
				ByteBufCodecs.VAR_INT, Buffer :: stored,
				ByteBufCodecs.VAR_INT, Buffer :: capacity,
				ByteBufCodecs.DOUBLE, buffer -> buffer.masses.unit(),
				ByteBufCodecs.DOUBLE, buffer -> buffer.masses.casing(),
				(name, stored, capacity, unit, casing) -> new Buffer(name, stored, capacity, new MassValues(unit, casing)));

		public int amount()
		{
			return Math.min(this.stored, this.capacity);
		}

		public double mass()
		{
			return amount() == 0 ? 0 : this.masses.total(amount());
		}

		public double energy(double speed)
		{
			return BallisticImpactResolver.energy(mass(), speed);
		}

		/** First whole amount strictly above the energy cost, or zero if the variant cannot fit. */
		public int required(double normalSpeed)
		{
			int low = 1;
			int high = this.capacity + 1;
			while (low < high)
			{
				int mid = (low + high) / 2;
				if (BallisticImpactResolver.energy(this.masses.total(mid), normalSpeed) > BallisticNetwork.GLASS_COST)
					high = mid;
				else
					low = mid + 1;
			}
			return low > this.capacity ? 0 : low;
		}
	}

	public record Snapshot(LaunchSettings settings, Buffer items, Buffer fluid, boolean fluidNext, double speed, boolean penetration)
	{
		public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.fromCodec(CODEC), Snapshot :: settings,
				Buffer.STREAM_CODEC, Snapshot :: items,
				Buffer.STREAM_CODEC, Snapshot :: fluid,
				ByteBufCodecs.BOOL, Snapshot :: fluidNext,
				ByteBufCodecs.DOUBLE, Snapshot :: speed,
				ByteBufCodecs.BOOL, Snapshot :: penetration,
				Snapshot :: new);

		public Buffer next(LaunchSettings limits)
		{
			boolean liquid = limits.accepts(true, this.fluid.amount(), this.fluid.mass());
			boolean solid = limits.accepts(false, this.items.amount(), this.items.mass());
			if (liquid != solid)
				return liquid ? this.fluid : this.items;
			if (this.fluid.stored == 0 || this.items.stored == 0)
				return this.fluid.stored > 0 ? this.fluid : this.items;
			return this.fluidNext ? this.fluid : this.items;
		}
	}
}
