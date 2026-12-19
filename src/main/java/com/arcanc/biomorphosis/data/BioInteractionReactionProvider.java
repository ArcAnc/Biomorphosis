/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionBehaviors;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEffects;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTypes;
import com.arcanc.biomorphosis.data.recipe.builders.InteractionReactionBuilder;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/** Validates and encodes the bundled reactions with the same registry-aware codec as datapacks. */
public record BioInteractionReactionProvider(PackOutput pack, CompletableFuture<HolderLookup.Provider> registries) implements DataProvider
{
	@Override
	public CompletableFuture<?> run(CachedOutput output)
	{
		return this.registries.thenCompose(provider ->
		{
			var paths = this.pack.createPathProvider(PackOutput.Target.DATA_PACK, Database.Interactions.REACTIONS);
			var ops = provider.createSerializationContext(JsonOps.INSTANCE);
			var reactions = new LinkedHashMap<ResourceLocation, JsonElement>();
			buildReactions((id, reaction) ->
			{
				if (reactions.containsKey(id))
					throw new IllegalStateException("Duplicate transport reaction " + id);
				var json = InteractionReaction.CODEC.encodeStart(ops, reaction).
						getOrThrow(error -> new IllegalStateException("Invalid transport reaction " + id + ": " + error));
				reactions.put(id, json);
			});
			var files = reactions.entrySet().stream().
					map(entry -> DataProvider.saveStable(output, entry.getValue(), paths.json(entry.getKey()))).
					toArray(CompletableFuture[] :: new);
			return CompletableFuture.allOf(files);
		});
	}

	@Override
	public String getName()
	{
		return "Biomorphosis transport reactions";
	}

	private static void buildReactions(BiConsumer<ResourceLocation, InteractionReaction> output)
	{
		var fibres = InteractionReactionBuilder.item("fibres", Items.SUGAR_CANE, 2);
		var solvent = InteractionReactionBuilder.fluid("solvent", Fluids.WATER, 100);
		peristalticReaction().priority(90).
				addParticipants(fibres, solvent).
				addEffects(InteractionEffects.consume(fibres), InteractionEffects.consume(solvent),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.PAPER)), fibres)).
				save(output, Database.rl("paper_pulp"));

		var fuel = InteractionReactionBuilder.item("fuel", Items.COAL, 1);
		var handle = InteractionReactionBuilder.item("handle", Items.STICK, 1);
		peristalticReaction().priority(90).
				addParticipants(fuel, handle).
				addEffects(InteractionEffects.consume(fuel), InteractionEffects.consume(handle),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.TORCH, 4)), handle)).
				save(output, Database.rl("torch_assembly"));

		var hotFluid = InteractionReactionBuilder.fluid("hot_fluid", Fluids.LAVA, 100);
		var vessel = InteractionReactionBuilder.participant("vessel", InteractionTypes.WORLD_OBJECT.get(),
				InteractionBehaviors.objectType(VesselTypes.VESSEL.get()));
		peristalticReaction().priority(100).
				addParticipants(hotFluid, vessel).
				addConditions(InteractionBehaviors.not(InteractionBehaviors.objectProfileTag(vessel, Database.rl("heat_resistant")))).
				trigger(InteractionBehaviors.periodicContact(20)).
				addEffects(InteractionEffects.damageObject(vessel, 10)).
				save(output, Database.rl("lava_tissue"));

		var water = InteractionReactionBuilder.fluid("water", Fluids.WATER);
		var plant = InteractionReactionBuilder.participant("plant", InteractionTypes.BLOCK.get(),
				InteractionBehaviors.randomlyTickingBlock(BioBlockTags.WATERABLE_PLANTS));
		peristalticReaction().
				addParticipants(water, plant).
				addEffects(InteractionEffects.randomTickBlock(plant)).
				save(output, Database.rl("water_plants"));
	}

	private static InteractionReactionBuilder peristalticReaction()
	{
		return InteractionReactionBuilder.newBuilder().addConditions(InteractionBehaviors.medium(TransportRegistries.PERISTALTIC.get()));
	}
}
