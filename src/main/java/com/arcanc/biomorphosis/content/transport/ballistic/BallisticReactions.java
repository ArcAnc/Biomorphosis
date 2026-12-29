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
import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.*;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium.Flight;
import com.arcanc.biomorphosis.content.transport.interaction.*;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan.ExternalStep;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;

import java.util.*;

final class BallisticReactions implements InteractionEngine.ExposureHost
{
	private final BallisticNetwork network;
	private final InteractionEngine engine = new InteractionEngine();

	BallisticReactions(BallisticNetwork network)
	{
		this.network = network;
	}

	boolean deferred(UUID id)
	{
		return this.engine.deferred(id);
	}

	@Override
	public boolean removed(UUID id)
	{
		TransportCargo cargo = this.network.data.cargoes.get(id);
		return cargo == null || cargo.movement().isEmpty();
	}

	void process(List<InteractionContact> samples)
	{
		this.engine.process(this.network.level, samples, this);
	}

	void observe(BallisticNetwork.Movement move, TransportCargo cargo, Optional<Double> collision, List<InteractionContact> samples)
	{
		double until = collision.orElse(1d);
		ArrayList<BallisticSweep.Touch> contacts = new ArrayList<>(move.motion().touches());
		BallisticImpactResolver.select(move, collision).filter(impact -> impact.target().present(this.network.level)).
				ifPresent(impact -> contacts.add(new BallisticSweep.Touch(impact.time(), impact.target())));
		List<BallisticSweep.Touch> touches = contacts.stream().filter(touch -> touch.time() <= until).
				sorted(Comparator.comparingDouble(BallisticSweep.Touch :: time)).toList();
		for (int index = 0; index < touches.size();)
		{
			double time = touches.get(index).time();
			ArrayList<InteractionParticipant> actors = new ArrayList<InteractionParticipant>();
			do
				actors.add(touches.get(index++).participant());
			while (index < touches.size() && touches.get(index).time() - time < 0.12);
			samples.add(contact(cargo, move.at(time), List.of(), actors));
		}
		if (touches.isEmpty() && until == 1)
			samples.add(contact(cargo, cargo.position().position(), List.of(), List.of()));
	}

	InteractionContact contact(TransportCargo cargo, Vec3 at, List<TransportCargo> neighbors, List<InteractionParticipant> environment)
	{
		LinkedHashMap<InteractionParticipant.Key, InteractionParticipant> participants = new LinkedHashMap<InteractionParticipant.Key, InteractionParticipant>();
		actors(cargo, participants);
		if (neighbors.isEmpty() && participants.get(new InteractionParticipant.Key(InteractionTypeReg.CARGO.get(), cargo.id()))
				instanceof InteractionParticipant.Cargo item &&
				InteractionCatalog.get(this.network.level).containsParticipantType(InteractionTypeReg.TRUNK.get()))
		{
			TransportTree trunk = TransportTree.nearby(this.network.level, at, item);
			if (trunk != null)
				participants.put(trunk.key(), trunk);
		}
		for (TransportCargo neighbor : neighbors)
			actors(neighbor, participants);
		for (InteractionParticipant actor : environment)
			if (participants.size() < InteractionContact.MAX_PARTICIPANTS)
				participants.putIfAbsent(actor.key(), actor);
		ServerLevel level = this.network.level;
		BlockPos pos = BlockPos.containing(at);
		InteractionContact.Environment weather = new InteractionContact.Environment(level.getGameTime(), level.isRainingAt(pos),
				level.isThundering(), level.getMaxLocalRawBrightness(pos), level.isDay() && level.canSeeSky(pos));
		Vec3 axis = ((Flight)cargo.movement().orElseThrow()).velocity().normalize();
		return new InteractionContact(cargo.id(), this.network.location(at), TransportReg.BALLISTIC.get(),
				axis, weather, List.copyOf(participants.values()), VesselProfiles.Exchange.STANDARD);
	}

	private void actors(TransportCargo cargo, Map<InteractionParticipant.Key, InteractionParticipant> participants)
	{
		BallisticMedium.Flight flight = (Flight)cargo.movement().orElseThrow();
		if (flight.shell().isPresent())
		{
			InteractionParticipant.ShellView shell = new InteractionParticipant.ShellView(cargo.id(), flight.shell().get(), flight.integrity(),
					flight.profile().properties(), flight.velocity());
			participants.put(shell.key(), shell);
		}
		if (flight.exposed())
		{
			double volume = cargo.resource().volume(TransportDefinitions.get(this.network.level));
			InteractionParticipant.Cargo actor = new InteractionParticipant.Cargo(cargo, flight.velocity(), volume);
			participants.put(actor.key(), actor);
		}
	}

	@Override
	public boolean valid(InteractionParticipant participant)
	{
		if (participant instanceof InteractionParticipant.Cargo view)
			return current(view.key().id()).filter(cargo -> cargo.resource() == view.cargo().resource() &&
					cargo.movement().equals(view.cargo().movement()) && cargo.position().equals(view.cargo().position()) &&
					cargo.recipient().equals(view.cargo().recipient())).
					filter(cargo -> ((Flight)cargo.movement().orElseThrow()).exposed()).isPresent();
		if (participant instanceof InteractionParticipant.ShellView shell)
			return current(shell.id()).filter(cargo -> cargo.movement().orElse(null) instanceof Flight flight &&
					flight.integrity() == shell.integrity() && flight.shell().filter(shell.profile() :: equals).isPresent() &&
					flight.velocity().equals(shell.velocity())).isPresent();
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

	boolean impact(BallisticImpactResolver.Impact impact, TransportCargo cargo)
	{
		ServerLevel level = this.network.level;
		ServerPlayer owner = cargo.origin().owner().map(level.getServer().getPlayerList() :: getPlayer).orElse(null);
		return owner != null && impact(impact, cargo, owner);
	}

	boolean impact(BallisticImpactResolver.Impact impact, TransportCargo cargo, ServerPlayer owner)
	{
		ServerLevel level = this.network.level;
		BlockPos pos = BlockPos.containing(impact.point());
		if (!cargo.origin().owner().filter(owner.getUUID() :: equals).isPresent() || owner.isSpectator() ||
				owner.level() != level || !impact.target().present(level) || !level.mayInteract(owner, pos) ||
				current(cargo.id()).orElse(null) != cargo)
			return false;
		if (impact.target() instanceof InteractionParticipant.BlockView block && (!level.mayInteract(owner, block.pos()) ||
				owner.blockActionRestricted(level, block.pos(), owner.gameMode.getGameModeForPlayer())))
			return false;
		if (impact.target() instanceof InteractionParticipant.EntityView view)
		{
			Entity target = level.getEntity(view.id());
			if (target == null || !level.mayInteract(owner, target.blockPosition()))
				return false;
			if (cargo.resource() instanceof com.arcanc.biomorphosis.content.transport.StackResources.Item item)
			{
				ItemStack stack = item.stack();
				if (stack.is(net.minecraft.tags.ItemTags.SWORDS) && owner.isAlliedTo(target))
					return false;
				if (stack.is(net.minecraft.world.item.Items.POTION))
				{
					PotionContents potion = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
					if (!(target instanceof net.minecraft.world.entity.LivingEntity living) || living.getHealth() >= living.getMaxHealth() ||
							living.isInvertedHealAndHarm() || potion == null || !potion.hasEffects())
						return false;
					for (MobEffectInstance effect : potion.getAllEffects())
						if (!effect.getEffect().equals(net.minecraft.world.effect.MobEffects.HEAL))
							return false;
				}
			}
		}
		InteractionContact base = contact(cargo, impact.point(), List.of(), List.of(impact.target()));
		InteractionParticipant.Cargo actor = new InteractionParticipant.Cargo(cargo, impact.incoming(), cargo.resource().volume(TransportDefinitions.get(level)));
		InteractionContact contact = new InteractionContact(base.space(), base.location(), base.medium(), impact.normal(), base.environment(),
				List.of(actor, impact.target()), base.exchange());
		Optional<InteractionExecutionPlan> draft = InteractionEngine.impact(level, contact, impact.normalSpeed());
		return draft.isPresent() && impact.target().present(level) && current(cargo.id()).orElse(null) == cargo &&
				commit(draft.get(), Optional.of(cargo));
	}

	@Override
	public boolean commit(InteractionExecutionPlan plan)
	{
		return commit(plan, Optional.empty());
	}

	private boolean commit(InteractionExecutionPlan plan, Optional<TransportCargo> impactCargo)
	{
		TransportLocation location = plan.contact().location();
		if (plan.level() != this.network.level || !this.network.level.getServer().isSameThread() ||
				!this.network.data.writable || !location.isAvailable(this.network.level) ||
				plan.roles().values().stream().anyMatch(actor -> !(actor instanceof InteractionParticipant.Cargo view &&
						impactCargo.orElse(null) == view.cargo()) && !valid(actor)))
			return false;
		Map<UUID, Optional<TransportCargo>> changes = new LinkedHashMap<>();
		for (InteractionExecutionPlan.Change change : plan.changes().values())
		{
			InteractionParticipant actor = change.participant();
			if (!(actor instanceof InteractionParticipant.Cargo view) ||
					impactCargo.filter(source -> source == view.cargo()).isEmpty() && !valid(actor))
				return false;
			UUID id = actor.key().id();
			TransportCargo cargo = current(id).orElseThrow();
			Optional<TransportResource> remaining = change.remaining();
			if (remaining.isEmpty())
				changes.put(id, Optional.empty());
			else
			{
				Optional<TransportCargo> edited = revise(cargo, remaining.get(), change.route());
				if (edited.isEmpty())
					return false;
				changes.put(id, edited);
			}
		}
		InteractionExecutionPlan.Deflection redirect = plan.deflection();
		if (redirect != null)
		{
			UUID id = redirect.cargo().id();
			TransportCargo cargo = changes.getOrDefault(id, Optional.empty()).orElse(null);
			if (cargo == null || !(cargo.movement().orElse(null) instanceof Flight flight))
				return false;
			BallisticMedium.Flight next = new Flight(BallisticMedium.limit(redirect.velocity()), flight.shell(), flight.profile(), flight.integrity(), flight.age());
			changes.put(id, Optional.of(cargo.revise(cargo.resource(), cargo.recipient(),
					this.network.location(redirect.position()), cargo.returning(), Optional.of(next))));
		}
		ArrayList<InteractionExecutionPlan.ExternalStep> external = new ArrayList<ExternalStep>();
		for (InteractionExecutionPlan.Impact impact : plan.impacts())
			if (!impact(impact, changes, external))
				return false;
		ArrayList<TransportCargo> products = new ArrayList<TransportCargo>();
		for (InteractionExecutionPlan.Product request : plan.products())
		{
			Optional<TransportCargo> product = product(plan, request, location);
			if (product.isEmpty())
				return false;
			products.add(product.get());
		}
		long deleted = changes.values().stream().filter(Optional :: isEmpty).count();
		long spawned = products.stream().filter(cargo -> cargo.movement().isPresent()).count();
		if (products.stream().anyMatch(product -> this.network.data.cargoes.containsKey(product.id())) ||
				products.stream().map(TransportCargo :: id).distinct().count() != products.size() ||
				this.network.data.resources() + products.size() - deleted > BallisticData.MAX_RESOURCES ||
				this.network.flights() + spawned - deleted > BallisticNetwork.MAX_FLIGHTS ||
				!this.network.admitsProducts(products, changes))
			return false;
		external.addAll(plan.externalSteps());
		if (!external.stream().allMatch(step -> step.validate().test(this.network.level)) || !plan.applyAction())
			return false;
		Map<UUID, TransportCargo> ledger = this.network.data.cargoes;
		changes.forEach((id, cargo) ->
		{
			if (cargo.isPresent())
				ledger.put(id, cargo.get());
			else
				ledger.remove(id);
		});
		for (TransportCargo product : products)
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
			TransportCargo original = current(shell.id()).orElseThrow();
			changes.compute(shell.id(), (id, edited) -> (edited == null ? Optional.of(original) : edited).map(cargo ->
			{
				BallisticMedium.Flight flight = (Flight)cargo.movement().orElseThrow();
				double integrity = impact.rupture() ? 0 : Math.max(0, flight.integrity() - impact.damage());
				BallisticMedium.Flight state = new Flight(flight.velocity(), flight.shell(), flight.profile(), integrity, flight.age());
				return BallisticNetwork.rewrite(cargo, cargo.resource(), cargo.recipient(), Optional.of(state));
			}));
			return true;
		}
		if (impact.participant() instanceof InteractionParticipant.ObjectView object && object.damageable())
		{
			WorldObjectManager objects = WorldObjectManager.get(this.network.level);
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
		BallisticMedium.Flight flight = (Flight)cargo.movement().orElseThrow();
		if (flight.integrity() > 0 && resource.volume(TransportDefinitions.get(this.network.level)) > flight.profile().capacity())
			return Optional.empty();
		if (redirect.isEmpty())
			return Optional.of(BallisticNetwork.rewrite(cargo, resource, cargo.recipient(), cargo.movement()));
		InteractionExecutionPlan.Route route = redirect.get();
		Optional<TransportEndpoint> recipient = route.recipient().or(cargo :: recipient);
		return velocity(cargo.position(), route, flight.velocity()).map(speed -> BallisticNetwork.rewrite(cargo, resource, recipient,
				Optional.of(new Flight(speed, flight.shell(), flight.profile(), flight.integrity(), flight.age()))));
	}

	private Optional<TransportCargo> product(InteractionExecutionPlan plan, InteractionExecutionPlan.Product request, TransportLocation location)
	{
		TransportCargo.Origin source = plan.productOrigin(request);
		TransportCargo cargo = TransportCargo.create(request.resource(), source, request.route().recipient(), 0);
		TransportCargo at = new TransportCargo(cargo.id(), cargo.resource(), cargo.origin(), cargo.recipient(), location, 0,
				false, List.of(), Optional.empty());
		if (request.release())
			return request.resource().canReleaseAt(this.network.level, location) ? Optional.of(at) : Optional.empty();
		Optional<ShellProfile> profile = ShellProfile.get(this.network.level, ShellProfile.STANDARD);
		Vec3 direction = plan.routing().direction(plan.contact(), plan.roles().values(), this.network.level.random);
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
				TransportCargo cargo = products.get(index);
				try
				{
					int amount = cargo.resource().release(this.network.level, cargo.position());
					Optional<TransportResource> remaining = cargo.resource().reducedBy(amount);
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
		for (InteractionExecutionPlan.ExternalStep step : external)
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
		for (Presentation presentation : plan.presentations())
			presentation.send(this.network.level, plan.contact().location().position());
	}
}
