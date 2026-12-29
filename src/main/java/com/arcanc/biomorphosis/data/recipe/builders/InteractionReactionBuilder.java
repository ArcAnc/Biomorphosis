/**
 * @author ArcAnc
 * Created at: 18.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.recipe.builders;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.transport.ResourcePredicate;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionBehaviors;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCondition;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEffect;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionPredicate;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction.Role;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionRouting;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

public final class InteractionReactionBuilder
{
	private final List<Role> participants = new ArrayList<>();
	private final List<InteractionCondition> conditions = new ArrayList<>();
	private final List<InteractionEffect> effects = new ArrayList<>();
	private int priority;
	private boolean reserveContact = true;
	private Optional<InteractionReaction.ImpactRule> impact = Optional.empty();
	private InteractionTrigger trigger = InteractionBehaviors.onContact();
	private InteractionRouting.Target result = InteractionRouting.Target.DEFAULT;
	private InteractionRouting.Policy routing = InteractionBehaviors.dominantFlow();

	private InteractionReactionBuilder()
	{
	}

	public static InteractionReactionBuilder newBuilder()
	{
		return new InteractionReactionBuilder();
	}

	public static Role item(String name, ItemLike item, int amount)
	{
		return cargo(name, new ResourcePredicates.ItemMatch(item.asItem().builtInRegistryHolder()), amount);
	}

	public static Role fluid(String name, Fluid fluid, int amount)
	{
		return cargo(name, new ResourcePredicates.FluidMatch(fluid.builtInRegistryHolder()), amount);
	}

	public static Role fluid(String name, Fluid fluid)
	{
		return fluid(name, fluid, 0);
	}

	public static Role cargo(String name, ResourcePredicate predicate, int amount)
	{
		return new Role(name, InteractionTypeReg.CARGO.get(), Optional.of(new InteractionPredicate.Resource(predicate)), amount);
	}

	public static Role participant(String name, InteractionParticipant.Type type, InteractionPredicate predicate)
	{
		return new Role(name, type, Optional.of(predicate), 0);
	}

	public InteractionReactionBuilder priority(int priority)
	{
		this.priority = priority;
		return this;
	}

	public InteractionReactionBuilder addParticipants(Role... participants)
	{
		this.participants.addAll(List.of(participants));
		return this;
	}

	public InteractionReactionBuilder addConditions(InteractionCondition... conditions)
	{
		this.conditions.addAll(List.of(conditions));
		return this;
	}

	public InteractionReactionBuilder trigger(InteractionTrigger trigger)
	{
		this.trigger = trigger;
		return this;
	}

	public InteractionReactionBuilder addEffects(InteractionEffect... effects)
	{
		this.effects.addAll(List.of(effects));
		return this;
	}

	public InteractionReactionBuilder result(InteractionRouting.Target result)
	{
		this.result = result;
		return this;
	}

	public InteractionReactionBuilder reserveContact(boolean reserve)
	{
		this.reserveContact = reserve;
		return this;
	}

	public InteractionReactionBuilder routing(InteractionRouting.Policy routing)
	{
		this.routing = routing;
		return this;
	}

	public InteractionReactionBuilder impact(InteractionReaction.ImpactRule rule)
	{
		this.impact = Optional.of(rule);
		return this;
	}

	public InteractionReaction build()
	{
		return new InteractionReaction(this.priority, this.participants, this.conditions, this.trigger, this.effects, this.result, this.routing, this.reserveContact, this.impact);
	}

	public void save(BiConsumer<ResourceLocation, InteractionReaction> output, ResourceLocation id)
	{
		output.accept(id, build());
	}
}
