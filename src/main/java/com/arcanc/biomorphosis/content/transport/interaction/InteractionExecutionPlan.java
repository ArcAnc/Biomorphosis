/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant.Key;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Private draft for a single, deterministic role binding. A rejected plan is discarded in full. */
public final class InteractionExecutionPlan
{
	private static final int MAX_PRODUCTS = 32;
	private static final int MAX_EXTERNAL = 32;
	private final InteractionContact contact;
	private final Map<String, InteractionParticipant> roles;
	private final Map<Key, Change> changes = new LinkedHashMap<>();
	private final List<Product> products = new ArrayList<>();
	private final Map<Key, Impact> impacts = new LinkedHashMap<>();
	private final List<Presentation> presentations = new ArrayList<>();
	private final List<ExternalStep> external = new ArrayList<>();
	private final InteractionRouting.Target defaults;
	private final InteractionRouting.Policy routing;

	InteractionExecutionPlan(InteractionContact contact, Map<String, InteractionParticipant> roles,
							 InteractionRouting.Target defaults, InteractionRouting.Policy routing)
	{
		this.contact = contact;
		this.roles = Map.copyOf(roles);
		this.defaults = defaults;
		this.routing = routing;
	}

	public InteractionContact contact()
	{
		return this.contact;
	}

	public Map<String, InteractionParticipant> roles()
	{
		return this.roles;
	}

	public Optional<InteractionParticipant> participant(String role)
	{
		return Optional.ofNullable(this.roles.get(role));
	}

	public Map<Key, Change> changes()
	{
		return Collections.unmodifiableMap(this.changes);
	}

	public List<Product> products()
	{
		return Collections.unmodifiableList(this.products);
	}

	public List<Impact> impacts()
	{
		return List.copyOf(this.impacts.values());
	}

	public List<Presentation> presentations()
	{
		return Collections.unmodifiableList(this.presentations);
	}

	public List<ExternalStep> externalSteps()
	{
		return Collections.unmodifiableList(this.external);
	}

	public InteractionRouting.Policy routing()
	{
		return this.routing;
	}

	public Optional<TransportResource> resource(String role)
	{
		return participant(role).flatMap(this :: resource);
	}

	private Optional<TransportResource> resource(InteractionParticipant participant)
	{
		var change = this.changes.get(participant.key());
		return change == null ? participant.resource() : change.remaining();
	}

	public boolean consume(String role, int amount)
	{
		var resource = resource(role).orElse(null);
		return resource != null && amount > 0 && amount <= resource.amount() && change(role, resource.reducedBy(amount));
	}

	public boolean changeAmount(String role, int delta)
	{
		var resource = resource(role).orElse(null);
		long amount = resource == null ? -1 : (long)resource.amount() + delta;
		return resource != null && amount >= 0 && amount <= resource.maxAmount() &&
				change(role, amount == 0 ? Optional.empty() : Optional.of(resource.withAmount((int)amount)));
	}

	public boolean components(String role, DataComponentPatch components)
	{
		var changed = resource(role).flatMap(resource -> resource.withComponents(components));
		return changed.isPresent() && change(role, changed);
	}

	private boolean change(String role, Optional<TransportResource> remaining)
	{
		var participant = this.roles.get(role);
		if (participant == null || participant.resource().isEmpty())
			return false;
		this.changes.compute(participant.key(), (key, old) -> new Change(participant, remaining,
				old == null ? Optional.empty() : old.route()));
		return true;
	}

	public boolean merge(String into, String from)
	{
		if (into.equals(from) || !(this.roles.get(into) instanceof InteractionParticipant.Cargo first) ||
				!(this.roles.get(from) instanceof InteractionParticipant.Cargo second))
			return false;
		return merge(first, second);
	}

	boolean merge(InteractionParticipant.Cargo first, InteractionParticipant.Cargo second)
	{
		if (first.key().equals(second.key()) || !first.cargo().recipient().equals(second.cargo().recipient()) ||
				!first.cargo().origin().equals(second.cargo().origin()))
			return false;
		var combined = resource(first).flatMap(resource -> resource(second).flatMap(resource :: merge));
		if (combined.isEmpty())
			return false;
		var prior = this.changes.get(first.key());
		this.changes.put(first.key(), new Change(first, combined, prior == null ? Optional.empty() : prior.route()));
		this.changes.put(second.key(), new Change(second, Optional.empty(), Optional.empty()));
		return true;
	}

	public boolean split(String role, int amount, InteractionRouting.Target route)
	{
		var resource = resource(role).orElse(null);
		return resource != null && amount > 0 && amount < resource.amount() &&
				product(resource.withAmount(amount), Optional.of(role), route) && consume(role, amount);
	}

	public boolean product(TransportResource resource, Optional<String> origin, InteractionRouting.Target route)
	{
		var resolved = resolve(route.equals(InteractionRouting.Target.DEFAULT) ? this.defaults : route);
		if (resolved.isEmpty() || origin.filter(name -> !this.roles.containsKey(name)).isPresent() || this.products.size() >= MAX_PRODUCTS)
			return false;
		this.products.add(new Product(resource, origin.map(this.roles :: get), resolved.get(), false));
		return true;
	}

	public boolean release(String role, int amount)
	{
		var resource = resource(role).orElse(null);
		if (resource == null || amount <= 0 || amount > resource.amount() || this.products.size() >= MAX_PRODUCTS)
			return false;
		var releasing = resource.withAmount(amount);
		if (!releasing.canRelease() || !consume(role, amount))
			return false;
		this.products.add(new Product(releasing, participant(role), Route.DEFAULT, true));
		return true;
	}

	public boolean redirect(String role, InteractionRouting.Target route)
	{
		var resource = resource(role);
		var resolved = resolve(route);
		if (resource.isEmpty() || resolved.isEmpty())
			return false;
		var participant = this.roles.get(role);
		var previous = this.changes.get(participant.key());
		var target = resolved.get();
		if (previous != null && previous.route().isPresent())
		{
			var before = previous.route().get();
			target = new Route(target.direction().or(before :: direction), target.recipient().or(before :: recipient));
		}
		this.changes.put(participant.key(), new Change(participant, resource, Optional.of(target)));
		return true;
	}

	private Optional<Route> resolve(InteractionRouting.Target route)
	{
		Optional<TransportEndpoint> recipient = route.recipient();
		if (route.recipientOf().isPresent())
		{
			if (!(this.roles.get(route.recipientOf().get()) instanceof InteractionParticipant.Cargo other) || other.cargo().recipient().isEmpty())
				return Optional.empty();
			recipient = other.cargo().recipient();
		}
		return Optional.of(new Route(route.direction(), recipient));
	}

	public boolean impact(String role, float damage, boolean rupture)
	{
		var participant = this.roles.get(role);
		if (participant == null || !Float.isFinite(damage) || damage < 0)
			return false;
		this.impacts.merge(participant.key(), new Impact(participant, damage, rupture), (first, second) ->
				new Impact(first.participant(), first.damage() + second.damage(), first.rupture() || second.rupture()));
		return true;
	}

	public boolean present(Presentation presentation)
	{
		return this.presentations.size() < MAX_EXTERNAL && this.presentations.add(presentation);
	}

	/**
	 * For registered Java effects with external state. Validate without mutation. A failure after
	 * the resource commit is reported and stops subsequent external steps. The commit is retained.
	 */
	public boolean defer(ExternalStep step)
	{
		return this.external.size() < MAX_EXTERNAL && this.external.add(Objects.requireNonNull(step));
	}

	public record Change(InteractionParticipant participant, Optional<TransportResource> remaining, Optional<Route> route)
	{
	}

	public record Route(Optional<Vec3> direction, Optional<TransportEndpoint> recipient)
	{
		public static final Route DEFAULT = new Route(Optional.empty(), Optional.empty());
	}

	public record Product(TransportResource resource, Optional<InteractionParticipant> origin, Route route, boolean release)
	{
	}

	public record Impact(InteractionParticipant participant, float damage, boolean rupture)
	{
	}

	public record ExternalStep(Predicate<ServerLevel> validate, Predicate<ServerLevel> apply)
	{
		public ExternalStep(BooleanSupplier validate, BooleanSupplier apply)
		{
			this(level -> validate.getAsBoolean(), level -> apply.getAsBoolean());
		}
	}
}
