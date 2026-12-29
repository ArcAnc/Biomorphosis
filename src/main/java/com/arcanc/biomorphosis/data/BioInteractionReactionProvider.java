/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.registration.EffectReg;
import com.arcanc.biomorphosis.content.registration.FluidReg;
import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.ResourcePredicates;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionBehaviors;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionEffects;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction.ImpactRule;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionReaction.Role;
import com.arcanc.biomorphosis.content.transport.interaction.WorldAction;
import com.arcanc.biomorphosis.content.transport.interaction.WorldAction.Kind;
import com.arcanc.biomorphosis.data.recipe.builders.InteractionReactionBuilder;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Map;
import java.util.Optional;

public final class BioInteractionReactionProvider extends BioRegistryData
{
	private final Entries<InteractionReaction> reactions = entries(TransportProfileReg.REACTION);
	private final Role host = vessel("host");
	private final Role vessel = vessel("target");

	@Override
	protected void addContent()
	{
		baseReactions();
		animals();
		farming();
		impacts();
		signals();
		thermal();
		tissue();
	}

	private void baseReactions()
	{
		Role tool = InteractionReactionBuilder.participant("tool", InteractionTypeReg.CARGO.get(), InteractionBehaviors.hasItemAbility());
		Role trunk = InteractionReactionBuilder.participant("trunk", InteractionTypeReg.TRUNK.get(),
				InteractionBehaviors.participantType(InteractionTypeReg.TRUNK.get()));
		InteractionReactionBuilder.newBuilder().
				addParticipants(tool, trunk).
				addEffects(InteractionEffects.fellTree(tool, trunk)).
				save(this.reactions :: add, Database.rl("fell_tree"));

		Role block = InteractionReactionBuilder.participant("block", InteractionTypeReg.BLOCK.get(),
				InteractionBehaviors.participantType(InteractionTypeReg.BLOCK.get()));
		InteractionReactionBuilder.newBuilder().priority(-10).
				addParticipants(tool, block).
				addEffects(InteractionEffects.useItemAbility(tool, block)).
				save(this.reactions :: add, Database.rl("item_ability"));

		Role fibres = InteractionReactionBuilder.item("fibres", Items.SUGAR_CANE, 2);
		Role solvent = InteractionReactionBuilder.fluid("solvent", Fluids.WATER, 100);
		peristalticReaction().priority(90).
				addParticipants(fibres, solvent).
				addEffects(InteractionEffects.consume(fibres), InteractionEffects.consume(solvent),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.PAPER)), fibres)).
				save(this.reactions :: add, Database.rl("paper_pulp"));

		Role fuel = InteractionReactionBuilder.item("fuel", Items.COAL, 1);
		Role handle = InteractionReactionBuilder.item("handle", Items.STICK, 1);
		peristalticReaction().priority(90).
				addParticipants(fuel, handle).
				addEffects(InteractionEffects.consume(fuel), InteractionEffects.consume(handle),
						InteractionEffects.createCargo(new StackResources.Item(new ItemStack(Items.TORCH, 4)), handle)).
				save(this.reactions :: add, Database.rl("torch_assembly"));

		Role water = InteractionReactionBuilder.fluid("water", Fluids.WATER);
		Role plant = InteractionReactionBuilder.participant("plant", InteractionTypeReg.BLOCK.get(),
				InteractionBehaviors.randomlyTickingBlock(BioBlockTags.WATERABLE_PLANTS));
		peristalticReaction().
				addParticipants(water, plant).
				addEffects(InteractionEffects.randomTickBlock(plant)).
				save(this.reactions :: add, Database.rl("water_plants"));
	}

	private static InteractionReactionBuilder peristalticReaction()
	{
		return InteractionReactionBuilder.newBuilder().addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get()));
	}

	private static InteractionReactionBuilder reaction(int priority, Role... roles)
	{
		return InteractionReactionBuilder.newBuilder().priority(priority).addParticipants(roles);
	}

	private static Role item(Item item)
	{
		return InteractionReactionBuilder.item("cargo", item, 0);
	}

	private static Role fluid(Fluid fluid)
	{
		return InteractionReactionBuilder.fluid("cargo", fluid);
	}

	private static Role tagged(ResourceLocation tag)
	{
		return InteractionReactionBuilder.cargo("cargo", new ResourcePredicates.Tag(tag), 0);
	}

	private static Role anyItem()
	{
		return InteractionReactionBuilder.cargo("cargo", new ResourcePredicates.ResourceType(TransportReg.ITEM.get()), 0);
	}

	private static Role target(InteractionParticipant.Type type)
	{
		return new Role("target", type, Optional.empty(), 0);
	}

	private static Role vessel(String name)
	{
		return InteractionReactionBuilder.participant(name, InteractionTypeReg.WORLD_OBJECT.get(), InteractionBehaviors.objectType(VesselTypeReg.VESSEL.get()));
	}

	private static Role entity(EntityType<?> type)
	{
		return InteractionReactionBuilder.participant("target", InteractionTypeReg.ENTITY.get(),
				InteractionBehaviors.entityType(Optional.of(type.builtInRegistryHolder()), Optional.empty()));
	}

	private static Role block(Block block, Map<String, String> properties)
	{
		return InteractionReactionBuilder.participant("target", InteractionTypeReg.BLOCK.get(),
				InteractionBehaviors.blockState(Optional.of(block.builtInRegistryHolder()), Optional.empty(), Optional.empty(), properties));
	}

	private static Role blocks(ResourceLocation tag, Map<String, String> properties)
	{
		return InteractionReactionBuilder.participant("target", InteractionTypeReg.BLOCK.get(),
				InteractionBehaviors.blockState(Optional.empty(), Optional.of(TagKey.create(Registries.BLOCK, tag)), Optional.empty(), properties));
	}

	private static Role worldFluid(Fluid fluid)
	{
		return InteractionReactionBuilder.participant("target", InteractionTypeReg.WORLD_FLUID.get(),
				InteractionBehaviors.fluidState(Optional.of(fluid.builtInRegistryHolder()), Optional.empty(), Optional.empty()));
	}

	private static WorldAction action(Kind kind)
	{
		return action(kind, 1, 1, 1);
	}

	private static WorldAction action(Kind kind, int amount, float power, int radius)
	{
		return new WorldAction(kind, "cargo", Optional.of("target"), amount, power, radius,
				Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
	}

	private static WorldAction status(int amount, MobEffectInstance effect)
	{
		// The original data pack omitted neoforge:cures, which decodes to an empty set.
		effect.getCures().clear();
		return new WorldAction(Kind.STATUS, "cargo", Optional.of("target"), amount, 1, 1,
				Optional.empty(), Optional.empty(), Optional.of(effect), Optional.empty());
	}

	private static WorldAction change(Kind kind, int amount, Block block)
	{
		return new WorldAction(kind, "cargo", Optional.of("target"), amount, 1, 1,
				Optional.empty(), Optional.of(block.defaultBlockState()), Optional.empty(), Optional.empty());
	}

	private static WorldAction convert(int amount, TransportResource output, Optional<ResourceLocation> gene)
	{
		return new WorldAction(Kind.CONVERT, "cargo", Optional.of("target"), amount, 1, 1,
				Optional.of(output), Optional.empty(), Optional.empty(), gene);
	}

	private void animals()
	{
		reaction(10, fluid(FluidReg.ACID.still().get()), target(InteractionTypeReg.ENTITY.get()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("corrosive"), true)).
				addEffects(status(25, new MobEffectInstance(EffectReg.ACID, 80, 0))).
				save(this.reactions :: add, Database.rl("animal/acid"));
		reaction(10, fluid(FluidReg.ADRENALINE.still().get()), target(InteractionTypeReg.ENTITY.get())).
				addEffects(status(25, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1))).
				save(this.reactions :: add, Database.rl("animal/adrenaline"));
		reaction(10, item(Items.GOLDEN_APPLE), entity(EntityType.ZOMBIE_VILLAGER)).
				addEffects(action(Kind.CURE)).
				save(this.reactions :: add, Database.rl("animal/cure"));
		reaction(10, tagged(Database.mineRl("swords")), target(InteractionTypeReg.ENTITY.get())).
				impact(new ImpactRule(0.05, false, false, true)).
				addEffects(action(Kind.STRIKE, 1, 6f, 1)).
				save(this.reactions :: add, Database.rl("animal/defend"));
		reaction(10, item(Items.POTION), target(InteractionTypeReg.ENTITY.get())).
				impact(new ImpactRule(0.05, true, false, true)).
				addEffects(action(Kind.POTION)).
				save(this.reactions :: add, Database.rl("animal/dose"));
		reaction(10, fluid(Fluids.WATER), target(InteractionTypeReg.ENTITY.get())).
				addEffects(action(Kind.DOUSE, 25, 1f, 1)).
				save(this.reactions :: add, Database.rl("animal/douse"));
		reaction(10, tagged(ResourceLocation.parse("c:dyes")), entity(EntityType.SHEEP)).
				addEffects(action(Kind.DYE)).
				save(this.reactions :: add, Database.rl("animal/dye"));
		reaction(10, tagged(ResourceLocation.parse("c:armors")), target(InteractionTypeReg.ENTITY.get()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("outfitter"), true)).
				addEffects(action(Kind.EQUIP)).
				save(this.reactions :: add, Database.rl("animal/equip"));
		reaction(10, tagged(ResourceLocation.parse("c:animal_foods")), target(InteractionTypeReg.ENTITY.get())).
				impact(new ImpactRule(0.05, true, false, false)).
				addEffects(action(Kind.FEED)).
				save(this.reactions :: add, Database.rl("animal/feed"));
		reaction(10, fluid(FluidReg.BIOMASS.still().get()), target(InteractionTypeReg.ENTITY.get()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("immune"), true)).
				addEffects(action(Kind.STRIKE, 20, 3f, 1)).
				save(this.reactions :: add, Database.rl("animal/immune"));
		reaction(10, fluid(Fluids.LAVA), target(InteractionTypeReg.ENTITY.get())).
				addEffects(action(Kind.BURN, 25, 5f, 1)).
				save(this.reactions :: add, Database.rl("animal/lava"));
		reaction(10, item(Items.BUCKET), entity(EntityType.COW)).
				addEffects(action(Kind.MILK)).
				save(this.reactions :: add, Database.rl("animal/milk"));
		reaction(10, item(Items.MILK_BUCKET), target(InteractionTypeReg.ENTITY.get())).
				addEffects(action(Kind.CLEANSE)).
				save(this.reactions :: add, Database.rl("animal/milk_cure"));
		reaction(10, item(Items.NAME_TAG), target(InteractionTypeReg.ENTITY.get())).
				addEffects(action(Kind.NAME)).
				save(this.reactions :: add, Database.rl("animal/name"));
		reaction(10, item(Items.SHEARS), target(InteractionTypeReg.ENTITY.get())).
				impact(new ImpactRule(0.05, true, false, false)).
				addEffects(action(Kind.SHEAR)).
				save(this.reactions :: add, Database.rl("animal/shear"));
		reaction(10, item(Items.BOWL), entity(EntityType.MOOSHROOM)).
				addEffects(action(Kind.MILK)).
				save(this.reactions :: add, Database.rl("animal/stew"));
	}

	private void farming()
	{
		reaction(10, item(Items.GLASS_BOTTLE), worldFluid(Fluids.WATER)).
				addEffects(convert(1, new StackResources.Item(PotionContents.createItemStack(Items.POTION, Potions.WATER)), Optional.empty())).
				save(this.reactions :: add, Database.rl("farm/bottle"));
		reaction(10, item(Items.BRUSH), blocks(Database.rl("transport/brushable"), Map.of())).
				trigger(InteractionBehaviors.periodicContact(10)).
				addEffects(action(Kind.BRUSH)).
				save(this.reactions :: add, Database.rl("farm/brush"));
		reaction(10, item(Items.BUCKET), target(InteractionTypeReg.WORLD_FLUID.get()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("pump"), true)).
				addEffects(action(Kind.FILL_BUCKET)).
				save(this.reactions :: add, Database.rl("farm/bucket"));
		reaction(40, tagged(Database.mineRl("shovels")), blocks(Database.mineRl("mineable/shovel"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("miner"), true)).
				addEffects(action(Kind.MINE)).
				save(this.reactions :: add, Database.rl("farm/dig"));
		reaction(10, tagged(Database.rl("transport/buckets")), target(InteractionTypeReg.BLOCK.get()), this.host).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get()),
						InteractionBehaviors.objectProfileTag(this.host, Database.rl("dispenser"), true)).
				addEffects(action(Kind.EMPTY_BUCKET)).
				save(this.reactions :: add, Database.rl("farm/empty"));
		reaction(10, item(Items.BONE_MEAL), target(InteractionTypeReg.BLOCK.get())).
				impact(new ImpactRule(0.05, true, false, true)).
				addEffects(action(Kind.FERTILIZE)).
				save(this.reactions :: add, Database.rl("farm/fertilize"));
		reaction(10, item(Items.FISHING_ROD), worldFluid(Fluids.WATER)).
				trigger(InteractionBehaviors.afterContact(20)).
				addEffects(action(Kind.FISH)).
				save(this.reactions :: add, Database.rl("farm/fish"));
		reaction(45, tagged(Database.mineRl("hoes")), blocks(Database.mineRl("crops"), Map.of())).
				addEffects(action(Kind.HARVEST)).
				save(this.reactions :: add, Database.rl("farm/harvest"));
		reaction(10, item(Items.GLASS_BOTTLE), blocks(Database.mineRl("beehives"), Map.of())).
				addEffects(action(Kind.COLLECT_HONEY)).
				save(this.reactions :: add, Database.rl("farm/honey"));
		reaction(10, fluid(Fluids.WATER), block(Blocks.FARMLAND, Map.of())).
				addEffects(action(Kind.HYDRATE, 10, 1f, 1)).
				save(this.reactions :: add, Database.rl("farm/hydrate"));
		reaction(40, tagged(Database.mineRl("pickaxes")), blocks(Database.mineRl("mineable/pickaxe"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("miner"), true)).
				addEffects(action(Kind.MINE)).
				save(this.reactions :: add, Database.rl("farm/mine"));
		reaction(10, tagged(Database.mineRl("saplings")), blocks(Database.mineRl("dirt"), Map.of())).
				addEffects(action(Kind.PLANT)).
				save(this.reactions :: add, Database.rl("farm/sapling"));
		reaction(10, item(Items.SHEARS), blocks(Database.rl("transport/shearable"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("harvester"), true)).
				addEffects(action(Kind.MINE)).
				save(this.reactions :: add, Database.rl("farm/shear_block"));
		reaction(10, tagged(Database.rl("transport/seeds")), block(Blocks.FARMLAND, Map.of())).
				impact(new ImpactRule(0.05, true, false, false)).
				addEffects(action(Kind.PLANT)).
				save(this.reactions :: add, Database.rl("farm/sow"));
		reaction(10, item(Items.SPONGE), worldFluid(Fluids.WATER)).
				addEffects(action(Kind.ABSORB_WATER)).
				save(this.reactions :: add, Database.rl("farm/sponge"));
		reaction(10, item(Items.TORCH), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.not(InteractionBehaviors.environment(Optional.empty(), Optional.empty(), 8))).
				addEffects(action(Kind.PLANT)).
				save(this.reactions :: add, Database.rl("farm/torch"));
		reaction(10, item(Items.HONEYCOMB), target(InteractionTypeReg.BLOCK.get())).
				addEffects(action(Kind.WAX)).
				save(this.reactions :: add, Database.rl("farm/wax"));
	}

	private void impacts()
	{
		reaction(10, item(Items.ANVIL), target(InteractionTypeReg.ENTITY.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.STRIKE, 1, 14f, 1)).
				save(this.reactions :: add, Database.rl("impact/anvil"));
		reaction(70, item(Items.EGG), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.HATCH)).
				save(this.reactions :: add, Database.rl("impact/egg"));
		reaction(70, fluid(Fluids.LAVA), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(change(Kind.BURST, 1000, Blocks.LAVA)).
				save(this.reactions :: add, Database.rl("impact/lava"));
		reaction(70, item(Items.BONE_MEAL), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST, 1, 1f, 2)).
				save(this.reactions :: add, Database.rl("impact/meal"));
		reaction(40, tagged(Database.mineRl("pickaxes")), blocks(Database.mineRl("mineable/pickaxe"), Map.of())).
				impact(new ImpactRule(0.15, true, true, false)).
				addEffects(action(Kind.MINE)).
				save(this.reactions :: add, Database.rl("impact/mine"));
		reaction(70, item(Items.ENDER_PEARL), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BLINK, 1, 1f, 4)).
				save(this.reactions :: add, Database.rl("impact/pearl"));
		reaction(40, tagged(Database.mineRl("planks")), target(InteractionTypeReg.BLOCK.get())).
				impact(new ImpactRule(0.15, true, true, false)).
				addEffects(action(Kind.PLACE)).
				save(this.reactions :: add, Database.rl("impact/place"));
		reaction(70, item(Items.SPLASH_POTION), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST, 1, 1f, 3)).
				save(this.reactions :: add, Database.rl("impact/potion"));
		reaction(70, item(Items.SAND), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST)).
				save(this.reactions :: add, Database.rl("impact/sand"));
		reaction(70, tagged(Database.rl("transport/seeds")), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST, 1, 1f, 2)).
				save(this.reactions :: add, Database.rl("impact/seeds"));
		reaction(70, item(Items.SLIME_BALL), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BOUNCE, 1, 2f, 1)).
				save(this.reactions :: add, Database.rl("impact/slime"));
		reaction(10, item(Items.SNOWBALL), target(InteractionTypeReg.ENTITY.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.FREEZE, 1, 60f, 1)).
				save(this.reactions :: add, Database.rl("impact/snow"));
		reaction(75, item(Items.TNT), target(InteractionTypeReg.BLOCK.get()), InteractionReactionBuilder.participant("shell", InteractionTypeReg.SHELL.get(),
				InteractionBehaviors.shellProperty(Optional.of(Database.rl("demolition")), Optional.empty(), -1e6, 1e6))).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.EXPLODE, 1, 4f, 1)).
				save(this.reactions :: add, Database.rl("impact/tnt"));
		reaction(70, fluid(Fluids.WATER), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST, 100, 1f, 2)).
				save(this.reactions :: add, Database.rl("impact/water"));
		reaction(70, item(Items.COBWEB), target(InteractionTypeReg.BLOCK.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.BALLISTIC.get())).
				addEffects(action(Kind.BURST)).
				save(this.reactions :: add, Database.rl("impact/web"));
	}

	private void signals()
	{
		reaction(10, anyItem(), block(Blocks.NOTE_BLOCK, Map.of())).
				addEffects(action(Kind.NOTE)).
				save(this.reactions :: add, Database.rl("signal/note"));
		reaction(10, anyItem(), blocks(Database.mineRl("pressure_plates"), Map.of())).
				addEffects(action(Kind.PULSE)).
				save(this.reactions :: add, Database.rl("signal/plate"));
		reaction(10, item(Items.REDSTONE), blocks(Database.mineRl("buttons"), Map.of())).
				addEffects(action(Kind.PULSE)).
				save(this.reactions :: add, Database.rl("signal/pulse"));
		reaction(10, anyItem(), block(Blocks.LIGHTNING_ROD, Map.of("powered", "true")), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("conductive"), true)).
				addEffects(action(Kind.STIMULATE, 1, 2f, 1)).
				save(this.reactions :: add, Database.rl("signal/rod"));
		reaction(10, anyItem(), this.vessel).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get()),
						InteractionBehaviors.objectProfileTag(this.vessel, Database.rl("audible"), true)).
				addEffects(action(Kind.VIBRATION)).
				save(this.reactions :: add, Database.rl("signal/sculk"));
		reaction(10, anyItem(), this.vessel).
				addConditions(InteractionBehaviors.environment(Optional.empty(), Optional.empty(), 14, Optional.of(true)),
						InteractionBehaviors.objectProfileTag(this.vessel, Database.rl("photosensitive"), true)).
				trigger(InteractionBehaviors.periodicContact(10)).
				addEffects(action(Kind.STIMULATE, 1, 1.25f, 1)).
				save(this.reactions :: add, Database.rl("signal/solar"));
	}

	private void thermal()
	{
		reaction(10, anyItem(), block(Blocks.CACTUS, Map.of())).
				trigger(InteractionBehaviors.periodicContact(10)).
				addEffects(action(Kind.ABRADE)).
				save(this.reactions :: add, Database.rl("thermal/cactus"));
		reaction(10, fluid(Fluids.WATER), blocks(Database.mineRl("campfires"), Map.of())).
				impact(new ImpactRule(0.05, true, false, false)).
				addEffects(action(Kind.EXTINGUISH, 25, 1f, 1)).
				save(this.reactions :: add, Database.rl("thermal/campfire"));
		reaction(10, anyItem(), blocks(Database.mineRl("campfires"), Map.of("lit", "true"))).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				trigger(InteractionBehaviors.periodicContact(1, true)).
				addEffects(action(Kind.HEAT, 1, 0.5f, 1)).
				save(this.reactions :: add, Database.rl("thermal/campfire_heat"));
		reaction(10, fluid(FluidReg.ACID.still().get()), blocks(Database.mineRl("planks"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("corrosive"), true)).
				addEffects(change(Kind.CHANGE_BLOCK, 100, Blocks.AIR)).
				save(this.reactions :: add, Database.rl("thermal/corrode"));
		reaction(10, item(Items.WET_SPONGE), worldFluid(Fluids.LAVA)).
				trigger(new InteractionBehaviors.Accumulated("cargo", 5, 0.25)).
				addEffects(convert(1, new StackResources.Item(Items.SPONGE.getDefaultInstance()), Optional.empty())).
				save(this.reactions :: add, Database.rl("thermal/dry"));
		Role fuel = InteractionReactionBuilder.fluid("fuel", Fluids.LAVA, 125);
		reaction(35, anyItem(), fuel).
				reserveContact(false).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				addEffects(InteractionEffects.consume(fuel), new WorldAction(Kind.SMELT, "cargo", Optional.empty(), 1, 1, 1,
						Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())).
				save(this.reactions :: add, Database.rl("thermal/exchange"));
		reaction(10, fluid(Fluids.WATER), blocks(Database.mineRl("fire"), Map.of())).
				impact(new ImpactRule(0.05, true, false, false)).
				addEffects(action(Kind.EXTINGUISH, 25, 1f, 1)).
				save(this.reactions :: add, Database.rl("thermal/extinguish"));
		reaction(10, tagged(Database.rl("transport/flammables")), worldFluid(Fluids.LAVA), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("explosive"), true)).
				addEffects(action(Kind.EXPLODE, 1, 3f, 1)).
				save(this.reactions :: add, Database.rl("thermal/flammable"));
		reaction(10, InteractionReactionBuilder.fluid("cargo", Fluids.WATER, 1000), blocks(Database.rl("transport/cold"), Map.of())).
				trigger(new InteractionBehaviors.Accumulated("cargo", 10, 0.25)).
				addEffects(convert(1000, new StackResources.Item(Items.ICE.getDefaultInstance()), Optional.empty())).
				save(this.reactions :: add, Database.rl("thermal/freeze"));
		reaction(10, anyItem(), blocks(Database.rl("transport/furnaces"), Map.of("lit", "true"))).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				trigger(InteractionBehaviors.periodicContact(1, true)).
				addEffects(action(Kind.HEAT, 1, 0.75f, 1)).
				save(this.reactions :: add, Database.rl("thermal/furnace"));
		reaction(10, fluid(Fluids.LAVA), blocks(Database.mineRl("planks"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("igniter"), true)).
				addEffects(action(Kind.IGNITE, 100, 1f, 1)).
				save(this.reactions :: add, Database.rl("thermal/ignite"));
		reaction(10, item(Items.COPPER_INGOT), block(Blocks.LIGHTNING_ROD, Map.of("powered", "true")), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("conductive"), true)).
				addEffects(convert(1, new StackResources.Item(Items.GOLD_INGOT.getDefaultInstance()), Optional.empty())).
				save(this.reactions :: add, Database.rl("thermal/lightning"));
		reaction(10, anyItem(), block(Blocks.MAGMA_BLOCK, Map.of())).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				trigger(InteractionBehaviors.periodicContact(1, true)).
				addEffects(action(Kind.HEAT, 1, 0.25f, 1)).
				save(this.reactions :: add, Database.rl("thermal/magma"));
		reaction(10, item(Items.ICE), worldFluid(Fluids.LAVA)).
				trigger(new InteractionBehaviors.Accumulated("cargo", 5, 0.25)).
				addEffects(convert(1, new StackResources.Fluid(new FluidStack(Fluids.WATER, 1000)), Optional.empty())).
				save(this.reactions :: add, Database.rl("thermal/melt"));
		reaction(10, fluid(Fluids.WATER), worldFluid(Fluids.LAVA), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("cooling"), true)).
				addEffects(change(Kind.CHANGE_BLOCK, 1000, Blocks.OBSIDIAN)).
				save(this.reactions :: add, Database.rl("thermal/obsidian"));
		reaction(10, tagged(Database.rl("transport/copper")), worldFluid(Fluids.WATER)).
				trigger(new InteractionBehaviors.Accumulated("cargo", 10, 0)).
				addEffects(action(Kind.WEATHER)).
				save(this.reactions :: add, Database.rl("thermal/oxidize"));
		reaction(10, item(Items.FLINT_AND_STEEL), block(Blocks.TNT, Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("igniter"), true)).
				addEffects(action(Kind.PRIME)).
				save(this.reactions :: add, Database.rl("thermal/prime"));
		reaction(10, anyItem(), InteractionReactionBuilder.participant("target", InteractionTypeReg.WORLD_FLUID.get(),
				InteractionBehaviors.fluidState(Optional.empty(), Optional.of(TagKey.create(Registries.FLUID, Database.mineRl("lava"))), Optional.empty()))).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				trigger(InteractionBehaviors.periodicContact(1, true)).
				addEffects(action(Kind.HEAT, 1, 1f, 1)).
				save(this.reactions :: add, Database.rl("thermal/smelt"));
		reaction(10, fluid(Fluids.LAVA), blocks(Database.rl("transport/cold"), Map.of())).
				addEffects(change(Kind.CHANGE_BLOCK, 50, Blocks.WATER)).
				save(this.reactions :: add, Database.rl("thermal/thaw"));
		reaction(10, item(Items.TNT), block(Blocks.REDSTONE_BLOCK, Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("explosive"), true)).
				addEffects(action(Kind.EXPLODE, 1, 4f, 1)).
				save(this.reactions :: add, Database.rl("thermal/trigger"));
	}

	private void tissue()
	{
		reaction(10, tagged(Database.rl("transport/item_collectors")), entity(EntityType.ITEM)).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				addEffects(action(Kind.COLLECT)).
				save(this.reactions :: add, Database.rl("tissue/absorb"));
		reaction(10, item(Items.SLIME_BALL), this.vessel).
				addConditions(InteractionBehaviors.objectProfileTag(this.vessel, Database.rl("coagulant"), true)).
				addEffects(action(Kind.REPAIR, 1, 2f, 1)).
				save(this.reactions :: add, Database.rl("tissue/clot"));
		reaction(10, tagged(Database.rl("transport/fluid_collectors")), target(InteractionTypeReg.WORLD_FLUID.get())).
				addConditions(InteractionBehaviors.medium(TransportReg.PERISTALTIC.get())).
				addEffects(action(Kind.COLLECT_FLUID)).
				save(this.reactions :: add, Database.rl("tissue/collect_fluid"));
		reaction(10, fluid(FluidReg.BIOMASS.still().get()), target(InteractionTypeReg.ENTITY.get()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("sampler"), true)).
				addEffects(convert(25, new StackResources.Fluid(new FluidStack(FluidReg.ADRENALINE.still().get(), 25)), Optional.of(Database.rl("speed")))).
				save(this.reactions :: add, Database.rl("tissue/express_speed"));
		reaction(10, fluid(FluidReg.BIOMASS.still().get()), this.vessel).
				addEffects(action(Kind.REPAIR, 25, 4f, 1)).
				save(this.reactions :: add, Database.rl("tissue/regenerate"));
		reaction(10, fluid(FluidReg.BIOMASS.still().get()), blocks(Database.mineRl("dirt"), Map.of()), this.host).
				addConditions(InteractionBehaviors.objectProfileTag(this.host, Database.rl("grower"), true)).
				addEffects(action(Kind.GROW_NORPH, 100, 1f, 1)).
				save(this.reactions :: add, Database.rl("tissue/spread"));
		reaction(10, fluid(FluidReg.ADRENALINE.still().get()), this.vessel).
				addConditions(InteractionBehaviors.objectProfileTag(this.vessel, Database.rl("muscle"), true)).
				trigger(InteractionBehaviors.periodicContact(10)).
				addEffects(action(Kind.STIMULATE, 1, 1.5f, 1)).
				save(this.reactions :: add, Database.rl("tissue/stimulant"));
	}
}
