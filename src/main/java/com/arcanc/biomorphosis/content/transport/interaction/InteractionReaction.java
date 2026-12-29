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
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Roles are distinct identities, even when two roles use the same type or predicate. */
public record InteractionReaction(int priority, List<Role> participants, List<InteractionCondition> conditions,
								  InteractionTrigger trigger, List<InteractionEffect> effects,
								  InteractionRouting.Target result, InteractionRouting.Policy routing, boolean reserveContact,
								  Optional<ImpactRule> impact)
{
	public InteractionReaction(int priority, List<Role> participants, List<InteractionCondition> conditions,
							   InteractionTrigger trigger, List<InteractionEffect> effects, InteractionRouting.Target result,
							   InteractionRouting.Policy routing, boolean reserveContact)
	{
		this(priority, participants, conditions, trigger, effects, result, routing, reserveContact, Optional.empty());
	}

	public record ImpactRule(double minimumSpeed, boolean soft, boolean only, boolean vesselContact)
	{
		private static final Codec<ImpactRule> CODEC = RecordCodecBuilder.<ImpactRule>create(instance -> instance.group(
				Codec.doubleRange(0, 16).optionalFieldOf("minimum_speed", 0d).forGetter(ImpactRule :: minimumSpeed),
				Codec.BOOL.fieldOf("soft").forGetter(ImpactRule :: soft),
				Codec.BOOL.optionalFieldOf("only", false).forGetter(ImpactRule :: only),
				Codec.BOOL.optionalFieldOf("vessel_contact", false).forGetter(ImpactRule :: vesselContact)).
				apply(instance, ImpactRule :: new)).validate(rule -> Double.isFinite(rule.minimumSpeed) && !(rule.only && rule.vesselContact) ?
				DataResult.success(rule) : DataResult.error(() -> "Invalid impact rule"));
	}

	public static final Codec<InteractionReaction> CODEC = Codec.lazyInitialized(() -> RecordCodecBuilder.<InteractionReaction>create(instance -> instance.group(
			Codec.intRange(-10000, 10000).optionalFieldOf("priority", 0).forGetter(InteractionReaction :: priority),
			InteractionCodecs.nonempty(Role.CODEC, 8).fieldOf("participants").forGetter(InteractionReaction :: participants),
			InteractionCondition.CODEC.sizeLimitedListOf(16).optionalFieldOf("conditions", List.of()).forGetter(InteractionReaction :: conditions),
			InteractionTrigger.CODEC.optionalFieldOf("trigger", InteractionBehaviors.OnContact.INSTANCE).forGetter(InteractionReaction :: trigger),
			InteractionCodecs.nonempty(InteractionEffect.CODEC, 32).fieldOf("effects").forGetter(InteractionReaction :: effects),
			InteractionRouting.Target.CODEC.optionalFieldOf("result", InteractionRouting.Target.DEFAULT).forGetter(InteractionReaction :: result),
			InteractionRouting.Policy.CODEC.optionalFieldOf("routing", InteractionBehaviors.DominantFlow.INSTANCE).forGetter(InteractionReaction :: routing),
			Codec.BOOL.optionalFieldOf("reserve_contact", true).forGetter(InteractionReaction :: reserveContact),
			ImpactRule.CODEC.optionalFieldOf("impact").forGetter(InteractionReaction :: impact)).
			apply(instance, InteractionReaction :: new)).validate(InteractionReaction :: validate));

	public InteractionReaction
	{
		participants = List.copyOf(participants);
		conditions = List.copyOf(conditions);
		effects = List.copyOf(effects);
	}

	private DataResult<InteractionReaction> validate()
	{
		if (this.impact.isPresent() && (this.effects.size() != 1 || !(this.effects.getFirst() instanceof WorldAction action) ||
				!action.supportsImpact() || this.impact.get().soft() == (action.kind() == WorldAction.Kind.STRIKE) ||
				this.trigger != InteractionBehaviors.OnContact.INSTANCE || this.participants.size() != 2))
			return DataResult.error(() -> "Impact requires one supported contact action and two participants");
		Set<String> names = new HashSet<>();
		for (Role role : this.participants)
			if (!names.add(role.name()))
				return DataResult.error(() -> "Duplicate interaction role " + role.name());
		if (this.trigger instanceof InteractionBehaviors.Accumulated exposure && this.participants.stream().
				noneMatch(role -> role.name().equals(exposure.participant()) && role.type() == InteractionTypeReg.CARGO.get()))
			return DataResult.error(() -> "Accumulated contact requires a cargo role: " + exposure.participant());
		Set<String> references = new HashSet<>();
		this.effects.forEach(effect -> references.addAll(effect.references()));
		this.conditions.forEach(condition -> references.addAll(condition.references()));
		this.result.recipientOf().ifPresent(references :: add);
		references.removeAll(names);
		return references.isEmpty() ? DataResult.success(this) : DataResult.error(() -> "Unknown interaction roles " + references);
	}

	public record Role(String name, InteractionParticipant.Type type, Optional<InteractionPredicate> predicate, int amount)
	{
		private static final Codec<Role> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("name").forGetter(Role :: name),
				InteractionTypeReg.PARTICIPANTS.byNameCodec().fieldOf("type").forGetter(Role :: type),
				InteractionPredicate.CODEC.optionalFieldOf("predicate").forGetter(Role :: predicate),
				Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("amount", 0).forGetter(Role :: amount)).
				apply(instance, Role :: new));

		boolean matches(InteractionParticipant participant)
		{
			return this.type == participant.key().type() &&
					(this.amount == 0 || participant.resource().filter(resource -> resource.amount() >= this.amount).isPresent()) &&
					this.predicate.filter(rule -> !rule.test(participant)).isEmpty();
		}
	}
}
