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
import com.arcanc.biomorphosis.data.recipe.builders.InteractionReactionBuilder;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.RegistryOps;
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
			PackOutput.PathProvider paths = this.pack.createPathProvider(PackOutput.Target.DATA_PACK, Database.Interactions.REACTIONS);
			RegistryOps<JsonElement> ops = provider.createSerializationContext(JsonOps.INSTANCE);
			LinkedHashMap<ResourceLocation, JsonElement> reactions = new LinkedHashMap<ResourceLocation, JsonElement>();
			buildReactions((id, reaction) ->
			{
				if (reactions.containsKey(id))
					throw new IllegalStateException("Duplicate transport reaction " + id);
				JsonElement json = InteractionReaction.CODEC.encodeStart(ops, reaction).
						getOrThrow(error -> new IllegalStateException("Invalid transport reaction " + id + ": " + error));
				reactions.put(id, json);
			});
			CompletableFuture[] files = reactions.entrySet().stream().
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
		InteractionReaction.Role tool = InteractionReactionBuilder.participant("tool", InteractionTypes.CARGO.get(), InteractionBehaviors.hasItemAbility());
		InteractionReaction.Role trunk = InteractionReactionBuilder.participant("trunk", InteractionTypes.TRUNK.get(),
				InteractionBehaviors.participantType(InteractionTypes.TRUNK.get()));
		InteractionReactionBuilder.newBuilder().
				addParticipants(tool, trunk).
				addEffects(InteractionEffects.fellTree(tool, trunk)).
				save(output, Database.rl("fell_tree"));

		InteractionReaction.Role block = InteractionReactionBuilder.participant("block", InteractionTypes.BLOCK.get(),
				InteractionBehaviors.participantType(InteractionTypes.BLOCK.get()));
		InteractionReactionBuilder.newBuilder().priority(-10).
				addParticipants(tool, block).
				addEffects(InteractionEffects.useItemAbility(tool, block)).
				save(output, Database.rl("item_ability"));

		InteractionReaction.Role fibres = InteractionReactionBuilder.item("fibres", Items.SUGAR_CANE, 2);
		InteractionReaction.Role solvent = InteractionReactionBuilder.fluid("solvent", Fluids.WATER, 100);
		peristalticReaction().priority(90).
				addParticipants(fibres, solvent).
				addEffects(InteractionEffects.consume(fibres), InteractionEffects.consume(solvent),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.PAPER)), fibres)).
				save(output, Database.rl("paper_pulp"));

		InteractionReaction.Role fuel = InteractionReactionBuilder.item("fuel", Items.COAL, 1);
		InteractionReaction.Role handle = InteractionReactionBuilder.item("handle", Items.STICK, 1);
		peristalticReaction().priority(90).
				addParticipants(fuel, handle).
				addEffects(InteractionEffects.consume(fuel), InteractionEffects.consume(handle),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.TORCH, 4)), handle)).
				save(output, Database.rl("torch_assembly"));

		InteractionReaction.Role water = InteractionReactionBuilder.fluid("water", Fluids.WATER);
		InteractionReaction.Role plant = InteractionReactionBuilder.participant("plant", InteractionTypes.BLOCK.get(),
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
