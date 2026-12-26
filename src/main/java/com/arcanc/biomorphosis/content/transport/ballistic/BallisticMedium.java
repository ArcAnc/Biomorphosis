/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BallisticMedium implements TransportMedium<BallisticMedium.Flight>
{
	static final double GRAVITY = 0.065;
	public static final double MIN_SPEED = 0.2;
	public static final double MAX_SPEED = 1.65;
	static final int MAX_AGE = 400;
	private static final int MIN_TICKS = 4;
	private static final int MAX_TICKS = 48;
	private static final double MAX_RANGE = 48;

	public BallisticMedium()
	{
	}

	@Override
	public MapCodec<Flight> stateCodec()
	{
		return Flight.CODEC;
	}

	@Override
	public boolean canSend(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		return begin(level, cargo, launch).isPresent();
	}

	@Override
	public Optional<TransportCargo> start(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		if (cargo.movement().isPresent())
			return Optional.empty();
		return begin(level, cargo, launch).map(flight ->
		{
			if (!cargo.position().equals(cargo.origin().position()) || launcher(cargo) == null)
				return BallisticNetwork.rewrite(cargo, cargo.resource(), launch.recipient(), Optional.of(flight));
			var muzzle = BallisticSweep.muzzle(cargo.position().position(), flight.velocity());
			return cargo.revise(cargo.resource(), launch.recipient(), new TransportLocation(level.dimension(), muzzle),
					cargo.returning(), Optional.of(flight));
		});
	}

	private static @Nullable BlockPos launcher(TransportCargo cargo)
	{
		if (cargo.origin().endpoint().orElse(null) instanceof BlockTransportEndpoint endpoint &&
				endpoint.block().dimension().equals(cargo.position().dimension()) &&
				BallisticSweep.pivot(endpoint.block().pos()).equals(cargo.origin().position().position()))
			return endpoint.block().pos();
		return null;
	}

	@Override
	public Optional<Flight> begin(ServerLevel level, TransportCargo cargo, Launch launch)
	{
		if (launch.recipient().isEmpty())
		{
			var pos = launcher(cargo);
			if (pos == null || !cargo.position().equals(cargo.origin().position()) || !cargo.position().isAvailable(level) ||
					!BioBallisticOrganBlock.isLauncher(level, pos) || !validVelocity(launch.direction()) ||
					BallisticNetwork.get(level).aim(pos).filter(launch.direction() :: equals).isEmpty())
				return Optional.empty();
			var profile = profileId(level, cargo);
			return ShellProfile.get(level, profile).
					filter(shell -> cargo.resource().volume(TransportDefinitions.get(level)) <= shell.capacity()).
					map(shell -> new Flight(launch.direction(), Optional.of(profile), shell, shell.strength(), 0));
		}
		if (!(launch.recipient().orElse(null) instanceof BlockTransportEndpoint endpoint) ||
				!endpoint.block().dimension().equals(level.dimension()) || !cargo.position().isAvailable(level) ||
				!endpoint.resourceTypes().contains(cargo.resource().type()) ||
				!BioBallisticOrganBlock.isReceiver(level, endpoint.block().pos()))
			return Optional.empty();
		var id = profileId(level, cargo);
		return ShellProfile.get(level, id).
				filter(profile -> cargo.resource().volume(TransportDefinitions.get(level)) <= profile.capacity()).
				flatMap(profile -> trajectory(level, cargo.position().position(), endpoint.block().pos(), launch.direction().y > 0,
						cargo.position().equals(cargo.origin().position()) ? launcher(cargo) : null).
						map(velocity -> new Flight(velocity, Optional.of(id), profile, profile.strength(), 0)));
	}

	public static boolean validVelocity(Vec3 velocity)
	{
		double speed = velocity.lengthSqr();
		return speed >= MIN_SPEED * MIN_SPEED - 1e-8 && speed <= MAX_SPEED * MAX_SPEED + 1e-8;
	}

	private static ResourceLocation profileId(ServerLevel level, TransportCargo cargo)
	{
		return cargo.origin().endpoint().filter(BlockTransportEndpoint.class :: isInstance).
				map(BlockTransportEndpoint.class :: cast).filter(endpoint -> endpoint.block().dimension().equals(level.dimension())).
				map(endpoint -> BallisticNetwork.get(level).organ(endpoint.block().pos()).profile()).orElse(ShellProfile.STANDARD);
	}

	static Optional<Vec3> trajectory(ServerLevel level, Vec3 from, BlockPos receiver, boolean high, @Nullable BlockPos launcher)
	{
		Vec3 delta = BallisticSweep.receiverRim(receiver).subtract(from);
		if ((launcher == null ? delta.lengthSqr() : launcher.distSqr(receiver)) > MAX_RANGE * MAX_RANGE)
			return Optional.empty();
		int direction = high ? -1 : 1;
		for (int ticks = high ? MAX_TICKS : MIN_TICKS; ticks >= MIN_TICKS && ticks <= MAX_TICKS; ticks += direction)
		{
			// The muzzle lies on the initial velocity axis. Remove the barrel length before dividing by flight time.
			Vec3 displacement = delta.add(0, GRAVITY * ticks * (ticks - 1) * 0.5, 0);
			double distance = displacement.length();
			if (launcher != null && distance <= BallisticSweep.BARREL_LENGTH)
				continue;
			double fraction = launcher == null ? 1 : 1 - BallisticSweep.BARREL_LENGTH / distance;
			Vec3 velocity = displacement.scale(fraction / ticks);
			Vec3 start = launcher == null ? from : BallisticSweep.muzzle(from, velocity);
			Vec3 landing = velocity.add(0, -GRAVITY * (ticks - 1), 0);
			if (velocity.lengthSqr() > MAX_SPEED * MAX_SPEED || landing.lengthSqr() > MAX_SPEED * MAX_SPEED || landing.y >= 0)
				continue;
			if (clear(level, start, velocity, ticks, launcher))
				return Optional.of(velocity);
		}
		return Optional.empty();
	}

	private static boolean clear(ServerLevel level, Vec3 from, Vec3 velocity, int ticks, @Nullable BlockPos launcher)
	{
		for (int step = 0; step < ticks; step++)
		{
			Vec3 to = from.add(velocity);
			var sweep = BallisticSweep.scan(level, from, to, false, step == 0 ? launcher : null);
			if (sweep.isEmpty() || sweep.get().hit().isPresent())
				return false;
			from = to;
			velocity = velocity.add(0, -GRAVITY, 0);
		}
		return true;
	}

	@Override
	public Step<Flight> advance(ServerLevel level, TransportCargo cargo, Flight flight)
	{
		return move(level, cargo, flight).step();
	}

	@Override
	public List<FlightContact> contacts(ServerLevel level, TransportCargo cargo, Step<Flight> step, int limit)
	{
		if (limit <= 0 || step.sweep().size() < 2)
			return List.of();
		var sweep = BallisticSweep.scan(level, step.sweep().getFirst(), step.sweep().getLast(), true,
				cargo.movement().orElse(null) instanceof Flight flight && flight.age() == 0 ? launcher(cargo) : null);
		if (sweep.isEmpty())
			return List.of();
		var samples = new ArrayList<>(sweep.get().touches());
		sweep.get().hit().flatMap(hit -> hit.participant().map(participant -> new BallisticSweep.Touch(hit.time(), participant))).
				ifPresent(samples :: add);
		return samples.stream().limit(limit).map(touch -> new FlightContact(new TransportLocation(level.dimension(),
				step.sweep().getFirst().lerp(step.sweep().getLast(), touch.time())), touch.participant())).toList();
	}

	Motion move(ServerLevel level, TransportCargo cargo, Flight flight)
	{
		Vec3 from = cargo.position().position();
		Vec3 to = from.add(flight.velocity());
		var scan = BallisticSweep.scan(level, from, to, true, flight.age() == 0 ? launcher(cargo) : null);
		if (scan.isEmpty() || !cargo.position().isAvailable(level))
			return new Motion(new Step<>(flight, List.of(from), false), Optional.empty(), Optional.empty(), List.of());
		var sweep = scan.get();
		var hit = sweep.hit();
		var capture = sweep.capture().filter(candidate -> flight.velocity().y <= 0 &&
				BallisticNetwork.get(level).canCatch(candidate.pos(), cargo));
		double stop = capture.map(BallisticSweep.Capture :: time).orElseGet(() -> hit.map(BallisticSweep.Hit :: time).orElse(1d));
		Vec3 end = from.lerp(to, Math.max(0, stop - (capture.isEmpty() && hit.isPresent() ? 1e-5 : 0)));
		Vec3 velocity = nextVelocity(flight.velocity());
		double integrity = flight.integrity();
		boolean resting = false;
		if (capture.isEmpty() && hit.isPresent())
		{
			var impact = hit.get();
			velocity = bounce(flight.velocity(), impact.normal(), flight.profile().elasticity());
			integrity = Math.max(0, integrity - (flight.velocity().length() + impact.extraSpeed()) * 0.65);
			resting = impact.participant().isEmpty() || impact.normal().y > 0.5 && velocity.lengthSqr() < 0.012;
		}
		var touched = new ArrayList<>(sweep.touches().stream().filter(touch -> touch.time() <= stop).toList());
		if (capture.isEmpty())
			hit.flatMap(impact -> impact.participant().map(actor -> new BallisticSweep.Touch(impact.time(), actor))).ifPresent(touched :: add);
		if (touched.stream().anyMatch(touch -> touch.participant() instanceof InteractionParticipant.FluidView fluid &&
				fluid.state().is(FluidTags.LAVA)))
			integrity = Math.max(0, integrity - 0.2 * (1 - flight.profile().resistance()));
		var state = new Flight(velocity, flight.shell(), flight.profile(), integrity, Math.min(MAX_AGE, flight.age() + 1));
		return new Motion(new Step<>(state, List.of(from, end), capture.isPresent() || resting || state.age() == MAX_AGE),
				capture, hit.filter(impact -> capture.isEmpty()), List.copyOf(touched));
	}

	static Vec3 bounce(Vec3 velocity, Vec3 normal, double elasticity)
	{
		double into = Math.min(0, velocity.dot(normal));
		return velocity.subtract(normal.scale((1 + elasticity) * into)).scale(0.76);
	}

	static Vec3 nextVelocity(Vec3 velocity)
	{
		return limit(velocity.add(0, -GRAVITY, 0));
	}

	static Vec3 limit(Vec3 velocity)
	{
		return velocity.lengthSqr() > MAX_SPEED * MAX_SPEED ? velocity.normalize().scale(MAX_SPEED) : velocity;
	}

	record Motion(Step<Flight> step, Optional<BallisticSweep.Capture> capture, Optional<BallisticSweep.Hit> hit,
				  List<BallisticSweep.Touch> touches)
	{
	}

	public record FlightContact(TransportLocation position, InteractionParticipant participant) implements Contact
	{
	}

	public record Flight(Vec3 velocity, Optional<ResourceLocation> shell, ShellProfile profile, double integrity, int age) implements State
	{
		private static final MapCodec<Flight> CODEC = RecordCodecBuilder.<Flight>mapCodec(instance -> instance.group(
				Vec3.CODEC.fieldOf("velocity").forGetter(Flight :: velocity),
				ResourceLocation.CODEC.optionalFieldOf("shell_id").forGetter(Flight :: shell),
				ShellProfile.CODEC.fieldOf("shell").forGetter(Flight :: profile),
				Codec.doubleRange(0, 1024).fieldOf("integrity").forGetter(Flight :: integrity),
				Codec.intRange(0, MAX_AGE).fieldOf("age").forGetter(Flight :: age)).
				apply(instance, Flight :: new)).validate(flight ->
				flight.velocity.lengthSqr() <= MAX_SPEED * MAX_SPEED + 1e-8 && flight.integrity <= flight.profile.strength() &&
						(flight.shell.isPresent() || flight.integrity == 0) ?
						DataResult.success(flight) : DataResult.error(() -> "Invalid ballistic flight"));

		boolean exposed()
		{
			return this.integrity == 0 || this.profile.permeable();
		}

		@Override
		public BallisticMedium medium()
		{
			return TransportRegistries.BALLISTIC.get();
		}
	}
}
