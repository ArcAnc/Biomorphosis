/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.peristalsis;

import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPath;
import com.arcanc.biomorphosis.content.transport.vessel.VesselPathRemap;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class PeristalticMedium implements TransportMedium<PeristalticMedium.State>
{
	private static final ResourceLocation ITEM_COLLECTORS = Database.rl("transport/item_collectors");
	private static final ResourceLocation FLUID_COLLECTORS = Database.rl("transport/fluid_collectors");

	private static boolean collecting(InteractionParticipant.Cargo actor, ResourceLocation tag)
	{
		return !actor.cargo().returning() && actor.velocity().lengthSqr() > 0 && actor.cargo().resource().isInTag(tag);
	}

	public static double pickupRadius(InteractionParticipant.Cargo actor)
	{
		return collecting(actor, ITEM_COLLECTORS) ? Math.sqrt(Math.min(1, actor.volume())) : 0;
	}

	public static boolean collectsFluid(InteractionParticipant.Cargo actor)
	{
		return collecting(actor, FLUID_COLLECTORS);
	}

	@Override
	public MapCodec<State> stateCodec()
	{
		return State.CODEC;
	}

	@Override
	public boolean canSend(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		return prepare(level, cargo, launch).isPresent();
	}

	@Override
	public Optional<State> begin(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		return prepare(level, cargo, launch).map(PeristalticNetwork.Admission :: commit);
	}

	private Optional<PeristalticNetwork.Admission> prepare(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		if (!(cargo.origin().endpoint().orElse(null) instanceof BlockTransportEndpoint source) ||
				!(launch.recipient().orElse(null) instanceof BlockTransportEndpoint destination))
			return Optional.empty();
		return PeristalticNetwork.get(level).prepare(source, destination, cargo.resource()).
				filter(admission -> admission.position().equals(cargo.position()));
	}

	@Override
	public Step<State> advance(ServerLevel level, TransportCargo cargo, State state)
	{
		return PeristalticNetwork.get(level).advance(cargo, state);
	}

	@Override
	public List<LumenContact> contacts(ServerLevel level, TransportCargo cargo, Step<State> step, int limit)
	{
		return PeristalticNetwork.get(level).contacts(cargo, step, limit);
	}

	public record LumenContact(UUID cargo, TransportLocation position) implements Contact
	{
	}

	public record Leg(UUID vessel, int topologyVersion, boolean forward)
	{
		public static final StreamCodec<ByteBuf, List<Leg>> ROUTE_CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Leg :: vessel,
				ByteBufCodecs.VAR_INT, Leg :: topologyVersion,
				ByteBufCodecs.BOOL, Leg :: forward,
				Leg :: new).apply(ByteBufCodecs.list(VesselTopology.MAX_ROUTE_EDGES));

		static final Codec<Leg> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("vessel").forGetter(Leg :: vessel),
				Codec.intRange(1, Integer.MAX_VALUE).fieldOf("topology_version").forGetter(Leg :: topologyVersion),
				Codec.BOOL.fieldOf("forward").forGetter(Leg :: forward)).
				apply(instance, Leg :: new));
	}

	public record Turn(int leg, double distance)
	{
		private static final Codec<Turn> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.intRange(0, VesselTopology.MAX_ROUTE_EDGES - 2).fieldOf("leg").forGetter(Turn :: leg),
				Codec.doubleRange(0, VesselPath.MAX_LENGTH).fieldOf("distance").forGetter(Turn :: distance)).
				apply(instance, Turn :: new));
	}

	public record State(List<Leg> legs, int cursor, double distance, double entryDistance, List<Turn> turns) implements TransportMedium.State
	{
		private static final MapCodec<State> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				Leg.CODEC.listOf(1, VesselTopology.MAX_ROUTE_EDGES).fieldOf("legs").forGetter(State :: legs),
				Codec.intRange(0, VesselTopology.MAX_ROUTE_EDGES - 1).fieldOf("cursor").forGetter(State :: cursor),
				Codec.doubleRange(0, VesselPath.MAX_LENGTH).fieldOf("distance").forGetter(State :: distance),
				Codec.doubleRange(0, VesselPath.MAX_LENGTH).optionalFieldOf("entry_distance", 0d).forGetter(State :: entryDistance),
				Turn.CODEC.sizeLimitedListOf(VesselTopology.MAX_ROUTE_EDGES).optionalFieldOf("turns", List.of()).forGetter(State :: turns)).
				apply(instance, State :: new));

		public State
		{
			legs = List.copyOf(legs);
			turns = List.copyOf(turns);
			if (legs.size() > VesselTopology.MAX_ROUTE_EDGES || cursor < 0 || cursor >= legs.size() ||
					!(distance >= 0 && distance <= VesselPath.MAX_LENGTH) || !(entryDistance >= 0 && entryDistance <= VesselPath.MAX_LENGTH))
				throw new IllegalArgumentException("Invalid peristaltic movement state");
			int previous = -1;
			for (Turn turn : turns)
			{
				int leg = turn.leg();
				if (leg <= previous || leg >= legs.size() - 1 || !legs.get(leg).vessel().equals(legs.get(leg + 1).vessel()) ||
						legs.get(leg).topologyVersion() != legs.get(leg + 1).topologyVersion() || legs.get(leg).forward() == legs.get(leg + 1).forward())
					throw new IllegalArgumentException("Invalid change of direction in peristaltic movement");
				previous = leg;
			}
		}

		public Leg leg()
		{
			return this.legs.get(this.cursor);
		}

		public State(List<Leg> legs, int cursor, double distance)
		{
			this(legs, cursor, distance, 0, List.of());
		}

		public State(List<Leg> legs, int cursor, double distance, double entryDistance)
		{
			this(legs, cursor, distance, entryDistance, List.of());
		}

		double legStart(int index, double length)
		{
			return index == 0 ? this.entryDistance : turn(index - 1).map(turn -> length - turn.distance()).orElse(0d);
		}

		double legEnd(int index, double length)
		{
			return turn(index).map(Turn :: distance).orElse(length);
		}

		Optional<Turn> turn(int index)
		{
			return this.turns.stream().filter(turn -> turn.leg() == index).findFirst();
		}

		State remap(UUID vessel, int version, VesselPathRemap map)
		{
			List<PeristalticMedium.Turn> turns = this.turns.stream().map(turn ->
					new Turn(turn.leg(), remap(turn.leg(), turn.distance(), vessel, version, map))).toList();
			return new State(this.legs, this.cursor, remap(this.cursor, this.distance, vessel, version, map),
					remap(0, this.entryDistance, vessel, version, map), turns);
		}

		private double remap(int index, double distance, UUID vessel, int version, VesselPathRemap map)
		{
			PeristalticMedium.Leg leg = this.legs.get(index);
			return leg.vessel().equals(vessel) && leg.topologyVersion() == version ? map.distance(distance, leg.forward()) : distance;
		}

		State at(int index, double distance)
		{
			return new State(this.legs, index, distance, this.entryDistance, this.turns);
		}


		@Override
		public TransportMedium<?> medium()
		{
			return TransportReg.PERISTALTIC.get();
		}
	}
}
