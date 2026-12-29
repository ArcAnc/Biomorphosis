/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.TransportMedium;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectTypes;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

public final class InteractionBehaviors
{
	private static final PredicateDefinition<List<InteractionPredicate>> ALL_OF_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.ALL_OF, InteractionPredicate.CODEC.listOf(1, 16).fieldOf("predicates"),
			(rules, actor) -> rules.stream().allMatch(rule -> rule.test(actor)));
	private static final PredicateDefinition<List<InteractionPredicate>> ANY_OF_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.ANY_OF, InteractionPredicate.CODEC.listOf(1, 16).fieldOf("predicates"),
			(rules, actor) -> rules.stream().anyMatch(rule -> rule.test(actor)));
	private static final PredicateDefinition<InteractionPredicate> NOT_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.NOT, InteractionPredicate.CODEC.fieldOf("predicate"), (rule, actor) -> !rule.test(actor));
	private static final PredicateDefinition<InteractionParticipant.Type> PARTICIPANT_TYPE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.PARTICIPANT_TYPE,
			Codec.lazyInitialized(InteractionTypeReg.PARTICIPANTS :: byNameCodec).fieldOf("participant_type"),
			(type, actor) -> actor.key().type() == type);
	private static final PredicateDefinition<WorldObjectType<?>> OBJECT_TYPE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.OBJECT_TYPE,
			Codec.lazyInitialized(WorldObjectTypes.REGISTRY :: byNameCodec).fieldOf("object_type"),
			(type, actor) -> actor instanceof InteractionParticipant.ObjectView view && view.type() == type);
	private static final PredicateDefinition<ResourceLocation> OBJECT_PROFILE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.OBJECT_PROFILE, ResourceLocation.CODEC.fieldOf("profile"),
			(profile, actor) -> actor instanceof InteractionParticipant.ObjectView view && view.profile().filter(profile :: equals).isPresent());
	private static final PredicateDefinition<ResourceLocation> OBJECT_PROFILE_TAG_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.OBJECT_PROFILE_TAG, ResourceLocation.CODEC.fieldOf("tag"),
			(tag, actor) -> actor instanceof InteractionParticipant.ObjectView view && view.profileTags().contains(tag));
	private static final PredicateDefinition<Boolean> HAS_ITEM_ABILITY = new PredicateDefinition<>(
			Database.Interactions.HAS_ITEM_ABILITY, MapCodec.unit(true), (ignored, actor) -> TransportToolUse.supported(actor));
	private static final PredicateDefinition<BlockMatch> BLOCK_STATE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.BLOCK_STATE, BlockMatch.CODEC, (match, actor) ->
			actor instanceof InteractionParticipant.BlockView view && match.test(view.state()));
	private static final PredicateDefinition<FluidMatch> FLUID_STATE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.FLUID_STATE, FluidMatch.CODEC, (match, actor) ->
			actor instanceof InteractionParticipant.FluidView view &&
					match.fluid().map(view.state().holder() :: is).orElse(true) &&
					match.tag().map(tag -> view.state().is(TagKey.create(Registries.FLUID, tag))).orElse(true) &&
					match.source().map(source -> source == view.state().isSource()).orElse(true));
	private static final PredicateDefinition<EntityMatch> ENTITY_TYPE_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.ENTITY_TYPE, EntityMatch.CODEC, (match, actor) ->
			actor instanceof InteractionParticipant.EntityView view &&
					match.entity().map(type -> type.equals(view.entityType())).orElse(true) &&
					match.tag().map(tag -> view.entityType().is(TagKey.create(Registries.ENTITY_TYPE, tag))).orElse(true));
	private static final PredicateDefinition<ShellMatch> SHELL_PROPERTY_PREDICATE = new PredicateDefinition<>(
			Database.Interactions.SHELL_PROPERTY, ShellMatch.CODEC, (match, actor) ->
			{
				if (!(actor instanceof InteractionParticipant.ShellView view) ||
						match.profile().filter(profile -> !profile.equals(view.profile())).isPresent())
					return false;
				Double value = match.property().map(view.properties() :: get).orElse(null);
				return match.property().isEmpty() ? match.inRange(view.integrity()) : value != null && match.inRange(value);
			});
	private static final ConditionDefinition<List<InteractionCondition>> ALL_OF_CONDITION = new ConditionDefinition<>(
			Database.Interactions.ALL_OF, InteractionCondition.CODEC.listOf(1, 16).fieldOf("conditions"),
			InteractionBehaviors :: collectReferences, (rules, contact, roles, time) -> rules.stream().allMatch(rule -> rule.test(contact, roles, time)));
	private static final ConditionDefinition<List<InteractionCondition>> ANY_OF_CONDITION = new ConditionDefinition<>(
			Database.Interactions.ANY_OF, InteractionCondition.CODEC.listOf(1, 16).fieldOf("conditions"),
			InteractionBehaviors :: collectReferences, (rules, contact, roles, time) -> rules.stream().anyMatch(rule -> rule.test(contact, roles, time)));
	private static final ConditionDefinition<InteractionCondition> NOT_CONDITION = new ConditionDefinition<>(
			Database.Interactions.NOT, InteractionCondition.CODEC.fieldOf("predicate"), InteractionCondition :: references,
			(rule, contact, roles, time) -> !rule.test(contact, roles, time));
	private static final ConditionDefinition<TransportMedium<?>> MEDIUM_CONDITION = new ConditionDefinition<>(
			Database.Interactions.MEDIUM, Codec.lazyInitialized(() -> TransportReg.MEDIA.byNameCodec()).fieldOf("medium"),
			ignored -> Set.of(),
			(medium, contact, roles, time) -> contact.medium() == medium);
	private static final ConditionDefinition<RolePredicate> PARTICIPANT_CONDITION = new ConditionDefinition<>(
			Database.Interactions.PARTICIPANT, RolePredicate.CODEC, match -> Set.of(match.participant()),
			(match, contact, roles, time) -> match.predicate().test(roles.get(match.participant())));
	private static final ConditionDefinition<ProfileTag> OBJECT_PROFILE_TAG_CONDITION = new ConditionDefinition<>(
			Database.Interactions.OBJECT_PROFILE_TAG, ProfileTag.CODEC, match -> Set.of(match.participant()),
			(match, contact, roles, time) -> roles.get(match.participant()) instanceof InteractionParticipant.ObjectView view &&
					(!match.host() || view.id().equals(contact.space())) && view.profileTags().contains(match.tag()));
	private static final ConditionDefinition<RelativeSpeed> RELATIVE_SPEED_CONDITION = new ConditionDefinition<>(
			Database.Interactions.RELATIVE_SPEED, RelativeSpeed.CODEC, match -> Set.copyOf(List.of(match.first(), match.second())),
			(match, contact, roles, time) ->
			{
				double speed = roles.get(match.first()).velocity().subtract(roles.get(match.second()).velocity()).length();
				return speed >= match.min() && speed <= match.max();
			});
	private static final ConditionDefinition<TravelDirection> DIRECTION_CONDITION = new ConditionDefinition<>(
			Database.Interactions.DIRECTION, TravelDirection.CODEC, match -> Set.of(match.participant()),
			(match, contact, roles, time) -> roles.get(match.participant()).velocity().dot(contact.axis()) * (match.forward() ? 1 : -1) > 0);
	private static final ConditionDefinition<Integer> DURATION_CONDITION = new ConditionDefinition<>(
			Database.Interactions.DURATION, InteractionCodecs.TICKS.fieldOf("min_ticks"), ignored -> Set.of(),
			(min, contact, roles, time) -> time >= min);
	private static final ConditionDefinition<EnvironmentMatch> ENVIRONMENT_CONDITION = new ConditionDefinition<>(
			Database.Interactions.ENVIRONMENT, EnvironmentMatch.CODEC, ignored -> Set.of(),
			(match, contact, roles, time) -> match.dimension().map(contact.location().dimension().location() :: equals).orElse(true) &&
					match.raining().map(rain -> rain == contact.environment().raining()).orElse(true) &&
					contact.environment().light() >= match.minLight() &&
					match.daylight().map(day -> day == contact.environment().daylight()).orElse(true));

	private InteractionBehaviors()
	{
	}

	public static void register()
	{
		List.of(ALL_OF_PREDICATE, ANY_OF_PREDICATE, NOT_PREDICATE, PARTICIPANT_TYPE_PREDICATE, OBJECT_TYPE_PREDICATE,
				OBJECT_PROFILE_PREDICATE, OBJECT_PROFILE_TAG_PREDICATE, BLOCK_STATE_PREDICATE, FLUID_STATE_PREDICATE,
				ENTITY_TYPE_PREDICATE, SHELL_PROPERTY_PREDICATE, HAS_ITEM_ABILITY).forEach(PredicateDefinition :: register);
		List.of(ALL_OF_CONDITION, ANY_OF_CONDITION, NOT_CONDITION, MEDIUM_CONDITION, PARTICIPANT_CONDITION,
				OBJECT_PROFILE_TAG_CONDITION, RELATIVE_SPEED_CONDITION, DIRECTION_CONDITION, DURATION_CONDITION,
				ENVIRONMENT_CONDITION).forEach(ConditionDefinition :: register);

		InteractionTypeReg.trigger(Database.Interactions.ON_CONTACT, () -> new InteractionTrigger.Type<>(MapCodec.unit(OnContact.INSTANCE)));
		InteractionTypeReg.trigger(Database.Interactions.ON_SEPARATION, () -> new InteractionTrigger.Type<>(MapCodec.unit(OnSeparation.INSTANCE)));
		InteractionTypeReg.trigger(Database.Interactions.PERIODIC_CONTACT, () -> new InteractionTrigger.Type<>(
				RecordCodecBuilder.<Periodic>mapCodec(instance -> instance.group(
						InteractionCodecs.TICKS.fieldOf("interval_ticks").forGetter(Periodic :: interval),
						Codec.BOOL.optionalFieldOf("immediate", false).forGetter(Periodic :: immediate)).
						apply(instance, Periodic :: new))));
		InteractionTypeReg.trigger(Database.Interactions.ACCUMULATED_CONTACT, () -> new InteractionTrigger.Type<>(
				RecordCodecBuilder.<Accumulated>mapCodec(instance -> instance.group(
						InteractionCodecs.NAME.optionalFieldOf("participant", "cargo").forGetter(Accumulated :: participant),
						InteractionCodecs.TICKS.fieldOf("ticks").forGetter(Accumulated :: ticks),
						Codec.doubleRange(0, 72000).optionalFieldOf("decay", 0.0).forGetter(Accumulated :: decay)).
						apply(instance, Accumulated :: new))));
		InteractionTypeReg.trigger(Database.Interactions.AFTER_CONTACT, () -> new InteractionTrigger.Type<>(
				InteractionCodecs.TICKS.fieldOf("ticks").xmap(After :: new, After :: ticks)));
		InteractionTypeReg.routing(Database.Interactions.DOMINANT_FLOW, () -> new InteractionRouting.Policy.Type<>(MapCodec.unit(DominantFlow.INSTANCE)));
	}

	public static @Unmodifiable InteractionPredicate allOf(InteractionPredicate... predicates)
	{
		return ALL_OF_PREDICATE.create(List.of(predicates));
	}

	public static @Unmodifiable InteractionPredicate anyOf(InteractionPredicate... predicates)
	{
		return ANY_OF_PREDICATE.create(List.of(predicates));
	}

	public static @Unmodifiable InteractionPredicate not(InteractionPredicate predicate)
	{
		return NOT_PREDICATE.create(predicate);
	}

	public static @Unmodifiable InteractionPredicate hasItemAbility()
	{
		return HAS_ITEM_ABILITY.create(true);
	}

	public static @Unmodifiable InteractionPredicate participantType(InteractionParticipant.Type type)
	{
		return PARTICIPANT_TYPE_PREDICATE.create(type);
	}

	public static @Unmodifiable InteractionPredicate objectType(WorldObjectType<?> type)
	{
		return OBJECT_TYPE_PREDICATE.create(type);
	}

	public static @Unmodifiable InteractionPredicate objectProfile(ResourceLocation profile)
	{
		return OBJECT_PROFILE_PREDICATE.create(profile);
	}

	public static @Unmodifiable InteractionPredicate objectProfileTag(ResourceLocation tag)
	{
		return OBJECT_PROFILE_TAG_PREDICATE.create(tag);
	}

	public static @Unmodifiable InteractionPredicate blockState(Optional<Holder<Block>> block, Optional<TagKey<Block>> tag,
												  Optional<Boolean> randomlyTicking, Map<String, String> properties)
	{
		return BLOCK_STATE_PREDICATE.create(new BlockMatch(block, tag.map(TagKey :: location), randomlyTicking, Map.copyOf(properties)));
	}

	public static @Unmodifiable InteractionPredicate randomlyTickingBlock(TagKey<Block> tag)
	{
		return blockState(Optional.empty(), Optional.of(tag), Optional.of(true), Map.of());
	}

	public static @Unmodifiable InteractionPredicate fluidState(Optional<Holder<Fluid>> fluid, Optional<TagKey<Fluid>> tag, Optional<Boolean> source)
	{
		return FLUID_STATE_PREDICATE.create(new FluidMatch(fluid, tag.map(TagKey :: location), source));
	}

	public static @Unmodifiable InteractionPredicate entityType(Optional<Holder<EntityType<?>>> type, Optional<TagKey<EntityType<?>>> tag)
	{
		return ENTITY_TYPE_PREDICATE.create(new EntityMatch(type, tag.map(TagKey :: location)));
	}

	public static @Unmodifiable InteractionPredicate shellProperty(Optional<ResourceLocation> profile, Optional<ResourceLocation> property,
													 double min, double max)
	{
		return SHELL_PROPERTY_PREDICATE.create(new ShellMatch(profile, property, min, max));
	}

	public static @Unmodifiable InteractionCondition allOf(InteractionCondition... conditions)
	{
		return ALL_OF_CONDITION.create(List.of(conditions));
	}

	public static @Unmodifiable InteractionCondition anyOf(InteractionCondition... conditions)
	{
		return ANY_OF_CONDITION.create(List.of(conditions));
	}

	public static @Unmodifiable InteractionCondition not(InteractionCondition condition)
	{
		return NOT_CONDITION.create(condition);
	}

	public static @Unmodifiable InteractionCondition medium(TransportMedium<?> medium)
	{
		return MEDIUM_CONDITION.create(medium);
	}

	public static @Unmodifiable InteractionCondition participant(InteractionReaction.Role participant, InteractionPredicate predicate)
	{
		return PARTICIPANT_CONDITION.create(new RolePredicate(participant.name(), predicate));
	}

	public static @Unmodifiable InteractionCondition objectProfileTag(InteractionReaction.Role participant, ResourceLocation tag)
	{
		return objectProfileTag(participant, tag, false);
	}

	public static @Unmodifiable InteractionCondition objectProfileTag(InteractionReaction.Role participant, ResourceLocation tag, boolean host)
	{
		return OBJECT_PROFILE_TAG_CONDITION.create(new ProfileTag(participant.name(), tag, host));
	}

	public static @Unmodifiable InteractionCondition relativeSpeed(InteractionReaction.Role first, InteractionReaction.Role second, double min, double max)
	{
		return RELATIVE_SPEED_CONDITION.create(new RelativeSpeed(first.name(), second.name(), min, max));
	}

	public static @Unmodifiable InteractionCondition direction(InteractionReaction.Role participant, boolean forward)
	{
		return DIRECTION_CONDITION.create(new TravelDirection(participant.name(), forward));
	}

	public static @Unmodifiable InteractionCondition duration(int minTicks)
	{
		return DURATION_CONDITION.create(minTicks);
	}

	public static @Unmodifiable InteractionCondition environment(Optional<ResourceLocation> dimension, Optional<Boolean> raining, int minLight)
	{
		return environment(dimension, raining, minLight, Optional.empty());
	}

	public static @Unmodifiable InteractionCondition environment(Optional<ResourceLocation> dimension, Optional<Boolean> raining,
												   int minLight, Optional<Boolean> daylight)
	{
		return ENVIRONMENT_CONDITION.create(new EnvironmentMatch(dimension, raining, minLight, daylight));
	}

	public static InteractionTrigger onContact()
	{
		return OnContact.INSTANCE;
	}

	public static InteractionTrigger onSeparation()
	{
		return OnSeparation.INSTANCE;
	}

	public static InteractionTrigger periodicContact(int interval)
	{
		return periodicContact(interval, false);
	}

	public static InteractionTrigger periodicContact(int interval, boolean immediate)
	{
		return new Periodic(interval, immediate);
	}

	public static InteractionTrigger afterContact(int ticks)
	{
		return new After(ticks);
	}

	public static InteractionRouting.Policy dominantFlow()
	{
		return DominantFlow.INSTANCE;
	}

	private record PredicateDefinition<D>(ResourceLocation id, MapCodec<D> codec, BiPredicate<D, InteractionParticipant> rule)
	{
		private PredicateValue<D> create(D data)
		{
			return new PredicateValue<>(this, data);
		}

		private void register()
		{
			InteractionTypeReg.predicate(this.id, () -> new InteractionPredicate.Type<>(this.codec.xmap(this :: create, PredicateValue :: data)));
		}
	}

	private record ConditionDefinition<D>(ResourceLocation id, MapCodec<D> codec, Function<D, Set<String>> roles, Query<D> rule)
	{
		private ConditionValue<D> create(D data)
		{
			return new ConditionValue<>(this, data);
		}

		private void register()
		{
			InteractionTypeReg.condition(this.id, () -> new InteractionCondition.Type<>(this.codec.xmap(this :: create, ConditionValue :: data)));
		}
	}

	private static Set<String> collectReferences(List<InteractionCondition> conditions)
	{
		Set<String> result = new HashSet<>();
		for (InteractionCondition condition : conditions)
			result.addAll(condition.references());
		return result;
	}

	private record PredicateValue<D>(PredicateDefinition<D> definition, D data) implements InteractionPredicate
	{
		@Override
		public InteractionPredicate.Type<?> type()
		{
			return InteractionTypeReg.PREDICATES.get(this.definition.id());
		}

		@Override
		public boolean test(InteractionParticipant participant)
		{
			return this.definition.rule().test(this.data, participant);
		}
	}

	private record ConditionValue<D>(ConditionDefinition<D> definition, D data) implements InteractionCondition
	{
		@Override
		public InteractionCondition.Type<?> type()
		{
			return InteractionTypeReg.CONDITIONS.get(this.definition.id());
		}

		@Override
		public Set<String> references()
		{
			return this.definition.roles().apply(this.data);
		}

		@Override
		public boolean test(InteractionContact contact, Map<String, InteractionParticipant> participants, long duration)
		{
			return this.definition.rule().test(this.data, contact, participants, duration);
		}
	}

	@FunctionalInterface
	private interface Query<D>
	{
		boolean test(D data, InteractionContact contact, Map<String, InteractionParticipant> roles, long duration);
	}

	private record BlockMatch(Optional<Holder<Block>> block, Optional<ResourceLocation> tag, Optional<Boolean> randomlyTicking,
					  Map<String, String> properties)
	{
		private static final MapCodec<BlockMatch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				BuiltInRegistries.BLOCK.holderByNameCodec().optionalFieldOf("block").forGetter(BlockMatch :: block),
				ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(BlockMatch :: tag),
				Codec.BOOL.optionalFieldOf("randomly_ticking").forGetter(BlockMatch :: randomlyTicking),
				Codec.unboundedMap(Codec.STRING, Codec.STRING).validate(values -> values.size() <= 16 ?
						DataResult.success(values) :
						DataResult.error(() -> "Too many block state properties")).
						optionalFieldOf("properties", Map.of()).forGetter(BlockMatch :: properties)).apply(instance, BlockMatch :: new));

		boolean test(BlockState state)
		{
			return this.block.map(state :: is).orElse(true) &&
					this.tag.map(tag -> state.is(TagKey.create(Registries.BLOCK, tag))).orElse(true) &&
					this.randomlyTicking.map(ticking -> state.isRandomlyTicking() == ticking).orElse(true) &&
					this.properties.entrySet().stream().allMatch(entry -> property(state,
							state.getBlock().getStateDefinition().getProperty(entry.getKey()), entry.getValue()));
		}

		private static <T extends Comparable<T>> boolean property(BlockState state, @Nullable Property<T> property, String value)
		{
			return property != null && property.getValue(value).filter(state.getValue(property) :: equals).isPresent();
		}
	}

	private record FluidMatch(Optional<Holder<Fluid>> fluid, Optional<ResourceLocation> tag, Optional<Boolean> source)
	{
		private static final MapCodec<FluidMatch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				BuiltInRegistries.FLUID.holderByNameCodec().optionalFieldOf("fluid").forGetter(FluidMatch :: fluid),
				ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(FluidMatch :: tag),
				Codec.BOOL.optionalFieldOf("source").forGetter(FluidMatch :: source)).apply(instance, FluidMatch :: new));
	}

	private record EntityMatch(Optional<Holder<EntityType<?>>> entity, Optional<ResourceLocation> tag)
	{
		private static final MapCodec<EntityMatch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				BuiltInRegistries.ENTITY_TYPE.holderByNameCodec().optionalFieldOf("entity").forGetter(EntityMatch :: entity),
				ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(EntityMatch :: tag)).apply(instance, EntityMatch :: new));
	}

	private record ShellMatch(Optional<ResourceLocation> profile, Optional<ResourceLocation> property, double min, double max)
	{
		private static final MapCodec<ShellMatch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				ResourceLocation.CODEC.optionalFieldOf("profile").forGetter(ShellMatch :: profile),
				ResourceLocation.CODEC.optionalFieldOf("property").forGetter(ShellMatch :: property),
				Codec.doubleRange(-1e6, 1e6).optionalFieldOf("min", -1e6).forGetter(ShellMatch :: min),
				Codec.doubleRange(-1e6, 1e6).optionalFieldOf("max", 1e6).forGetter(ShellMatch :: max)).apply(instance, ShellMatch :: new));

		boolean inRange(double value)
		{
			return value >= this.min && value <= this.max;
		}
	}

	private record RolePredicate(String participant, InteractionPredicate predicate)
	{
		private static final MapCodec<RolePredicate> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("participant").forGetter(RolePredicate :: participant),
				InteractionPredicate.CODEC.fieldOf("predicate").forGetter(RolePredicate :: predicate)).apply(instance, RolePredicate :: new));
	}

	private record ProfileTag(String participant, ResourceLocation tag, boolean host)
	{
		private static final MapCodec<ProfileTag> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("participant").forGetter(ProfileTag :: participant),
				ResourceLocation.CODEC.fieldOf("tag").forGetter(ProfileTag :: tag),
				Codec.BOOL.optionalFieldOf("host", false).forGetter(ProfileTag :: host)).apply(instance, ProfileTag :: new));
	}

	private record RelativeSpeed(String first, String second, double min, double max)
	{
		private static final MapCodec<RelativeSpeed> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("first").forGetter(RelativeSpeed :: first),
				InteractionCodecs.NAME.fieldOf("second").forGetter(RelativeSpeed :: second),
				InteractionCodecs.SPEED.optionalFieldOf("min", 0d).forGetter(RelativeSpeed :: min),
				InteractionCodecs.SPEED.optionalFieldOf("max", 1024d).forGetter(RelativeSpeed :: max)).apply(instance, RelativeSpeed :: new));
	}

	private record TravelDirection(String participant, boolean forward)
	{
		private static final MapCodec<TravelDirection> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("participant").forGetter(TravelDirection :: participant),
				Codec.BOOL.optionalFieldOf("forward", true).forGetter(TravelDirection :: forward)).apply(instance, TravelDirection :: new));
	}

	private record EnvironmentMatch(Optional<ResourceLocation> dimension, Optional<Boolean> raining, int minLight, Optional<Boolean> daylight)
	{
		private static final MapCodec<EnvironmentMatch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(EnvironmentMatch :: dimension),
				Codec.BOOL.optionalFieldOf("raining").forGetter(EnvironmentMatch :: raining),
				Codec.intRange(0, 15).optionalFieldOf("min_light", 0).forGetter(EnvironmentMatch :: minLight),
				Codec.BOOL.optionalFieldOf("daylight").forGetter(EnvironmentMatch :: daylight)).apply(instance, EnvironmentMatch :: new));
	}

	enum OnContact implements InteractionTrigger
	{
		INSTANCE;

		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.TRIGGERS.get(Database.Interactions.ON_CONTACT);
		}

		@Override
		public boolean fires(Timing time)
		{
			return time.starting();
		}
	}

	private enum OnSeparation implements InteractionTrigger
	{
		INSTANCE;

		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.TRIGGERS.get(Database.Interactions.ON_SEPARATION);
		}

		@Override
		public boolean fires(Timing time)
		{
			return time.ending();
		}
	}

	private record Periodic(int interval, boolean immediate) implements InteractionTrigger
	{
		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.TRIGGERS.get(Database.Interactions.PERIODIC_CONTACT);
		}

		@Override
		public boolean fires(Timing time)
		{
			return !time.ending() && (this.immediate || time.duration() >= this.interval) &&
					(time.lastApplied() < 0 || time.duration() - time.lastApplied() >= this.interval);
		}
	}

	/** Duration is the accumulated exposure of the named cargo, across contact identities. */
	public record Accumulated(String participant, int ticks, double decay) implements InteractionTrigger
	{
		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.TRIGGERS.get(Database.Interactions.ACCUMULATED_CONTACT);
		}

		@Override
		public boolean fires(Timing time)
		{
			return !time.ending() && time.duration() >= this.ticks;
		}
	}

	private record After(int ticks) implements InteractionTrigger
	{
		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.TRIGGERS.get(Database.Interactions.AFTER_CONTACT);
		}

		@Override
		public boolean fires(Timing time)
		{
			return !time.ending() && time.duration() >= this.ticks && time.lastApplied() < 0;
		}
	}

	enum DominantFlow implements InteractionRouting.Policy
	{
		INSTANCE;

		@Override
		public Type<?> type()
		{
			return InteractionTypeReg.ROUTING.get(Database.Interactions.DOMINANT_FLOW);
		}

		@Override
		public Vec3 direction(InteractionContact contact, Collection<InteractionParticipant> roles, RandomSource random)
		{
			double forward = 0;
			double reverse = 0;
			Vec3 axis = contact.axis().normalize();
			for (InteractionParticipant participant : roles)
				if (participant instanceof InteractionParticipant.Cargo cargo)
				{
					double along = cargo.velocity().dot(axis);
					if (along > 0)
						forward += cargo.volume();
					else if (along < 0)
						reverse += cargo.volume();
				}
			return forward > reverse || forward == reverse && random.nextBoolean() ? axis : axis.reverse();
		}
	}
}
