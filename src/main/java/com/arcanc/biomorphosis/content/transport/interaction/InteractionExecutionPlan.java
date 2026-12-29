/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDomain;
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant.Key;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Private draft for a single, deterministic role binding. A rejected plan is discarded in full. */
public final class InteractionExecutionPlan
{
	private static final ThreadLocal<InteractionExecutionPlan> ACTIVE_ACTION = new ThreadLocal<>();
	private static final int MAX_PRODUCTS = 32;
	private static final int MAX_EXTERNAL = 32;
	private final ServerLevel level;
	private boolean attempted;
	private @Nullable List<ItemEntity> drops;
	private @Nullable BooleanSupplier action;
	private @Nullable Deflection deflection;
	private @Nullable TransportToolUse tool;
	private @Nullable TransportTree.Cut cut;
	private final InteractionContact contact;
	private final Map<String, InteractionParticipant> roles;
	private final Map<Key, Change> changes = new LinkedHashMap<>();
	private final List<Product> products = new ArrayList<>();
	private final Map<Key, Impact> impacts = new LinkedHashMap<>();
	private final List<Presentation> presentations = new ArrayList<>();
	private final List<ExternalStep> external = new ArrayList<>();
	private final InteractionRouting.Target defaults;
	private final InteractionRouting.Policy routing;

	InteractionExecutionPlan(ServerLevel level, InteractionContact contact, Map<String, InteractionParticipant> roles,
							 InteractionRouting.Target defaults, InteractionRouting.Policy routing)
	{
		this.level = level;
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

	/** An unaddressed product may inherit recovery rights only when every contributing cargo agrees. */
	public TransportCargo.Origin productOrigin(Product product)
	{
		if (product.origin().orElse(null) instanceof InteractionParticipant.Cargo source)
			return source.cargo().origin();
		List<Optional<UUID>> owners = this.roles.values().stream().filter(InteractionParticipant.Cargo.class :: isInstance).
				map(InteractionParticipant.Cargo.class :: cast).map(actor -> actor.cargo().origin().owner()).
				distinct().limit(2).toList();
		List<TransportDomain> domains = this.roles.values().stream().filter(InteractionParticipant.Cargo.class :: isInstance).
				map(InteractionParticipant.Cargo.class :: cast).map(actor -> actor.cargo().origin().domain()).
				distinct().limit(2).toList();
		return new TransportCargo.Origin(this.contact.location(), Optional.empty(),
				owners.size() == 1 ? owners.getFirst() : Optional.empty(),
				domains.size() == 1 ? domains.getFirst() : TransportDomain.NEUTRAL);
	}

	public Optional<TransportResource> resource(String role)
	{
		return participant(role).flatMap(this :: resource);
	}

	private Optional<TransportResource> resource(InteractionParticipant participant)
	{
		InteractionExecutionPlan.Change change = this.changes.get(participant.key());
		return change == null ? participant.resource() : change.remaining();
	}

	public ServerLevel level()
	{
		return this.level;
	}

	public boolean replaceResource(String role, TransportResource result)
	{
		return this.roles.get(role) instanceof InteractionParticipant.Cargo cargo && resource(role).isPresent() &&
				cargo.cargo().recipient().filter(endpoint -> !endpoint.resourceTypes().contains(result.type())).isEmpty() &&
				change(role, Optional.of(result));
	}

	/** One guarded world mutation, executed after capacity checks and before writing cargo. */
	public boolean act(BooleanSupplier action)
	{
		if (this.action != null || this.tool != null || this.cut != null)
			return false;
		this.action = Objects.requireNonNull(action);
		return true;
	}

	boolean fellTree(String item, String block)
	{
		if (this.action != null || this.tool != null || this.cut != null || !(this.roles.get(item) instanceof InteractionParticipant.Cargo) ||
				!(this.roles.get(block) instanceof TransportTree trunk) ||
				!(resource(item).orElse(null) instanceof StackResources.Item resource))
			return false;
		ItemStack remaining = resource.stack();
		this.cut = trunk.plan(this.level, remaining);
		if (this.cut == null)
			return false;
		// Leaf callbacks must not interrupt the commit of the axe's durability.
		if (this.cut.complete() && !defer(new ExternalStep(level -> true, this.cut :: clearLeaves)))
			return false;
		return change(item, remaining.isEmpty() ? Optional.empty() : Optional.of(new StackResources.Item(remaining)));
	}

	boolean useItemAbility(String item, String block)
	{
		if (this.action != null || this.tool != null || this.cut != null || !(this.roles.get(item) instanceof InteractionParticipant.Cargo) ||
				!(this.roles.get(block) instanceof InteractionParticipant.BlockView target) ||
				!(resource(item).orElse(null) instanceof StackResources.Item resource))
			return false;
		ItemStack stack = resource.stack();
		this.tool = TransportToolUse.simulate(this.level, target, this.contact.location().position(), stack);
		if (this.tool == null)
			return false;
		ItemStack remaining = resource.stack();
		this.tool.charge(this.level, remaining);
		return change(item, remaining.isEmpty() ? Optional.empty() : Optional.of(new StackResources.Item(remaining)));
	}

	public record Deflection(Key cargo, Vec3 position, Vec3 velocity)
	{
	}

	boolean deflect(String role, Vec3 position, Vec3 velocity)
	{
		if (this.deflection != null || resource(role).isEmpty() || !change(role, resource(role)))
			return false;
		this.deflection = new Deflection(this.roles.get(role).key(), position, velocity);
		return true;
	}

	public @Nullable Deflection deflection()
	{
		return this.deflection;
	}

	int commitCost()
	{
		return this.cut == null ? 1 : this.cut.logs().size();
	}

	/** Called after validating storage and immediately before writing the prepared cargo changes. */
	public boolean applyAction()
	{
		if (this.attempted || !this.level.getServer().isSameThread())
			return false;
		this.attempted = true;
		if (this.action != null)
			return withDropPoint(this.action);
		if (this.cut != null)
			return withDropPoint(() -> this.cut.apply(this.level));
		return this.tool == null || withDropPoint(() -> this.tool.apply(this.level));
	}

	/** Position new loot before the level indexes it. Never search for or move existing drops. */
	public static void positionDrop(EntityJoinLevelEvent event)
	{
		if (!(event.getEntity() instanceof ItemEntity item) || event.loadedFromDisk() || event.getLevel().isClientSide())
			return;
		InteractionExecutionPlan plan = ACTIVE_ACTION.get();
		if (plan == null || plan.level != event.getLevel())
			return;
		item.setPos(plan.contact.location().position());
		item.setDeltaMovement(Vec3.ZERO);
		if (plan.drops == null)
			plan.drops = new ArrayList<>();
		plan.drops.add(item);
	}

	private boolean withDropPoint(BooleanSupplier operation)
	{
		InteractionExecutionPlan previous = ACTIVE_ACTION.get();
		ACTIVE_ACTION.set(this);
		try
		{
			return operation.getAsBoolean();
		}
		finally
		{
			if (previous == null)
				ACTIVE_ACTION.remove();
			else
				ACTIVE_ACTION.set(previous);
			// Shearing and other callbacks can add scatter after addFreshEntity returns.
			if (this.drops != null)
			{
				for (ItemEntity item : this.drops)
					item.setDeltaMovement(Vec3.ZERO);
				this.drops.clear();
			}
		}
	}

	public boolean consume(String role, int amount)
	{
		TransportResource resource = resource(role).orElse(null);
		return resource != null && amount > 0 && amount <= resource.amount() && change(role, resource.reducedBy(amount));
	}

	public boolean changeAmount(String role, int delta)
	{
		TransportResource resource = resource(role).orElse(null);
		long amount = resource == null ? -1 : (long)resource.amount() + delta;
		return resource != null && amount >= 0 && amount <= resource.maxAmount() &&
				change(role, amount == 0 ? Optional.empty() : Optional.of(resource.withAmount((int)amount)));
	}

	public boolean components(String role, DataComponentPatch components)
	{
		Optional<TransportResource> changed = resource(role).flatMap(resource -> resource.withComponents(components));
		return changed.isPresent() && change(role, changed);
	}

	private boolean change(String role, Optional<TransportResource> remaining)
	{
		InteractionParticipant participant = this.roles.get(role);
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
		Optional<TransportResource> combined = resource(first).flatMap(resource -> resource(second).flatMap(resource :: merge));
		if (combined.isEmpty())
			return false;
		InteractionExecutionPlan.Change prior = this.changes.get(first.key());
		this.changes.put(first.key(), new Change(first, combined, prior == null ? Optional.empty() : prior.route()));
		this.changes.put(second.key(), new Change(second, Optional.empty(), Optional.empty()));
		return true;
	}

	public boolean split(String role, int amount, InteractionRouting.Target route)
	{
		TransportResource resource = resource(role).orElse(null);
		return resource != null && amount > 0 && amount < resource.amount() &&
				product(resource.withAmount(amount), Optional.of(role), route) && consume(role, amount);
	}

	public boolean product(TransportResource resource, Optional<String> origin, InteractionRouting.Target route)
	{
		Optional<InteractionExecutionPlan.Route> resolved = resolve(route.equals(InteractionRouting.Target.DEFAULT) ? this.defaults : route);
		if (resolved.isEmpty() || origin.filter(name -> !this.roles.containsKey(name)).isPresent() || this.products.size() >= MAX_PRODUCTS)
			return false;
		this.products.add(new Product(resource, origin.map(this.roles :: get), resolved.get(), ProductKind.TRANSPORT));
		return true;
	}

	boolean collect(String role, TransportResource resource)
	{
		Optional<InteractionParticipant> collector = participant(role);
		if (!(collector.orElse(null) instanceof InteractionParticipant.Cargo) || this.products.size() >= MAX_PRODUCTS)
			return false;
		this.products.add(new Product(resource, collector, Route.DEFAULT, ProductKind.COLLECTION));
		return true;
	}

	public boolean release(String role, int amount)
	{
		TransportResource resource = resource(role).orElse(null);
		if (resource == null || amount <= 0 || amount > resource.amount() || this.products.size() >= MAX_PRODUCTS)
			return false;
		TransportResource releasing = resource.withAmount(amount);
		if (!releasing.canRelease() || !consume(role, amount))
			return false;
		this.products.add(new Product(releasing, participant(role), Route.DEFAULT, ProductKind.RELEASE));
		return true;
	}

	public boolean redirect(String role, InteractionRouting.Target route)
	{
		Optional<TransportResource> resource = resource(role);
		Optional<InteractionExecutionPlan.Route> resolved = resolve(route);
		if (resource.isEmpty() || resolved.isEmpty())
			return false;
		InteractionParticipant participant = this.roles.get(role);
		InteractionExecutionPlan.Change previous = this.changes.get(participant.key());
		InteractionExecutionPlan.Route target = resolved.get();
		if (previous != null && previous.route().isPresent())
		{
			InteractionExecutionPlan.Route before = previous.route().get();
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
		InteractionParticipant participant = this.roles.get(role);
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
		if (this.external.size() >= MAX_EXTERNAL)
			return false;
		return this.external.add(new ExternalStep(step.validate(), level -> withDropPoint(() -> step.apply().test(level))));
	}

	public record Change(InteractionParticipant participant, Optional<TransportResource> remaining, Optional<Route> route)
	{
	}

	public record Route(Optional<Vec3> direction, Optional<TransportEndpoint> recipient)
	{
		public static final Route DEFAULT = new Route(Optional.empty(), Optional.empty());
	}

	public enum ProductKind
	{
		TRANSPORT, RELEASE, COLLECTION
	}

	public record Product(TransportResource resource, Optional<InteractionParticipant> origin, Route route, ProductKind kind)
	{
		public boolean release()
		{
			return this.kind == ProductKind.RELEASE;
		}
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
