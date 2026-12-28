/**
 * @author ArcAnc
 * Created at: 29.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.lang;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurret;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.peristalsis.ReceptorStatus;
import com.arcanc.biomorphosis.util.Database;
import com.google.common.base.Preconditions;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.concurrent.CompletableFuture;

public class EnUsProvider extends LanguageProvider
{
	private final CompletableFuture<HolderLookup.Provider> lookupProvider;

	public EnUsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider)
	{
		super(output, Database.MOD_ID, "en_us");
		this.lookupProvider = lookupProvider;
	}

	@Override
	protected void addTranslations()
	{

		this.addItem(Registration.ItemReg.FLESH_PIECE, "Piece Of Flesh");
		this.addBlock(Registration.BlockReg.FLESH, "Flesh Block");
		this.addItem(Registration.ItemReg.BOOK, "Guide");
		this.addItem(Registration.ItemReg.QUEENS_BRAIN, "Queen's Brain");
		this.addItem(Registration.ItemReg.ANTENNAS, "Antennas");
		this.addItem(Registration.ItemReg.GUARD_ARMOR_PIECE, "Guard Armor Piece");
		this.addItem(Registration.ItemReg.INFESTOR_STING, "Infestor Sting");
		this.addItem(Registration.ItemReg.SWARMLING_HEAD, "Swarmling Head");
		this.addItem(Registration.ItemReg.ZIRIS_WING, "Ziris Wing");
		this.addItem(Registration.ItemReg.WRENCH, "Manipulator");
		this.addItem(Registration.ItemReg.RECEPTOR_FILTER, "Receptor Filter");
		this.addItem(Registration.ItemReg.SQUAD_COMMANDER, "Synaptic Relay");
		this.addItem(Registration.ItemReg.FORGE_UPGRADE, "Gene Optimizer");
		this.addItem(Registration.ItemReg.CAPSULE_RESIDUE, "Residual Fluid Capsule");
		this.addItem(Registration.ItemReg.FLUID_CAPSULE, "Fluid Capsule");
		this.addItem(Registration.ItemReg.INJECTOR, "Injector");
		this.addItem(Registration.ItemReg.MEAT_MELON_SEEDS, "Meat Melon Seeds");
		this.addItem(Registration.ItemReg.FLESH_HOE, "Flesh Hoe");
		this.addItem(Registration.ItemReg.LIFELESS_BOOTS, "Lifeless Boots");
		this.addItem(Registration.ItemReg.LIFELESS_CHESTPLATE, "Lifeless Chestplate");
		this.addItem(Registration.ItemReg.LIFELESS_HELMET, "Lifeless Helmet");
		this.addItem(Registration.ItemReg.LIFELESS_LEGGINGS, "Lifeless Leggings");
		this.add(Database.GUI.FluidCapsule.EMPTY, "Empty");
		this.add(Database.GUI.FluidCapsule.AMOUNT, "%s / %s mB");

		this.add(Database.SquadControl.ABILITIES, "Squad abilities");
		this.add(Database.SquadControl.ABILITIES_CAST, "Squad %s: %s units used their ability.");
		this.add(Database.SquadControl.CONTROL, "Synaptic control: %s/%s");
		this.add(Database.SquadControl.CONTROL_FULL, "Not enough synaptic control for this creature (%s/%s).");
		this.add(Database.SquadControl.CONTROL_OVER_LIMIT, "Synaptic control: %s/%s. New units are blocked and abilities take longer to recharge.");
		this.add(Database.SquadControl.NO_ABILITY_READY, "No units in range can use their ability now.");
		this.add(Database.SquadControl.BLOCK, "Block");
		this.add(Database.SquadControl.LINE, "Line");
		this.add(Database.SquadControl.COLUMN, "Column");
		this.add(Database.SquadControl.ASSIGNED, "%s joined squad %s.");
		this.add(Database.SquadControl.ATTACK, "Attack");
		this.add(Database.SquadControl.ATTACK_HINT, "Aim at an enemy before opening this menu.");
		this.add(Database.SquadControl.EMPTY, "The active squad has no members.");
		this.add(Database.SquadControl.FOLLOW, "Follow");
		this.add(Database.SquadControl.FREE, "Free");
		this.add(Database.SquadControl.HOLD, "Hold");
		this.add(Database.SquadControl.MOVE, "Move");
		this.add(Database.SquadControl.NO_ATTACK_TARGET, "Aim at a nearby enemy to order an attack.");
		this.add(Database.SquadControl.NO_SQUAD, "Choose a squad slot.");
		this.add(Database.SquadControl.NO_TARGET, "Aim at a nearby block to set the destination.");
		this.add(Database.SquadControl.STATUS, "Squad %s | %s members | %s");
		this.add(Database.SquadControl.TITLE, "Swarm Orders");
		this.add(Database.SquadControl.OTHER_OWNER, "%s belongs to another player.");
		this.add(Database.SquadControl.UNOWNED, "%s has no owner.");
		this.add(Database.SquadControl.UNASSIGNED, "%s left squad %s.");


		this.add(Database.GUI.LarvaMorph.FED, "Deposited %s. Right-click with an empty main hand to view recipes.");
		this.add(Database.GUI.LarvaMorph.FEED, "Feed with right-click");
		this.add(Database.GUI.LarvaMorph.NO_RECIPES, "No recipes fit these ingredients.");
		this.add(Database.GUI.LarvaMorph.REFUND, "Return ingredients");
		this.add(Database.GUI.LarvaMorph.RESULT, "%s · %ss");
		this.add(Database.GUI.LarvaMorph.START, "Start morph");
		this.add(Database.GUI.LarvaMorph.TITLE, "Larva morphing");
		this.add(Database.GUI.LarvaMorph.MORPHING, "Morphing: %s s remaining.");
		this.add(Database.GUI.LarvaMorph.READY, "Deposited %s. Right-click with an empty main hand to choose a ready recipe.");
		this.add(Database.GUI.LarvaMorph.REFUNDED, "Ingredients returned.");
		this.add(Database.GUI.LarvaMorph.REJECTED, "This item does not fit the current ingredients.");
		this.add(Database.GUI.LarvaMorph.RESERVED, "Another player is preparing this larva.");
		this.add(Database.GUI.LarvaMorph.STARTED, "Morphing into %s.");
		this.add(Database.GUI.LarvaMorph.WAITING, "Morphing is complete. Clear space around the larva.");
		this.add(Database.GUI.LarvaMorph.WAITING_FOR_CONTROL, "Waiting for control capacity");

		this.add(Database.GUI.OrganicArmorInventory.TITLE, "Inventory");
		this.add(Database.GUI.OrganicArmorInventory.BUTTON, "Organic armor");
		this.add(Database.GUI.OrganicArmorInventory.EFFECTS, "Organic armor effects");
		this.add(Database.GUI.OrganicArmorInventory.NO_ARMOR, "No organic armor installed");
		this.add(Database.GUI.OrganicArmorInventory.ARMOR, "Armor: %s");

		this.addBlock(Registration.BlockReg.NORPH, "Norph");
		this.addBlock(Registration.BlockReg.NORPH_OVERLAY, "Norph");
		this.addBlock(Registration.BlockReg.NORPH_STAIRS, "Norph Stairs");
		this.addBlock(Registration.BlockReg.NORPH_SOURCE, "Norph Source");
		this.addBlock(Registration.BlockReg.FLUID_STORAGE, "Fluid Reservoir");
		this.addBlock(Registration.BlockReg.BALLISTIC_LAUNCHER, "Ballistic Launcher");
		this.addBlock(Registration.BlockReg.BALLISTIC_RECEIVER, "Ballistic Receiver");
		this.add(Database.GUI.Construction.SPLEEN_TITLE, "Spleen");
		this.add(Database.GUI.Construction.SPLEEN_BLOCKED, "Not enough room for a spleen");
		this.add(Database.GUI.Construction.SPLEEN_OCCUPIED, "Empty the spleen first");
		this.add(Database.GUI.Construction.SPLEEN_HINT, "Take items or fill a container");
		this.add("biomorphosis.ballistics.aim", "Aim launcher");
		this.add("biomorphosis.ballistics.limits_title", "Launcher · shot thresholds");
		this.add("biomorphosis.ballistics.limits_no_items", "No items");
		this.add("biomorphosis.ballistics.limits_no_fluid", "No fluid");
		this.add("biomorphosis.ballistics.limits_items", "Min. items");
		this.add("biomorphosis.ballistics.limits_fluid", "Min. fluid (mB)");
		this.add("biomorphosis.ballistics.limits_mass", "Min. total mass");
		this.add("biomorphosis.ballistics.limits_hint", "0 disables a limit · Shift for ×10 steps");
		this.add("biomorphosis.ballistics.limits_invalid", "Check quantities and mass");
		this.add("biomorphosis.ballistics.limits_apply", "Apply");
		this.add("biomorphosis.ballistics.limits_reset", "Reset");
		this.add("biomorphosis.ballistics.limits_aim", "Aim or link a reachable receiver");
		this.add("biomorphosis.ballistics.limits_ready", "Payload ready · %s");
		this.add("biomorphosis.ballistics.limits_capacity", "Threshold unreachable · shot limit %s");
		this.add("biomorphosis.ballistics.limits_wait", "Waiting for a suitable payload");
		this.add("biomorphosis.ballistics.limits_stats", "Mass %s   Speed %s   Launch energy %s");
		this.add("biomorphosis.ballistics.limits_saved", "Launcher limits saved.");
		this.add("biomorphosis.ballistics.limits_failed", "Could not save limits. Face the launcher with an empty hand.");
		this.add("biomorphosis.ballistics.aim_payload", "Load %s   Mass %s   Impact energy %s");
		this.add("biomorphosis.ballistics.aim_impossible", "Penetration unavailable for this shot");
		this.add("biomorphosis.ballistics.aim_enough", "Enough energy for glass · minimum %s");
		this.add("biomorphosis.ballistics.aim_requires", "Glass needs at least %s in one shot");
		this.add("biomorphosis.ballistics.aim_angles", "Yaw %s°   Elevation %s°   Speed %s blocks/tick");
		this.add("biomorphosis.ballistics.aim_controls", "RMB / Enter to save     Esc to cancel");
		this.add("biomorphosis.ballistics.aim_failed", "Could not save aim. Stay near the launcher with the Manipulator.");
		this.add("biomorphosis.ballistics.aim_fragile", "Possible penetration · path beyond %s blocks unknown");
		this.add("biomorphosis.ballistics.aim_impact", "Obstacle hit · %s blocks");
		this.add("biomorphosis.ballistics.aim_limit", "Prediction limit · %s blocks");
		this.add("biomorphosis.ballistics.aim_portal", "Portal entry · %s blocks");
		this.add("biomorphosis.ballistics.aim_receiver", "Receiver in path · %s blocks");
		this.add("biomorphosis.ballistics.aim_unloaded", "Unloaded terrain · %s blocks");
		this.add("biomorphosis.ballistics.aim_move", "Drag / arrows to aim   Scroll for power   Shift for precision");
		this.add("biomorphosis.ballistics.aim_saved", "Manual aim saved. Any compatible receiver can catch the shot.");
		this.add("biomorphosis.ballistics.selected", "Receiver selected at %s.");
		this.add("biomorphosis.ballistics.select_first", "Use the Manipulator on a receiver first.");
		this.add("biomorphosis.ballistics.invalid_receiver", "Choose a loaded receiver within 48 blocks.");
		this.add("biomorphosis.ballistics.linked_low", "Launcher linked to %s with a low arc.");
		this.add("biomorphosis.ballistics.linked_high", "Launcher linked to %s with a high arc.");
		this.add("biomorphosis.ballistics.held", "%s  %s × %s at %s");
		this.add("biomorphosis.ballistics.profile", "Launcher shell profile set to %s.");
		this.add("biomorphosis.ballistics.profile_failed", "Cannot set shell profile %s. Check the profile and launcher settings.");
		this.add("biomorphosis.ballistics.recovered", "Recovered ballistic cargo %s.");
		this.add("biomorphosis.ballistics.recovery_failed", "Could not recover ballistic cargo %s.");
		this.addBlock(Registration.BlockReg.FLUID_TRANSMITTER, "Peristaltic Transmitter");
		this.addBlock(Registration.BlockReg.CRUSHER, "Crusher");
		this.addBlock(Registration.BlockReg.SQUEEZER, "Squeezer");
		this.addBlock(Registration.BlockReg.LURE_CAMPFIRE, "Lure Campfire");
		this.addBlock(Registration.BlockReg.STOMACH, "Organic Reprocessor");
		this.addBlock(Registration.BlockReg.CATCHER, "Biofluid Extractor");
		this.addBlock(Registration.BlockReg.FORGE, "BioForge");
		this.addBlock(Registration.BlockReg.MULTIBLOCK_FLUID_STORAGE, "Expandable Fluid Storage");
		this.addBlock(Registration.BlockReg.MULTIBLOCK_MORPHER, "Morpher");
		this.addBlock(Registration.BlockReg.MULTIBLOCK_CHAMBER, "Chamber");
		this.addBlock(Registration.BlockReg.PROP_0, "Pile of Junk");
		this.addBlock(Registration.BlockReg.PROP_1, "Pile of Junk");
		this.addBlock(Registration.BlockReg.PROP_2, "Pile of Junk");
		this.addBlock(Registration.BlockReg.GLOW_MOSS, "Glow Moss");
		this.addBlock(Registration.BlockReg.MOSS, "Moss");
		this.addBlock(Registration.BlockReg.HANGING_MOSS, "Hanging Moss");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_0, "Norphed Dirt");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_STAIR_0, "Norphed Dirt Stairs");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_SLAB_0, "Norphed Dirt Slab");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_1, "Norphed Dirt");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_STAIR_1, "Norphed Dirt Stairs");
		this.addBlock(Registration.BlockReg.NORPHED_DIRT_SLAB_1, "Norphed Dirt Slab");
		this.addBlock(Registration.BlockReg.INNER, "Inner");
		this.addBlock(Registration.BlockReg.ROOF, "Roof");
		this.addBlock(Registration.BlockReg.ROOF_STAIRS, "Roof Stairs");
		this.addBlock(Registration.BlockReg.ROOF_SLAB, "Roof Slab");
		this.addBlock(Registration.BlockReg.ROOF_DIRT, "Roof Dirt");
		this.addBlock(Registration.BlockReg.TRAMPLED_DIRT, "Trampled Dirt");
		this.addBlock(Registration.BlockReg.HIVE_DECO, "Hive");
		this.addBlock(Registration.BlockReg.EGGS_DECO, "Eggs");
		this.addBlock(Registration.BlockReg.CHEST, "Swarm Chest");
		this.addBlock(Registration.BlockReg.MULTIBLOCK_TURRET, "Turret");
		this.addBlock(Registration.BlockReg.MULTIBLOCK_CHRYSALIS, "Chrysalis");
		this.addBlock(Registration.BlockReg.MEAT_MELON_BLOCK, "Meat Melon");
		this.addBlock(Registration.BlockReg.MEAT_MELON_STEM,  "Meat Melon Stem");
		this.addBlock(Registration.BlockReg.BIO_FARMLAND, "Norphed Farmland");
		this.addBlock(Registration.BlockReg.NORPHED_STONE, "Norphed Stone");
		this.addBlock(Registration.BlockReg.BIO_SHIT, "Shit");
		this.addBlock(Registration.BlockReg.BIO_BUSH, "Bush");

		this.addFluidDescription(Registration.FluidReg.BIOMASS, "Biomass");
		this.addFluidDescription(Registration.FluidReg.ACID, "Acid");
		this.addFluidDescription(Registration.FluidReg.ADRENALINE, "Adrenaline");

		this.addEntity(Registration.EntityReg.MOB_QUEEN, "Queen", Database.GUI.Sounds.QUEEN, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_QUEEN_GUARD, "Queen Guard", Database.GUI.Sounds.GUARD, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_KSIGG, "Ksigg", Database.GUI.Sounds.KSIGG, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_LARVA, "Larva", Database.GUI.Sounds.LARVA, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_ZIRIS, "Ziris", Database.GUI.Sounds.ZIRIS, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_INFESTOR, "Infestor", Database.GUI.Sounds.INFESTOR, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_SWARMLING, "Swarmling", Database.GUI.Sounds.SWARMLING, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_WORKER,"Worker", Database.GUI.Sounds.WORKER, "stridulates");
		this.addEntity(Registration.EntityReg.MOB_MELON_MAW, "Melonmaw", Database.GUI.Sounds.MELONMAW, "screeches" );
		this.addEntity(Registration.EntityReg.MOB_BASE_SOLDIER,"Soldier", Database.GUI.Sounds.SOLDIER, "yawns");
		this.addEntity(Registration.EntityReg.MOB_BASE_SERGEANT,"Sergeant", Database.GUI.Sounds.SERGEANT, "yawns");
		this.addEntity(Registration.EntityReg.MOB_BASE_CAPTAIN,"Captain", Database.GUI.Sounds.CAPTAIN, "yawns");
		this.addEntity(Registration.EntityReg.MOB_BASE_BLACKSMITH,"Blacksmith", Database.GUI.Sounds.BLACKSMITH, "yawns");
		this.addEntityType(Registration.EntityReg.PROJECTILE_TURRET.getEntityHolder(), "Turret Projectile");
		this.addEntityType(Registration.EntityReg.PROJECTILE_ZIRIS.getEntityHolder(), "Ziris Acid Projectile");

		//-----------------------------
		// JADE

		//this.add("config.jade.plugin_" + Database.JadeInfo.IDs.FLUID_RENDERER.toLanguageKey(), "Test Fluid Render");
		//this.add(Database.JadeInfo.Translations.FLUID_AMOUNT, "%s Amount: %s/%s");

		//-----------------------------
		// JEI

		this.add(Database.Integration.JeiInfo.CHAMBER_RECIPE_NAME, "Chamber");
		this.add(Database.Integration.JeiInfo.CRUSHER_RECIPE_NAME, "Crusher");
		this.add(Database.Integration.JeiInfo.SQUEEZER_RECIPE_NAME, "Squeezer");
		this.add(Database.Integration.JeiInfo.STOMACH_RECIPE_NAME, "Organic Reprocessor");
		this.add(Database.Integration.JeiInfo.FORGE_RECIPE_NAME, "BioForge");

		this.add(Database.Integration.JeiInfo.REQUIRED, "Required");
		this.add(Database.Integration.JeiInfo.OPTIONAL, "Optional");
		this.add(Database.Integration.JeiInfo.PER_TICK, "%s mB/tick");
		this.add(Database.Integration.JeiInfo.WITH_ADRENALINE, "x%s Speed");
		this.add(Database.Integration.JeiInfo.WITH_ACID, "x%s Output");

		//-----------------------------
		//BOOK
		this.add(Database.GUI.GuideBook.Chapters.TITLE.langKey(), "</item;minecraft:writable_book/>Patch Notes");
		this.add(Database.GUI.GuideBook.Chapters.BASIC.langKey(), "</block;minecraft:dirt/>Basic Info");
		this.add(Database.GUI.GuideBook.Chapters.ADVANCED.langKey(), "</block;minecraft:beacon/>Advanced Chapter");
		this.add(Database.GUI.GuideBook.Chapters.LARVA.langKey(), "</item;biomorphosis:spawning_egg_larva/>Larva and Mutation");

		this.add(Database.GUI.GuideBook.Pages.V001.titleLangKey(), "Version: 0.0.1");
		this.add(Database.GUI.GuideBook.Pages.V001.textLangKey(), "\u2022 Initial Demo release");
		this.add(Database.GUI.GuideBook.Pages.V002.titleLangKey(), "Version: 0.0.2");
		this.add(Database.GUI.GuideBook.Pages.V002.textLangKey(), "\u2022 Added some decorative blocks");
		this.add(Database.GUI.GuideBook.Pages.V003.titleLangKey(), "Version: 0.0.3");
		this.add(Database.GUI.GuideBook.Pages.V003.textLangKey(), "\u2022 Added 2 new decorative blocks \n\u2022 Fixed wrong model on Norphed Dirt \n\u2022 Adjusted Infestor Size");
		this.add(Database.GUI.GuideBook.Pages.V004.titleLangKey(), "Version: 0.0.4");
		this.add(Database.GUI.GuideBook.Pages.V004.textLangKey(), "\u2022 Finally fixed decorative hive sound \n\u2022 Roof block now spread normally \n\u2022 Removed 2 step sounds. They was too loud \n\u2022 Changed Hive sound frequency. Early it was too rare \n\u2022 Added Queen Guard \n\u2022 Added Worker \n\u2022 Added Eggs Block \n\u2022 Start Working under Swarm Village");
		this.add(Database.GUI.GuideBook.Pages.V005.titleLangKey(), "Version: 0.0.5");
		this.add(Database.GUI.GuideBook.Pages.V005.textLangKey(), "\u2022 First version of village generation \n\u2022 A bit reworked multiblocks, now it's can have voxel shape of original block, but I still want more. Fully custom voxel shape will be top. And get rid from blockState to itemStack");
		this.add(Database.GUI.GuideBook.Pages.V006.titleLangKey(), "Version: 0.0.6");
		this.add(Database.GUI.GuideBook.Pages.V006.textLangKey(), "\u2022 Small internal changes and filled up book \n\u2022 Fixed entities not attacked and crash by missing sound. \n\u2022 A bit changed descriptions in book \n\u2022 A bit nerfed Queen Guard. He was have too much armor");
		this.add(Database.GUI.GuideBook.Pages.V007.titleLangKey(), "Version: 0.0.7");
		this.add(Database.GUI.GuideBook.Pages.V007.textLangKey(), "\u2022 Renamed lymph into acid \n\u2022 Changed recipes to work with float values of fluids \n\u2022 Added Squeezer");
		this.add(Database.GUI.GuideBook.Pages.V0071.titleLangKey(), "Version: 0.0.7.1");
		this.add(Database.GUI.GuideBook.Pages.V0071.textLangKey(), "\u2022 Added an overlay to the Manipulator to explain how it works");
		this.add(Database.GUI.GuideBook.Pages.V008.titleLangKey(), "Version: 0.0.8");
		this.add(Database.GUI.GuideBook.Pages.V008.textLangKey(), "\u2022 Added turret for base defence \n\u2022 Added first version of palladin orders with some world gen \n\u2022 Changed model for norph blocks");
		this.add(Database.GUI.GuideBook.Pages.V0081.titleLangKey(), "Version: 0.0.8.1");
		this.add(Database.GUI.GuideBook.Pages.V0081.textLangKey(), "\u2022 Fixed broken generation for village \n\u2022 Changed generation rules for village");
		this.add(Database.GUI.GuideBook.Pages.V0082.titleLangKey(), "Version: 0.0.8.2");
		this.add(Database.GUI.GuideBook.Pages.V0082.textLangKey(), "\u2022 Reworked multiblock internal settings. Now it's uses voxel shape and list of components \n\u2022 Added renderer for multiblock recipe \n\u2022 Changed multiblock datagen \n\u2022 Fixed broken render for norph block \n\u2022 Fixed broken model for norph block \n\u2022 Removed norph from recipes. Now a lot things craftable");
		this.add(Database.GUI.GuideBook.Pages.V261.titleLangKey(), "Version: 26.1");
		this.add(Database.GUI.GuideBook.Pages.V261.textLangKey(), "\u2022 Version numbering has been changed to mirror Mojang's new versioning scheme. The first number now indicates the year of the update release, the second denotes a major update, and the remaining numbers are hotfixes \n\u2022 Added the first version of the gene system \n\u2022 A number of animals now have genes: cow, pig, fox, wolf, etc. \n\u2022 Added the Chrysalis, which allows rewriting the player character's genome and modifying it as desired \n\u2022 Added the injector for collecting genes. You must use it to finish off a gene carrier in order to obtain the genes they possessed \n\u2022 Reworked the multiblock system. Each block now has its own hitbox \n\u2022 Items and ingredients can now be used in multiblock structures \n\u2022 Added an achievement system. Currently, it is used to notify the player when new genes are obtained; it will be reworked later \n\u2022 Fixed a bug with the fluid transmitter that caused an infinite fluid source to be created \n\u2022 Fixed the display of multiblock recipes in the guide book \n\u2022 Added a new API for creating genes.");
		this.add(Database.GUI.GuideBook.Pages.V2611.titleLangKey(), "Version: 26.1.1");
		this.add(Database.GUI.GuideBook.Pages.V2611.textLangKey(), "\u2022 1.21.1 port \n\u2022 Norphed Stairs now are craftable \n\u2022 Multiblock now can accept any Norphed Stairs");
		this.add(Database.GUI.GuideBook.Pages.V262.titleLangKey(), "Version: 26.2");
		this.add(Database.GUI.GuideBook.Pages.V262.textLangKey(), "\u2022 Completely migrated to PulseLib from GeckoLib \n\u2022 Fixed a crash when opening a book with an empty slot in a recipe \n\u2022 Added a custom font to the game \n\u2022 Started rewriting the book code \n\u2022 Fixed chamber recipe was not accepted tag \n\u2022 Fixed broken multiblock voxel shape at south direction \n\u2022 Optimized multiblock VoxelShape getter code \n\u2022 Tons of small fixes");
		this.add(Database.GUI.GuideBook.Pages.V2632.titleLangKey(), "Version: 26.3.2");
		this.add(Database.GUI.GuideBook.Pages.V2632.textLangKey(), "\u2022 updated pulselib version \n\u2022 fixed missing Lure Campfire recipe (reported by Hyrezer) \n\u2022 fixed broken Chest recipe doesn't allow to get Reprocessor (reported by Hyrezer) \n\u2022 fixed typos in item names \n\u2022 fixed Transmittter choosing wrong slots in fluid storages (reported by Herezer) \n\u2022 fixed some mobs doesn't get damage inside Fluid Extractor (reported by Herezer) \n\u2022 fixed BasicStorage code. Now it's working properly \n\u2022 added custom biome \n\u2022 now swarm villages can generate only in wastes biome \n\u2022 added columns to wastes biome \n\u2022 added custom font into book (as part of big book rework) \n\u2022 fixed jei compatibility. Now recipes registered correctly \n\u2022 fixed in book recipe rendering \n\u2022 added norphed stone \n\u2022 added melonmaw \n\u2022 added sounds for SRF \n\u2022 reworked hive model");
		this.add(Database.GUI.GuideBook.Pages.V2633.titleLangKey(), "Version: 26.3.3 hotfix");
		this.add(Database.GUI.GuideBook.Pages.V2633.textLangKey(), "\u2022 added missing Guide Entry \n\u2022 fixed shaped rendering in the guide");
		this.add(Database.GUI.GuideBook.Pages.V264.titleLangKey(), "Version: 26.4");
		this.add(Database.GUI.GuideBook.Pages.V264.textLangKey(), "\u2022 Updated Infestor \n\u2022 AI Changed textures to smoother variant\n\u2022 added first version of organic armor\n\u2022 bumped pulselib version\n\u2022 nerfed infestor damage\n\u2022 updated Queen and QueenGuard AI\n\u2022 rebalanced Queen and QueenGuard\n\u2022 changed organic armor code. Now it's datadriven\n\u2022 fixed skybox rotation angle\n\u2022 changed skybox stars texture and added clouds\n\u2022 updated Ziris AI. The mob should no longer get stuck in front of a single block\n\u2022 added flight mechanic\n\u2022 updated Dynamic Multiblock system\n\u2022 updated icons for armor\n\u2022 fixed a lot of bugs with chrysalis screen\n\u2022 Ziris mob now short range shooter mob\n\u2022 a bit fixed Worker work AI \n\u2022 changed spawn settings for mod mobs \n\u2022 now structures have small amount of loot");

		this.add(Database.GUI.GuideBook.Pages.FLESH.titleLangKey(), "</item;biomorphosis:flesh_piece/>Flesh");
		this.add(Database.GUI.GuideBook.Pages.FLESH.textLangKey(), "The first thing you must understand, little one, is flesh. Everything begins with flesh. It is the seed of life - and of us. Harvest it from the living. Tear it from Zombies, Villagers, Horses... All bodies serve. Each will give you </item;biomorphosis:flesh_piece/>Gather enough, and you may compress the pieces into a single, pulsating mass. Use this method: "+ recipeForBook(RecipeType.CRAFTING, "_shaped", Database.mineRl("flesh")) + "The Swarm is built from flesh. Remember that" );

		this.add(Database.GUI.GuideBook.Pages.NORPH_SOURCE.titleLangKey(), "</block;biomorphosis:norph_source/>Norph Source");
		this.add(Database.GUI.GuideBook.Pages.NORPH_SOURCE.textLangKey(), "The next thing you must learn is Norph - the living ground beneath us. Norph is the membrane between our world and theirs. Through it, we draw resources, power, and life itself. But remember this well - our structures live only upon Norph. Without it, they cannot breathe, cannot grow. Norph can be born only from a Source. Craft one like this: " + recipeForBook(RecipeType.CRAFTING, "_shaped", Database.rl("norph_source")) + " Place it, and the Norph will spread on its own... slowly, hungrily. Watch as the world turns alive");

		this.add(Database.GUI.GuideBook.Pages.CHAMBER.titleLangKey(), "</block;biomorphosis:multiblock_chamber/>Chamber");
		this.add(Database.GUI.GuideBook.Pages.CHAMBER.textLangKey(), "Now... the Chamber. You cannot simply build it. Nothing of ours is built - it is grown. The Chamber is the heart of creation. Through it, the Swarm expands. Without it, you are nothing. To grow one, you'll need this: " + recipeForBook(RecipeType.CRAFTING, "_shaped", Database.rl("multiblock_morpher")) + "But remember, this will be the last thing you can obtain the human way. From now on - everything must be grown. Drop the required matter onto the Morpher, and it will take shape. Do not interrupt the process... It screams when disturbed. Curious what's needed? Good. You'll need: " + multiblock(Database.rl("chamber")));

		this.add(Database.GUI.GuideBook.Pages.FARMING.titleLangKey(), "</block;biomorphosis:meat_melon/>Farming");
		this.add(Database.GUI.GuideBook.Pages.FARMING.textLangKey(), "Farms... Farms are the nourishment of the Swarm. We do not care for beauty. Only efficiency matters. That is why we do not raise animals. Too wasteful. Too noisy. Too slow. We grow plants instead. In your world, a melon may serve this purpose... But first, it must be changed. Softened. Taught to become meat." + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/meat_melon_seeds_from_chamber")) + "But do not try to plant it in ordinary soil. It will not listen. It will not take root. You will need special soil - Norphed dirt. And to till it, you will need a Flesh Hoe. At first glance, it may seem unremarkable. But that is only because you are not yet truly part of the Swarm." + recipeForBook(RecipeType.CRAFTING, "_shaped", Database.rl("flesh_hoe")) + "To make the soil fertile, feed it biomass. Simply pour a bucket of it over the earth and let it seep in. One more thing, little one: till the soil from below. The roots must be invited upward. \n And remember... Do not allow too many melons to grow at once. A field that feeds the Swarm too well may begin to think it is the Swarm");

		this.add(Database.GUI.GuideBook.Pages.STORAGES.titleLangKey(), "</block;biomorphosis:chest/>Storages");
		this.add(Database.GUI.GuideBook.Pages.STORAGES.textLangKey(), "To grow within the Chamber, you'll need resources - flesh, fluids, essence. They must be stored, contained, like organs within a body. Use these to shape our vessels: " + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/fluid_storage_from_chamber")) + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/chest_from_chamber")) + "Each will serve as part of the Swarm's anatomy - one holds fluids, the other, matter");

		this.add(Database.GUI.GuideBook.Pages.CRUSHER.titleLangKey(), "</block;biomorphosis:crusher/>Crusher");
		this.add(Database.GUI.GuideBook.Pages.CRUSHER.textLangKey(), "You've learned to feed. Now, learn to break. The Crusher - it grinds, tears, reduces. From cold ore, it makes dust. From hard matter, it makes food for the Swarm " + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/crusher_from_chamber")) + "Simple, but vital. Every scream of stone becomes a whisper of progress");

		this.add(Database.GUI.GuideBook.Pages.SQUEEZER.titleLangKey(), "</block;biomorphosis:squeezer/>Squeezer");
		this.add(Database.GUI.GuideBook.Pages.SQUEEZER.textLangKey(), "Hunger gnaws at all of us, young one. If you wish to feed - you must learn to harvest. The only way to nourish the Swarm is to grow a Squeezer. It accepts any organic matter... and crushes it, crushes it, until nothing remains but rich, flowing biomass. As long as it drips - we live. As long as you feed it - the Swarm stays strong" + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/squeezer_from_chamber")));

		this.add(Database.GUI.GuideBook.Pages.FORGE.titleLangKey(), "</block;biomorphosis:forge/>BioForge");
		this.add(Database.GUI.GuideBook.Pages.FORGE.textLangKey(), "Even the Swarm needs heat. Our Forge burns without fire, consumes without flame. It melts ores, cooks flesh, and does so faster than your crude furnaces " + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/forge_from_chamber")) + "It needs no fuel - only biomass. Add acid or adrenaline, and the process quickens, pulsing like a heart in rage. And should you desire more - evolution awaits. Feed it this: </item;biomorphosis:forge_upgrade/>How to find it? Heh... The Swarm rewards those who dig deep enough");

		this.add(Database.GUI.GuideBook.Pages.STOMACH.titleLangKey(), "</block;biomorphosis:stomach/>Organic Reprocessor");
		this.add(Database.GUI.GuideBook.Pages.STOMACH.textLangKey(), "To feed the Swarm, you must grow a Organic Reprocessor. It consumes meat, breaks it down, and births acid - pure life matter. Feed it flesh, and it will pulse. Feed it acid and adrenaline, and it will roar, devouring faster, stronger" + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/stomach_from_chamber")) + "Everything that enters becomes part of us");

		this.add(Database.GUI.GuideBook.Pages.CATCHER.titleLangKey(), "</block;biomorphosis:catcher/>Biofluid Extractor");
		this.add(Database.GUI.GuideBook.Pages.CATCHER.textLangKey(), "You've heard of acid, haven't you? Now you shall take it. Grow a Fluid Extractor, and lure the living close. When it bites, it drinks - drawing life from their veins. The process is... Exquisite. Painful for them, perhaps. But necessary. Be warned: some creatures are too strong to be captured by our devices. Those beasts resist the pull - you will not take them easily" + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/catcher_from_chamber")));

		this.add(Database.GUI.GuideBook.Pages.MANIPULATOR.titleLangKey(), "</item;biomorphosis:wrench/>Manipulator");
		this.add(Database.GUI.GuideBook.Pages.MANIPULATOR.textLangKey(), "Remember this, young one: without a proper tool, you are nothing but soft flesh. To shape, to repair, to open and to bind - you need the Manipulator. It is simple... yet irreplaceable. Fine tendrils, hardened claws, stiff cartilage - everything in it is crafted for precise, delicate work. Humans use a 'screwdriver' for such tasks. We possess something far more refined. The Manipulator is an extension of your will. Through it you build the Swarm... and keep it alive. But be aware: every block responds to touch in its own unique way. If you wish to learn how the Manipulator interacts with a specific structure - consult the guide page of that block" + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/wrench_from_chamber")));

		this.add(Database.GUI.GuideBook.Pages.FLUID_TRANSMITTER.titleLangKey(), "</block;biomorphosis:fluid_transmitter/>Peristaltic Transmitter");
		this.add(Database.GUI.GuideBook.Pages.FLUID_TRANSMITTER.textLangKey(), "Grow a Peristaltic Transmitter next to Norph and attach a vessel to its exposed face. Use trophic nodes to join vessels. Connect one vessel end to each storage face on the same network. " +
				recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/fluid_transmitter_from_chamber")) +
				"Switch the Manipulator to Receptor mode and use it on a vessel. Choose Servo to send resources from a storage face or Retriever to request them at a destination. Apply the settings. Use the Manipulator in Standard mode on a transmitter to toggle its power.");

		this.add(Database.GUI.GuideBook.Pages.TURRET.titleLangKey(), "</block;biomorphosis:multiblock_turret/>Turret");
		this.add(Database.GUI.GuideBook.Pages.TURRET.textLangKey(), "Before you stands a sentry outgrowth of the Swarm. A Turret. It is far from perfect... but it is vicious enough to drive unwanted guests away. It roots itself in the Norph, senses approaching intruders, and responds without hesitation. Not for hunting - for protection. Not for glory - for survival. Like many of our creations, it is not built - it is grown. Use the Morpher and provide the required tissues and substances. Without them, it will not take shape. Remember this: the Turret lives only as long as it is fed. Without a steady flow of the fluids it requires, its muscles stiffen and its vision fades. Feed it - and it will kill for you. To grow it you will need: " + multiblock(Database.rl("turret")));

		this.add(Database.GUI.GuideBook.Pages.CHRYSALIS.titleLangKey(), "</block;biomorphosis:multiblock_chrysalis/>Chrysalis");
		this.add(Database.GUI.GuideBook.Pages.CHRYSALIS.textLangKey(), "The Chrysalis... One of the simplest forms, and yet one of the most vital technologies of the Swarm. Within it, flesh remembers what it can become. It allows you to accept discovered genes into yourself - to mutate, to reshape, to rise beyond your previous form. To grow a Chrysalis, the Swarm requires the following tissues and substances:" + multiblock(Database.rl("chrysalis")) + "A natural question follows - where do the genes come from? The answer is simple: life always carries them... unwillingly. Take the Injector and extract them yourself. It does not matter who stands before you - a Villager, a beast, or any other living form. All of them carry something that can be torn out and repurposed. To grow an Injector, you will need:" + recipeForBook(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get(), Database.rl("chamber/injector_from_chamber")));

		this.add(Database.GUI.GuideBook.Pages.ORGANIC_ARMOR.titleLangKey(), "</item;biomorphosis:lifeless_chestplate/>Organic Armor");
		this.add(Database.GUI.GuideBook.Pages.ORGANIC_ARMOR.textLangKey(), "Flesh alone is soft, little one. To endure, you must give it a shell. Grow Lifeless Armor in the Chamber, wear each piece, then bring it to the Chrysalis. There, in the Armor tab, let the Chrysalis draw it beneath your skin. It will no longer hang from you like dead leather. It will become part of you. But living armor hungers. Each piece holds a small reservoir; feed it with a Fluid Capsule, and the fluid will teach the flesh how to answer danger. Acid punishes those who strike you with poison and sluggishness. Adrenaline makes your limbs faster. Biomass hardens the shell, turning blows and resisting the force that would throw you aside. Let it run dry, and the armor weakens. Feed it - and it will protect you as the Swarm protects its own");

		this.add(Database.GUI.GuideBook.Pages.ABILITIES.titleLangKey(), "</item;biomorphosis:infestor_sting/>Abilities");
		this.add(Database.GUI.GuideBook.Pages.ABILITIES.textLangKey(), "Some creatures carry more than flesh. They carry instincts sharpened into weapons. Kill such a creature yourself, and the Swarm may preserve its gift within you. Return to the Chrysalis and open the Abilities tab. There you may place each stolen instinct into one of six living slots. Your six instincts are always visible on the left. Hold Alt to awaken their colours and use the ability hotkeys shown on their sockets. You can change every binding in Controls. Your body will remember what to do. The Queen's Wave tears forward, crushing and hurling those in its path. The Guard's Hook binds to prey or stone, dragging the two of you together. The Infestor's Spike Barrage sends a storm of barbs toward whatever dares stand before you. Every gift needs time to grow back after use. Do not waste them on weak prey");


		this.add(Database.GUI.GuideBook.Pages.LARVA.titleLangKey(), "</item;biomorphosis:spawning_egg_larva/>The Chamber's Brood");
		this.add(Database.GUI.GuideBook.Pages.LARVA.textLangKey(),
				"The Chamber has a brood, little one. Leave firm ground and open space around it, and its larvae will emerge. " +
				"Hold an ingredient in your main hand and right-click a larva to feed it. Right-click again with an empty main hand to see what it can become and what it still hungers for.\n\n" +
				"Once the larva has all it needs, choose the ready recipe and press Start morph. If you change your mind before then, choose Return ingredients. " +
				"Leave room for the new creature to emerge. If your control limit is full, make room in your ranks. The Swarm can wait.");

		RecipeType<?> larvaMorph = Registration.RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get();
		this.add(Database.GUI.GuideBook.Pages.LARVA_MORPHS.titleLangKey(), "</item;biomorphosis:flesh_piece/>Forms of the Swarm");
		this.add(Database.GUI.GuideBook.Pages.LARVA_MORPHS.textLangKey(),
				"Three forms, little one. All begin with flesh. Feed the larva what each shape demands." +
				recipeForBook(larvaMorph, Database.rl("larva_morph/swarmling")) +
				recipeForBook(larvaMorph, Database.rl("larva_morph/ziris")) +
				recipeForBook(larvaMorph, Database.rl("larva_morph/infestor")));

		this.add(Database.GUI.GuideBook.Pages.Components.SHAPED, "Shaped");
		this.add(Database.GUI.GuideBook.Pages.Components.SHAPELESS, "Shapeless");
		this.add(Database.GUI.GuideBook.Pages.Components.TICKS, "Ticks: %s");
		this.add(Database.GUI.GuideBook.Pages.Components.EXP, "Experience: %s");
		this.add(Database.GUI.GuideBook.Pages.Components.ARROW_LEFT, "Back");
		this.add(Database.GUI.GuideBook.Pages.Components.ARROW_RIGHT, "Next");
		this.add(Database.GUI.GuideBook.Pages.Components.ARROW_TO_TITLE, "To Title");

		//-----------------------------
		//TOOLTIP

		this.add(Database.GUI.HOLD_SHIFT, "Hold §4SHIFT§r for additional info");
		this.add(Database.GUI.InfoArea.FluidArea.Tooltip.NORMAL_SHORT_TOOLTIP, "%s mB");
		this.add(Database.GUI.InfoArea.FluidArea.Tooltip.NORMAL_EXTENDED_TOOLTIP, "%s/%s mB");
		this.add(Database.GUI.InfoArea.FluidArea.Tooltip.ADVANCED_TOOLTIP_DENSITY, "Density: %s kg/m³");
		this.add(Database.GUI.InfoArea.FluidArea.Tooltip.ADVANCED_TOOLTIP_TEMPERATURE, "Temperature: %s K");
		this.add(Database.GUI.InfoArea.FluidArea.Tooltip.ADVANCED_TOOLTIP_VISCOSITY, "Viscosity: %s m²/s");
		this.add(Database.GUI.InfoArea.ProgressBar.Tooltip.PERCENT, "%s / %s %%");
		this.add(Database.GUI.InfoArea.ProgressBar.Tooltip.DIRECT, "%s / %s");
		this.add(Database.GUI.InfoArea.GenomeStabilityInfoArea.STABILITY, "Stability: %s");
		this.add(Database.GUI.InfoArea.GenomeStabilityInfoArea.LOW_STABILITY, "Warning! Stability lower than 0. YOU WILL DIE!!!");
		this.add(Database.GUI.InfoArea.GenomeStabilityInfoArea.Tooltip.STABILITY_TOOLTIP, "Stability determines the limit of mutations an organism can withstand. Each added gene reduces stability, and if stability drops below 0, the organism dies. Therefore, proceed with caution!");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.UNKNOWN_GENE, "Unknown gene %s with rarity %s");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.UNKNOWN_RARITY_DATA, "Gene %s have no such rarity %s");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.INCOMPATIBLE_GENES, "Gene %s is incompatible with gene %s");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.MORE_POWERFUL_GENE, "Gene %s is more powerful than %s");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.LOCKED_GENE, "Gene %s with rarity %s is not unlocked");
		this.add(Database.GUI.InfoArea.ErrorInfoArea.DUPLICATE_GENE, "Genome already contains gene %s");

		this.add(Database.GUI.ChamberButton.START, "Start Process");
		this.add(Database.GUI.ChamberButton.PROCESS, "Processing...");

		for (MultiblockTurret.TurretEffect effect : MultiblockTurret.TurretEffect.values())
			this.add(Database.GUI.TurretButton.effectTooltip.apply(effect).getString(), "Current Effect: " + effect.getName().substring(0, 1).toUpperCase() + effect.getName().substring(1));

		this.add(Database.GUI.TurretButton.targetModeTooltip.apply(MultiblockTurret.TargetMode.PLAYERS).getString(), "Current Target Mode: attacking ONLY Players");
		this.add(Database.GUI.TurretButton.targetModeTooltip.apply(MultiblockTurret.TargetMode.AGGRESSIVE_MOBS).getString(), "Current Target Mode: attacking ONLY Aggressive Mobs");
		this.add(Database.GUI.TurretButton.targetModeTooltip.apply(MultiblockTurret.TargetMode.EVERYONE).getString(), "Current Target Mode: attacking EVERYONE (even you)!");

		this.add(Database.GUI.TurretButton.onOffTooltip.apply(true).getString(), "Turret is Enabled");
		this.add(Database.GUI.TurretButton.onOffTooltip.apply(false).getString(), "Turret is Disabled");

		this.add(Database.GUI.Chrysalis.PROGRESS_BAR, "Mutation Progress: %s %%");

		//-----------------------------
		//OVERLAY




		this.add(Database.HotKeys.CONSTRUCTION_CLEAR, "Clear vessel draft");
		this.add(Database.HotKeys.CONSTRUCTION_CONFIRM, "Confirm vessel construction");
		this.add(Database.HotKeys.CONSTRUCTION_MODE, "Cycle manipulator mode");
		this.add(Database.GUI.Construction.BLOCKED, "No clear, supported construction path. Adjust the selected points.");
		this.add(Database.GUI.Construction.SPLICE_BLOCKED, "Choose a supported part of the vessel away from ends and receptors.");
		this.add(Database.GUI.Construction.BUILT, "Tissue grown.");
		this.add(Database.GUI.Construction.READ_ONLY, "World object storage is read-only. Check the server log before building vessels or nodes.");
		this.add(Database.GUI.Construction.CAPACITY, "The area has reached its spatial object limit.");
		this.add(Database.GUI.Construction.CHANGED, "The path changed. Check the new preview and confirm again.");
		this.add(Database.GUI.Construction.CLEARED, "Construction draft cleared.");
		this.add(Database.GUI.Construction.INVALID_SURFACE, "Aim at a reachable collision surface.");
		this.add(Database.GUI.Construction.MODE, "Manipulator mode: %s");
		this.add(Database.GUI.Construction.MODE_NODE, "Trophic node");
		this.add(Database.GUI.Construction.MODE_NORMAL, "Standard");
		this.add(Database.GUI.Construction.MODE_VESSEL, "Vessel");
		this.add(Database.GUI.Construction.MODE_RECEPTOR, "Receptor");
		this.add(Database.GUI.Receptors.SERVO, "Servo");
		this.add(Database.GUI.Receptors.FILTER, "Filter");
		this.add(Database.GUI.Receptors.RETRIEVER, "Retriever");
		this.add(Database.GUI.Receptors.TITLE, "Vessel receptor");
		this.add(Database.GUI.Receptors.NONE, "None");
		this.add(Database.GUI.Receptors.APPLY, "Apply");
		this.add(Database.GUI.Receptors.SAMPLE_HELP, "Choose an item or filter below. Right-click the slot to clear.");
		this.add(Database.GUI.Receptors.FILTER_COPY, "Click with an item to copy it.");
		this.add(Database.GUI.Receptors.FILTER_CLEAR, "Right-click a sample to clear it.");
		this.add(Database.GUI.Receptors.FILTER_COUNT, "Filter (%s)");
		this.add(Database.GUI.Receptors.FILTER_TAG_HELP, "Click a sample to select tags.");
		this.add(Database.GUI.Receptors.FILTER_TAGS, "Tags • %s/%s rules");
		this.add(Database.GUI.Receptors.FILTER_NO_TAGS, "No tags for this sample");
		this.add(Database.GUI.Receptors.FILTER_RULES, "Filter rules");
		this.add(Database.GUI.Receptors.FILTER_KIND + "tag", "Tag");
		this.add(Database.GUI.Receptors.FILTER_KIND + "mod_id", "Mod ID");
		this.add(Database.GUI.Receptors.FILTER_KIND + "item", "Item ID");
		this.add(Database.GUI.Receptors.FILTER_KIND + "fluid", "Fluid ID");
		this.add(Database.GUI.Receptors.FILTER_ANY, "Match any");
		this.add(Database.GUI.Receptors.FILTER_ALL, "Match all");
		this.add(Database.GUI.Receptors.FILTER_ANY_HELP, "Match any rule or recorded sample.");
		this.add(Database.GUI.Receptors.FILTER_ALL_HELP, "Match every rule and one sample if samples are present.");
		this.add(Database.GUI.Receptors.FILTER_LEGACY, "Saved datapack rule");
		this.add(Database.GUI.Receptors.REFRESH, "Refresh");
		this.add(Database.GUI.Receptors.ONLINE, "Powered network");
		this.add(Database.GUI.Receptors.OFFLINE, "No available power");
		this.add(Database.GUI.Receptors.INVALID, "Invalid receptor settings.");
		this.add(Database.GUI.Receptors.ENDPOINT, "%s · %s · %s");
		this.add(Database.GUI.Receptors.SOURCE_ALL, "All sources");
		this.add(Database.GUI.Receptors.SOURCE_EMPTY, "No other connections found.");
		this.add(Database.GUI.Receptors.SOURCE_HELP, "Select allowed sources. Empty allows all.");
		this.add(Database.GUI.Receptors.SOURCE_RESET, "Allow all");
		this.add(Database.GUI.Receptors.SOURCE_UNAVAILABLE, "Unavailable");
		this.add(Database.GUI.Receptors.SOURCE_COUNT, "Selected %s/%s");
		this.add(Database.GUI.Receptors.BATCH_INFO, "Up to %s every %s ticks");
		this.add(Database.GUI.Receptors.ACTIVE_INFO, "Shipments: %s / %s");
		this.add(Database.GUI.Receptors.STOCK_INFO, "Stored: %s  Incoming: %s");
		this.add(Database.GUI.Receptors.TARGET_INFO, "Target: %s  Missing: %s");
		this.add(Database.GUI.Receptors.LIMIT_INFO, "Request up to %s");
		this.add(Database.GUI.Receptors.RULE_INFO, "%s · %s");
		this.add(ReceptorStatus.WAITING.translationKey(), "Waiting for the next check");
		this.add(ReceptorStatus.SENT.translationKey(), "Last transfer started");
		this.add(ReceptorStatus.FILTER.translationKey(), "Passage filter");
		this.add(ReceptorStatus.PAUSED.translationKey(), "Delivery rejected. Apply settings to resume");
		this.add(ReceptorStatus.UNCONFIGURED.translationKey(), "Select a storage face");
		this.add(ReceptorStatus.INVALID_FILTER.translationKey(), "Missing filter definition");
		this.add(ReceptorStatus.UNLOADED.translationKey(), "Chunk unavailable");
		this.add(ReceptorStatus.SEARCHING.translationKey(), "Checking network or route");
		this.add(ReceptorStatus.NO_POWER.translationKey(), "No power after network upkeep");
		this.add(ReceptorStatus.POWER_LIMIT.translationKey(), "Insufficient power for this batch");
		this.add(ReceptorStatus.LIMIT.translationKey(), "Shipment limit reached");
		this.add(ReceptorStatus.NETWORK_LIMIT.translationKey(), "Dimension shipment limit reached");
		this.add(ReceptorStatus.SOURCE.translationKey(), "Source unavailable or disconnected");
		this.add(ReceptorStatus.DESTINATION.translationKey(), "Destination unavailable or disconnected");
		this.add(ReceptorStatus.EMPTY.translationKey(), "No extractable resources");
		this.add(ReceptorStatus.NO_MATCH.translationKey(), "No matching resources");
		this.add(ReceptorStatus.RESERVE.translationKey(), "Source reserve reached");
		this.add(ReceptorStatus.FULL.translationKey(), "Destination full or refusing input");
		this.add(ReceptorStatus.STOCK.translationKey(), "Target covered by stock and incoming cargo");
		this.add(ReceptorStatus.NO_ROUTE.translationKey(), "No available route");
		this.add(ReceptorStatus.BLOCKED.translationKey(), "Route blocked by a filter");
		this.add(ReceptorStatus.NO_SOURCE.translationKey(), "No eligible source");
		this.add(ReceptorStatus.READ_ONLY.translationKey(), "Network storage unavailable");
		this.add(Database.GUI.Receptors.PAUSED, "Paused after rejection");
		this.add(Database.GUI.Receptors.SOURCE, "Source");
		this.add(Database.GUI.Receptors.RECIPIENT, "Recipient");
		this.add(Database.GUI.Receptors.SAMPLE_LABEL, "Sample or filter");
		this.add(Database.GUI.Receptors.AMOUNT, "Portion / limit");
		this.add(Database.GUI.Receptors.INTERVAL, "Interval (ticks)");
		this.add(Database.GUI.Receptors.PRIORITY, "Priority");
		this.add(Database.GUI.Receptors.RESERVE, "Servo reserve only");
		this.add(Database.GUI.Receptors.TARGET_STOCK, "Target stock (0=∞)");
		this.add(Database.GUI.Receptors.EXTRACTION, "Extraction");
		this.add(Database.GUI.Receptors.EXTRACTION + ".first", "First Available");
		this.add(Database.GUI.Receptors.EXTRACTION + ".round_robin", "Round Robin");
		this.add(Database.GUI.Receptors.EXTRACTION + ".random", "Random");
		this.add(Database.GUI.Receptors.EXTRACTION + ".first.help", "Takes the first matching resource in slot order.");
		this.add(Database.GUI.Receptors.EXTRACTION + ".round_robin.help", "Cycles through matching resources after each successful shipment.");
		this.add(Database.GUI.Receptors.EXTRACTION + ".random.help", "Picks a matching resource at random. Duplicate stacks count once.");
		this.add(Database.GUI.Receptors.EXTRACTION + ".hint", "Click to change mode. Apply to save.");
		this.add(Database.GUI.Receptors.DIRECTION, "Direction");
		this.add(Database.GUI.Receptors.BOTH, "Both directions");
		this.add(Database.GUI.Receptors.FORWARD, "Forward (with arrows)");
		this.add(Database.GUI.Receptors.REVERSE, "Reverse (against arrows)");
		this.add(Database.GUI.Receptors.DENY, "Match rule");
		this.add(Database.GUI.Receptors.DENY_MATCH, "Reject matches");
		this.add(Database.GUI.Receptors.ALLOW_MATCH, "Allow matches");
		this.add(Database.GUI.Receptors.SOURCES, "Allowed sources");
		this.add(Database.GUI.Receptors.FLUID, "fluid");
		this.add(Database.GUI.Receptors.ITEM, "item");
		this.add(Database.GUI.Peristalsis.HELD, "%s  %s × %s  at %s");
		this.add(Database.GUI.Peristalsis.COUNT, "Entries: %s");
		this.add(Database.GUI.Peristalsis.CHANGE_RESULT, "Updated %s.");
		this.add(Database.GUI.Peristalsis.CHANGE_FAILED, "Could not update %s.");
		this.add(Database.GUI.Peristalsis.ORGAN_ENABLED, "Peristaltic transmitter enabled.");
		this.add(Database.GUI.Peristalsis.ORGAN_DISABLED, "Peristaltic transmitter disabled.");
		this.add(Database.GUI.Construction.PORT_BUSY, "This node port already has a vessel.");
		this.add(Database.GUI.Construction.PORT_ENDPOINT, "Use this port as the start or sneak-use it as the end.");
		this.add(Database.GUI.Construction.PREVIEW, "Preview ready. Use Confirm vessel construction.");
		this.add(Database.GUI.Construction.SELECT_START, "Select a starting point before the end.");
		this.add(Database.GUI.Construction.UNREACHABLE, "Move within reach of the end with a clear line of sight.");
		this.add(Database.GUI.Construction.WAYPOINT_ADDED, "Point %s added. Sneak-use to set the end.");
		this.add(Database.GUI.Construction.WAYPOINT_LIMIT, "Choose a distinct point or clear the draft.");
		this.add(Database.GUI.WorldObjects.NODE_SELECTED, "Trophic node · port %1$s/%2$s · integrity %3$s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_DEFICIT, "Power deficit %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_FREE, "Available for transfer %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_GENERATION, "Network generation %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_LOAD, "Network load %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_MAINTENANCE, "  Vessel upkeep %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_MOVEMENT, "  Transport %s");
		this.add(Database.Integration.JadeInfo.Translations.NETWORK_UNAVAILABLE, "Network disconnected or updating");
		this.add("config.jade.plugin_biomorphosis.network_power", "Peristaltic network power");
		this.add(Database.GUI.WorldObjects.VESSEL_CARGO, "%1$s × %2$s");
		this.add(Database.rl("heat").toLanguageKey("exposure"), "Heating");
		this.add(Database.rl("thermal/dry").toLanguageKey("exposure"), "Drying");
		this.add(Database.rl("thermal/freeze").toLanguageKey("exposure"), "Freezing");
		this.add(Database.rl("thermal/melt").toLanguageKey("exposure"), "Melting");
		this.add(Database.rl("thermal/oxidize").toLanguageKey("exposure"), "Oxidation");
		this.add(Database.GUI.WorldObjects.VESSEL_EMPTY, "Empty");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE, "State");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".normal", "Normal");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".heated", "Heated");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".chilled", "Chilled");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".wet", "Wet");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".stimulated", "Stimulated");
		this.add(Database.GUI.WorldObjects.VESSEL_STATE + ".slowed", "Slowed");
		this.add(Database.GUI.WorldObjects.VESSEL_FLUID, "%1$s · %2$s mB");
		this.add(Database.GUI.WorldObjects.VESSEL_MORE, "+%s more shipments");
		this.add(Database.GUI.WorldObjects.WALL, "Vessel wall");
		this.add(Database.GUI.WorldObjects.WALL + ".open", "Open");
		this.add(Database.GUI.WorldObjects.WALL + ".closed", "Closed");
		this.add(Database.GUI.WorldObjects.WALL + ".selective", "Selective");
		this.add(Database.GUI.WorldObjects.WALL + ".hint", "Shift + Right Click with the manipulator in normal mode");
		this.add(Database.GUI.WorldObjects.WALL + ".failed", "Cannot change this wall. Check reach, permissions and vessel state.");
		this.add(Database.GUI.WorldObjects.WALL + ".open.help", "Allows all world reactions supported by the tissue.");
		this.add(Database.GUI.WorldObjects.WALL + ".closed.help", "Isolates cargo from the world. Internal reactions continue.");
		this.add(Database.GUI.WorldObjects.WALL + ".selective.help", "Only selected groups interact with the world.");
		this.add(Database.GUI.WorldObjects.WALL + ".count", "Allowed groups: %s");
		this.add(Database.GUI.WorldObjects.WALL + ".empty", "No groups selected. The wall acts as closed.");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.logging", "Tree felling");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.tools", "Tool abilities");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.mining", "Mining and digging");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.farming", "Crops and planting");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.blocks", "Block use");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.containers", "Buckets and bottles");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.items", "Item pickup");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.fluids", "Fluid pickup");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.entities", "Creature interactions");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.signals", "Signals and stimuli");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.heat", "Cooking and smelting");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.hazards", "Fire and explosions");
		this.add(Database.GUI.WorldObjects.WALL + ".group.biomorphosis.environment", "Other world reactions");
		this.add(Database.GUI.WorldObjects.VESSEL_INTEGRITY, "Integrity %1$s / %2$s");
		this.add(Database.GUI.WorldObjects.VESSEL_SELECTED, "Vessel · %1$s blocks · integrity %2$s");
		this.add(Database.GUI.WorldObjects.INSPECT_COUNT, "Spatial objects: %s");
		this.add(Database.GUI.WorldObjects.INSPECT_ENTRY, "%1$s revision %2$s");

		this.add(Database.GUI.Overlays.Advancements.RECEIVE_GENE, "You receive gene ");
		this.add(Database.GUI.Overlays.Advancements.RECEIVE_ABILITY, "You receive ability ");

		//-----------------------------
		//SOUND
		this.add(Database.GUI.Sounds.ADVANCEMENT_RECEIVE, "Advancement received");
		this.add(Database.GUI.Sounds.MULTIBLOCK_MORPH_COMPLETE, "Multiblock morphed");
		this.add(Database.GUI.Sounds.WAVE_CAST, "Wave energy strains");
		this.add(Database.GUI.Sounds.WAVE_TRAVEL, "Wave hums");
		this.add(Database.GUI.Sounds.HOOK_FLY, "Hook flies");
		this.add(Database.GUI.Sounds.HOOK_GET_OVER_HERE, "Hook catches its target");

		this.add(Database.GUI.Sounds.BLOCK_DESTROYED, "Block broken");
		this.add(Database.GUI.Sounds.BLOCK_PLACED, "Block placed");
		this.add(Database.GUI.Sounds.BLOCK_STEP_NORMAL, "Footsteps");
		this.add(Database.GUI.Sounds.BLOCK_STEP_TRAMPLED, "Footsteps");
		this.add(Database.GUI.Sounds.BLOCK_STEP_LEAF, "Footsteps");
		this.add(Database.GUI.Sounds.BLOCK_CHEST_OPEN, "Swarm chest opened");
		this.add(Database.GUI.Sounds.BLOCK_CHEST_CLOSE, "Swarm chest closed");
		this.add(Database.GUI.Sounds.BLOCK_HIVE_DECO, "Hive buzzes");

		//-----------------------------
		//GENOME
		this.add(Database.GUI.Genome.Translations.NO_GENE_EFFECT, "This gene have no special effect");
		this.add(Database.GUI.Genome.Translations.NO_GENES, "This entity have no eny genes");
		this.add(Database.GUI.Genome.Translations.GENE_RARITY, "Rarity: %s");
		this.add(Database.GUI.Genome.Translations.GENE_INSTABILITY, "Instability: %s");
		this.add(Database.GUI.Genome.Translations.GENE_INCOMPATIBILITIES, "Incompatibilities: %s");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECTS, "Effects: %s");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.DAMAGE.id()), "Will add %s damage to owner");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.SPEED.id()), "Movement Speed increased by %s%%");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.PROTECTION.id()), "Will add %s armor to owner");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.HEALTH.id()), "Will add %s health to owner");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.BALANCE.id()), "It's will add %s instability to owner genome");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.SWIM_SPEED.id()), "Swimming Speed increased by %s%%");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.JUMP_STRENGTH.id()), "Jump Strength increased by %s%%");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.VAMPIRISM.id()), "Each melee attack will restore %s%% of the damage dealt");
		this.add(Database.GUI.Genome.Translations.GENE_EFFECT_DESCRIPTION.apply(Database.GUI.Genome.WINGS.id()), "Grows organic wings. Toggle flight with the Atmospheric Flight key; jump ascends and sneak descends; release the movement keys to hover. Flight speed: %s");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.DAMAGE.id()), "Damage");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.SPEED.id()), "Speed");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.HEALTH.id()), "Health");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.BALANCE.id()), "Balance");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.PROTECTION.id()), "Protection");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.SWIM_SPEED.id()), "Swimming Speed");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.JUMP_STRENGTH.id()), "Jump Height");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.VAMPIRISM.id()), "Vampirism");
		this.add(Database.GUI.Genome.Translations.GENE_NAME.apply(Database.GUI.Genome.WINGS.id()), "Wings");
		this.add(Database.HotKeys.CATEGORY, "Biomorphosis");
		this.add(Database.HotKeys.WINGS, "Enable/Disable Flight");
		for (int slot = 0; slot < 6; slot++)
			this.add(Database.HotKeys.abilitySlot(slot), "Activate Ability " + (slot + 1));
		this.add(Database.GUI.OrganicArmor.NAME.apply(Database.rl("organic"), EquipmentSlot.HEAD), "Organic Helmet");
		this.add(Database.GUI.OrganicArmor.NAME.apply(Database.rl("organic"), EquipmentSlot.CHEST), "Organic Chestplate");
		this.add(Database.GUI.OrganicArmor.NAME.apply(Database.rl("organic"), EquipmentSlot.LEGS), "Organic Leggings");
		this.add(Database.GUI.OrganicArmor.NAME.apply(Database.rl("organic"), EquipmentSlot.FEET), "Organic Boots");
		this.add(Database.GUI.OrganicArmor.Tooltip.STATS, "Organic armor: %s armor, %s mB capacity");
		this.add(Database.GUI.OrganicArmor.Tooltip.EMPTY, "No fluid loaded");
		this.add(Database.GUI.OrganicArmor.Tooltip.EFFECTS, "Armor effects:");
		this.add(Database.GUI.OrganicArmor.Tooltip.FLUID_EFFECT.apply(Database.rl("acid")), "Poisons and slows melee attackers");
		this.add(Database.GUI.OrganicArmor.Tooltip.FLUID_EFFECT.apply(Database.rl("adrenaline")), "Increases movement speed and attack speed");
		this.add(Database.GUI.OrganicArmor.Tooltip.FLUID_EFFECT.apply(Database.rl("biomass")), "Improves resistance, knockback resistance, and armor toughness");

		//-----------------------------
		//DAMAGE TYPES
		this.add(Database.GUI.DeathMessages.key(Registration.DamageTypeReg.IMPOSSIBLE_MUTATION.location()), "Player %s mutated too hard");
		this.add(Database.GUI.DeathMessages.key(Registration.DamageTypeReg.CAPSULE.location()), "%s was struck by a capsule");
		this.add(Database.GUI.DeathMessages.key(Registration.DamageTypeReg.ACID.location()), "%s dissolved in acid");
		this.add(Database.GUI.DeathMessages.key(Registration.DamageTypeReg.INFESTATION.location()), "%s was consumed by infestation");
		this.add(Registration.EffectReg.ACID.get().getDescriptionId(), "Acid");
		this.add(Registration.EffectReg.INFESTATION.get().getDescriptionId(), "Infestation");
	}

	private void addFluidDescription(Registration.FluidReg.FluidEntry entry, String description)
	{
		this.addItem(entry.bucket(), description + " Bucket");
		this.add(entry.still().getId().toLanguageKey(), description);
		this.add(entry.flowing().getId().toLanguageKey(), description);
		this.addBlock(entry.block(), description);
		this.add(entry.type().get().getDescriptionId(), description);
	}

	private void addEntity(Registration.EntityReg.EntityEntry<?> entity, String description, Database.GUI.Sounds.EntitySoundSubtitle subtitle, String idleAction)
	{
		this.addEntityType(entity.getEntityHolder(), description);
		if (entity.getEggHolder() != null)
			this.addItem(entity.getEggHolder(), description + " Spawn Egg");

		this.add(subtitle.getIdle(), description + " " + idleAction);
		this.add(subtitle.getHurt(), description + " hurts");
		this.add(subtitle.getDeath(), description + " dies");
	}

	private String multiblock(ResourceLocation multiblockLocation)
	{
		Preconditions.checkNotNull(multiblockLocation);

		return "</multiblock;" + multiblockLocation + "/>";
	}

	private String recipeForBook(RecipeType<?> recipeType, ResourceLocation recipeId)
	{
		return recipeForBook(recipeType, "", recipeId);
	}

	private String recipeForBook(RecipeType<?> recipeType, String suffix, ResourceLocation recipeId)
	{
		return recipeForBook(ResourceLocation.parse(recipeType.toString()), suffix, recipeId);
	}

	private String recipeForBook(ResourceLocation recipeType, String suffix, ResourceLocation recipeId)
	{
		Preconditions.checkNotNull(recipeType);
		Preconditions.checkNotNull(recipeId);

		return "</recipe;" + recipeType.withSuffix(suffix).toString() + ";"+ recipeId.toString()+"/>";
	}
}
