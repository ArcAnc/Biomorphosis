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
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Flight;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionContact;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTypes;
import com.arcanc.biomorphosis.content.transport.interaction.TransportTree;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEngine;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan.ExternalStep;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class BallisticReactions implements InteractionEngine.ExposureHost
{
	private final BallisticNetwork network;
	private final InteractionEngine engine = new InteractionEngine();

	BallisticReactions(BallisticNetwork network)
	{
		this.network = network;
	}

	void process(List<InteractionContact> samples)
	{
		this.engine.process(this.network.level, samples, this);
	}

	void observe(BallisticNetwork.Movement move, TransportCargo cargo, double until, List<InteractionContact> samples)
	{
		var touches = move.motion().touches().stream().filter(touch -> touch.time() <= until).
				sorted(Comparator.comparingDouble(BallisticSweep.Touch :: time)).toList();
		for (int index = 0; index < touches.size();)
		{
			double time = touches.get(index).time();
			var actors = new ArrayList<InteractionParticipant>();
			do
			{
				actors.add(touches.get(index++).participant());
			}
			while (index < touches.size() && touches.get(index).time() - time < 0.12);
			samples.add(contact(cargo, move.at(time), List.of(), actors));
		}
		if (touches.isEmpty() && until == 1)
			samples.add(contact(cargo, cargo.position().position(), List.of(), List.of()));
	}

	InteractionContact contact(TransportCargo cargo, Vec3 at, List<TransportCargo> neighbors, List<InteractionParticipant> environment)
	{
		var participants = new LinkedHashMap<InteractionParticipant.Key, InteractionParticipant>();
		actors(cargo, participants);
		if (neighbors.isEmpty() && participants.get(new InteractionParticipant.Key(InteractionTypes.CARGO.get(), cargo.id()))
				instanceof InteractionParticipant.Cargo item &&
				InteractionCatalog.get(this.network.level).containsParticipantType(InteractionTypes.TRUNK.get()))
		{
			var trunk = TransportTree.nearby(this.network.level, at, item);
			if (trunk != null)
				participants.put(trunk.key(), trunk);
		}
		for (var neighbor : neighbors)
			actors(neighbor, participants);
		for (var actor : environment)
			if (participants.size() < InteractionContact.MAX_PARTICIPANTS)
				participants.putIfAbsent(actor.key(), actor);
		var level = this.network.level;
		var pos = BlockPos.containing(at);
		var weather = new InteractionContact.Environment(level.getGameTime(), level.isRainingAt(pos),
				level.isThundering(), level.getMaxLocalRawBrightness(pos), level.isDay() && level.canSeeSky(pos));
		var axis = ((Flight)cargo.movement().orElseThrow()).velocity().normalize();
		return new InteractionContact(cargo.id(), this.network.location(at), TransportRegistries.BALLISTIC.get(),
				axis, weather, List.copyOf(participants.values()), VesselProfiles.Exchange.STANDARD);
	}

	private void actors(TransportCargo cargo, Map<InteractionParticipant.Key, InteractionParticipant> participants)
	{
		var flight = (Flight)cargo.movement().orElseThrow();
		if (flight.shell().isPresent())
		{
			var shell = new InteractionParticipant.ShellView(cargo.id(), flight.shell().get(), flight.integrity(),
					flight.profile().properties(), flight.velocity());
			participants.put(shell.key(), shell);
		}
		if (flight.exposed())
		{
			double volume = cargo.resource().volume(TransportDefinitions.get(this.network.level));
			var actor = new InteractionParticipant.Cargo(cargo, flight.velocity(), volume);
			participants.put(actor.key(), actor);
		}
	}

	@Override
	public boolean valid(InteractionParticipant participant)
	{
		if (participant instanceof InteractionParticipant.Cargo view)
			return current(view.key().id()).filter(cargo -> cargo.resource() == view.cargo().resource()).
					filter(cargo -> ((Flight)cargo.movement().orElseThrow()).exposed()).isPresent();
		if (participant instanceof InteractionParticipant.ShellView shell)
			return current(shell.id()).filter(cargo -> ((Flight)cargo.movement().orElseThrow()).integrity() == shell.integrity()).isPresent();
		return participant.present(this.network.level);
	}

	@Override
	public void recordExposure(UUID id, TransportCargo.Exposure exposure)
	{
		this.network.data.cargoes.computeIfPresent(id, (key, cargo) -> cargo.withExposure(exposure));
		this.network.data.setDirty();
	}

	@Override
	public Optional<TransportCargo> current(UUID id)
	{
		return Optional.ofNullable(this.network.data.cargoes.get(id)).
				filter(cargo -> cargo.movement().orElse(null) instanceof Flight && cargo.position().isAvailable(this.network.level));
	}

	@Override
	public boolean commit(InteractionExecutionPlan plan)
	{
		var location = plan.contact().location();
		if (!location.isAvailable(this.network.level))
			return false;
		Map<UUID, Optional<TransportCargo>> changes = new LinkedHashMap<>();
		for (var change : plan.changes().values())
		{
			var actor = change.participant();
			if (!(actor instanceof InteractionParticipant.Cargo) || !valid(actor))
				return false;
			UUID id = actor.key().id();
			var cargo = current(id).orElseThrow();
			var remaining = change.remaining();
			if (remaining.isEmpty())
				changes.put(id, Optional.empty());
			else
			{
				var edited = revise(cargo, remaining.get(), change.route());
				if (edited.isEmpty())
					return false;
				changes.put(id, edited);
			}
		}
		var redirect = plan.deflection();
		if (redirect != null)
		{
			var id = redirect.cargo().id();
			var cargo = changes.getOrDefault(id, Optional.empty()).orElse(null);
			if (cargo == null || !(cargo.movement().orElse(null) instanceof Flight flight))
				return false;
			var next = new Flight(BallisticMedium.limit(redirect.velocity()), flight.shell(), flight.profile(), flight.integrity(), flight.age());
			changes.put(id, Optional.of(cargo.revise(cargo.resource(), cargo.recipient(),
					this.network.location(redirect.position()), cargo.returning(), Optional.of(next))));
		}
		var external = new ArrayList<ExternalStep>();
		for (var impact : plan.impacts())
			if (!impact(impact, changes, external))
				return false;
		var products = new ArrayList<TransportCargo>();
		for (var request : plan.products())
		{
			var product = product(plan, request, location);
			if (product.isEmpty())
				return false;
			products.add(product.get());
		}
		long deleted = changes.values().stream().filter(Optional :: isEmpty).count();
		long spawned = products.stream().filter(cargo -> cargo.movement().isPresent()).count();
		if (this.network.data.resources() + products.size() - deleted > BallisticData.MAX_RESOURCES ||
				this.network.flights() + spawned - deleted > BallisticNetwork.MAX_FLIGHTS)
			return false;
		external.addAll(plan.externalSteps());
		if (!external.stream().allMatch(step -> step.validate().test(this.network.level)) || !plan.applyAction())
			return false;
		var ledger = this.network.data.cargoes;
		changes.forEach((id, cargo) ->
		{
			if (cargo.isPresent())
				ledger.put(id, cargo.get());
			else
				ledger.remove(id);
		});
		for (var product : products)
			ledger.put(product.id(), product);
		this.network.data.setDirty();
		finish(plan, products, external);
		return true;
	}

	private boolean impact(InteractionExecutionPlan.Impact impact, Map<UUID, Optional<TransportCargo>> changes, List<ExternalStep> external)
	{
		if (!Float.isFinite(impact.damage()) || !valid(impact.participant()))
			return false;
		if (impact.participant() instanceof InteractionParticipant.ShellView shell)
		{
			var original = current(shell.id()).orElseThrow();
			changes.compute(shell.id(), (id, edited) -> (edited == null ? Optional.of(original) : edited).map(cargo ->
			{
				var flight = (Flight)cargo.movement().orElseThrow();
				double integrity = impact.rupture() ? 0 : Math.max(0, flight.integrity() - impact.damage());
				var state = new Flight(flight.velocity(), flight.shell(), flight.profile(), integrity, flight.age());
				return BallisticNetwork.rewrite(cargo, cargo.resource(), cargo.recipient(), Optional.of(state));
			}));
			return true;
		}
		if (impact.participant() instanceof InteractionParticipant.ObjectView object && object.damageable())
		{
			var objects = WorldObjectManager.get(this.network.level);
			external.add(new ExternalStep(() -> valid(object), () -> impact.rupture() ?
					objects.remove(object.id(), object.revision()) :
					objects.damage(object.id(), object.revision(), this.network.level.damageSources().generic(), impact.damage())));
			return true;
		}
		return false;
	}

	private Optional<TransportCargo> revise(TransportCargo cargo, TransportResource resource,
											 Optional<InteractionExecutionPlan.Route> redirect)
	{
		var flight = (Flight)cargo.movement().orElseThrow();
		if (flight.integrity() > 0 && resource.volume(TransportDefinitions.get(this.network.level)) > flight.profile().capacity())
			return Optional.empty();
		if (redirect.isEmpty())
			return Optional.of(BallisticNetwork.rewrite(cargo, resource, cargo.recipient(), cargo.movement()));
		var route = redirect.get();
		var recipient = route.recipient().or(cargo :: recipient);
		return velocity(cargo.position(), route, flight.velocity()).map(speed -> BallisticNetwork.rewrite(cargo, resource, recipient,
				Optional.of(new Flight(speed, flight.shell(), flight.profile(), flight.integrity(), flight.age()))));
	}

	private Optional<TransportCargo> product(InteractionExecutionPlan plan, InteractionExecutionPlan.Product request, TransportLocation location)
	{
		var source = plan.productOrigin(request);
		var cargo = TransportCargo.create(request.resource(), source, request.route().recipient(), 0);
		var at = new TransportCargo(cargo.id(), cargo.resource(), cargo.origin(), cargo.recipient(), location, 0,
				false, List.of(), Optional.empty());
		if (request.release())
			return request.resource().canReleaseAt(this.network.level, location) ? Optional.of(at) : Optional.empty();
		var profile = ShellProfile.get(this.network.level, ShellProfile.STANDARD);
		var direction = plan.routing().direction(plan.contact(), plan.roles().values(), this.network.level.random);
		return profile.flatMap(shell -> velocity(location, request.route(), direction.normalize().scale(0.35)).
				map(speed -> at.withMovement(new Flight(speed, Optional.empty(), shell, 0, 0))));
	}

	private Optional<Vec3> velocity(TransportLocation location, InteractionExecutionPlan.Route route, Vec3 fallback)
	{
		if (route.recipient().isPresent())
		{
			if (!(route.recipient().get() instanceof BlockTransportEndpoint endpoint) ||
					!endpoint.block().dimension().equals(this.network.level.dimension()) ||
					!BioBallisticOrganBlock.isReceiver(this.network.level, endpoint.block().pos()))
				return Optional.empty();
			if (route.direction().isEmpty())
				return BallisticMedium.trajectory(this.network.level, location.position(), endpoint.block().pos(), false, null);
		}
		return Optional.of(route.direction().map(direction -> direction.normalize().scale(Math.max(0.35, fallback.length()))).
				map(BallisticMedium :: limit).orElse(fallback));
	}

	private void finish(InteractionExecutionPlan plan, List<TransportCargo> products, List<ExternalStep> external)
	{
		for (int index = 0; index < products.size(); index++)
			if (plan.products().get(index).release())
			{
				var cargo = products.get(index);
				try
				{
					int amount = cargo.resource().release(this.network.level, cargo.position());
					var remaining = cargo.resource().reducedBy(amount);
					if (remaining.isEmpty())
						this.network.data.cargoes.remove(cargo.id());
					else
						this.network.data.cargoes.put(cargo.id(), BallisticNetwork.rewrite(cargo, remaining.get(), cargo.recipient(),
								Optional.empty()));
				}
				catch (RuntimeException error)
				{
					Database.LOGGER.error("Could not release ballistic cargo {}", cargo.id(), error);
				}
			}
		for (var step : external)
		{
			try
			{
				if (step.apply().test(this.network.level))
					continue;
				Database.LOGGER.warn("A ballistic reaction external effect was rejected after commit at {}", plan.contact().location());
			}
			catch (RuntimeException error)
			{
				Database.LOGGER.error("A ballistic reaction external effect failed after commit at {}", plan.contact().location(), error);
			}
			return;
		}
		for (var presentation : plan.presentations())
			presentation.send(this.network.level, plan.contact().location().position());
	}
}
