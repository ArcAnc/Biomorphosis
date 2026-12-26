/**
 * @author ArcAnc
 * Created at: 27.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurret;
import com.google.common.base.Function;
import com.google.common.base.Preconditions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BiFunction;

public class Database
{
    public static final String MOD_ID = "biomorphosis";
    public static final String MOD_NAME = "Biomorphosis";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    public static final class DataComponents
    {

        public static final String FLUID_CAPSULE = "fluid_capsule";
		public static final String VESSEL_TOOL_MODE = "vessel_tool_mode";
		public static final String RECEPTOR_FILTER_SAMPLES = "receptor_filter_samples";
		public static final String RECEPTOR_FILTER_RULES = "receptor_filter_rules";
    }
	
	public static final class DataAttachments
	{
		public static final String ACID_STACKS = "acid_stacks";
		public static final String GENOME = "genome";
		public static final String UNLOCKED_GENOME = "unlocked_genome";
		public static final String ORGANIC_ARMOR = "organic_armor";
		public static final String WINGS_FLIGHT = "wings_flight";
		public static final String WINGS_FLIGHT_INPUT = "wings_flight_input";
		public static final String ABILITY_LOADOUT = "ability_loadout";
		public static final String ABILITY_CASTING = "ability_casting";
		public static final String VESSEL_DRAFT = "vessel_draft";
	}

    public static final class Integration
    {
        public static final class JadeInfo
        {
            public static final class IDs
            {
                public static final ResourceLocation FLUID_RENDERER = rl("jade_fluid_renderer");
            }
            public static final class Translations
            {
				public static final String NETWORK_DEFICIT = rl("jade.network.deficit").toLanguageKey();
				public static final String NETWORK_FREE = rl("jade.network.free").toLanguageKey();
				public static final String NETWORK_GENERATION = rl("jade.network.generation").toLanguageKey();
				public static final String NETWORK_LOAD = rl("jade.network.load").toLanguageKey();
				public static final String NETWORK_MAINTENANCE = rl("jade.network.maintenance").toLanguageKey();
				public static final String NETWORK_MOVEMENT = rl("jade.network.movement").toLanguageKey();
				public static final String NETWORK_UNAVAILABLE = rl("jade.network.unavailable").toLanguageKey();
                public static final String FLUID_AMOUNT = rl("jade.fluid").toLanguageKey();
            }
        }

        public static final class JeiInfo
        {
            public static final ResourceLocation ID = rl("plugin");
            public static final String CHAMBER_RECIPE_NAME = rl("jei.chamber.recipe_category.title").toLanguageKey();
            public static final String CRUSHER_RECIPE_NAME = rl("jei.crusher.recipe_category.title").toLanguageKey();
	        public static final String SQUEEZER_RECIPE_NAME = rl("jei.squeezer.recipe_category.title").toLanguageKey();
            public static final String STOMACH_RECIPE_NAME = rl("jei.stomach.recipe_category.title").toLanguageKey();
            public static final String FORGE_RECIPE_NAME = rl("jei.forge.recipe_category.title").toLanguageKey();


            public static final String REQUIRED = rl("jei.required.title").toLanguageKey();
            public static final String OPTIONAL = rl("jei.optional.title").toLanguageKey();
            public static final String PER_TICK = rl("jei.per_tick.title").toLanguageKey();
            public static final String WITH_ADRENALINE = rl("jei.with_boost.adrenaline.title").toLanguageKey();
            public static final String WITH_ACID = rl("jei.with_boost.acid.title").toLanguageKey();
        }
    }

    public static final class FluidInfo
    {
        public static ResourceLocation getStillLoc(String name)
        {
            return rl("fluids/" + name +"/still");
        }

        public static ResourceLocation getFlowLoc(String name)
        {
            return rl("fluids/" + name +"/flow");
        }

        public static ResourceLocation getOverlayLoc(String name)
        {
            return rl("fluids/" + name + "/overlay");
        }

        public static ResourceLocation getBlockLocation(String name)
        {
            return rl("fluids/" + name + "/block");
        }

        public static ResourceLocation getBucketLocation(String name)
        {
            return rl("fluids/" + name + "/bucket");
        }
    }

    public static final class GUI
    {
        private static final String GUI = "gui";

        public static final String HOLD_SHIFT = rl(GUI + ".tooltip.info.hold_shift").toLanguageKey();

        public static final class ChamberButton
        {
            public static final String START = rl(GUI + ".tooltip.chamber_button.start").toLanguageKey();
            public static final String PROCESS = rl(GUI + ".tooltip.chamber_button.work").toLanguageKey();
        }

		public static final class TurretButton
		{
			public static final Function<MultiblockTurret.TurretEffect, Component> effectTooltip = effect -> Component.translatable(rl(GUI + ".tooltip.turret_button.effect." + effect.getName()).toLanguageKey());
			public static final Function<MultiblockTurret.TargetMode, Component> targetModeTooltip = mode -> Component.translatable(rl(GUI + ".tooltip.turret_button.target_mode." + mode.name().toLowerCase()).toLanguageKey());
			public static final Function<Boolean, Component> onOffTooltip = bool -> Component.translatable(rl(GUI + ".tooltip.turret_button.onoff." + (bool ? "enabled" : "disabled")).toLanguageKey());
		}
	    
	    public static final class Chrysalis
	    {
		    public static final String PROGRESS_BAR = rl(GUI + ".label.chrysalis.progress_bar").toLanguageKey();
	    }

		public static final class LarvaMorph
		{
			private static final String PREFIX = "larva";

			public static final String FED = rl(PREFIX + ".fed").toLanguageKey();
			public static final String FEED = rl(PREFIX + ".gui.feed").toLanguageKey();
			public static final String NO_RECIPES = rl(PREFIX + ".gui.no_recipes").toLanguageKey();
			public static final String REFUND = rl(PREFIX + ".gui.refund").toLanguageKey();
			public static final String RESULT = rl(PREFIX + ".gui.result").toLanguageKey();
			public static final String START = rl(PREFIX + ".gui.start").toLanguageKey();
			public static final String TITLE = rl(PREFIX + ".gui.title").toLanguageKey();
			public static final String MORPHING = rl(PREFIX + ".morphing").toLanguageKey();
			public static final String READY = rl(PREFIX + ".ready").toLanguageKey();
			public static final String REFUNDED = rl(PREFIX + ".refunded").toLanguageKey();
			public static final String REJECTED = rl(PREFIX + ".rejected").toLanguageKey();
			public static final String RESERVED = rl(PREFIX + ".reserved").toLanguageKey();
			public static final String STARTED = rl(PREFIX + ".started").toLanguageKey();
			public static final String WAITING = rl(PREFIX + ".waiting").toLanguageKey();
			public static final String WAITING_FOR_CONTROL = rl(PREFIX + ".waiting_for_control").toLanguageKey();
		}

		public static final class Construction
		{
			public static final String BLOCKED = message("blocked");
			public static final String SPLICE_BLOCKED = message("splice_blocked");
			public static final String BUILT = message("built");
			public static final String CAPACITY = message("capacity");
			public static final String READ_ONLY = message("read_only");
			public static final String CHANGED = message("changed");
			public static final String CLEARED = message("cleared");
			public static final String INVALID_SURFACE = message("invalid_surface");
			public static final String MODE = message("mode");
			public static final String MODE_NODE = message("mode.node");
			public static final String MODE_NORMAL = message("mode.normal");
			public static final String MODE_VESSEL = message("mode.vessel");
			public static final String MODE_RECEPTOR = message("mode.receptor");
			public static final String SPLEEN_TITLE = message("spleen.title");
			public static final String SPLEEN_BLOCKED = message("spleen.blocked");
			public static final String SPLEEN_OCCUPIED = message("spleen.occupied");
			public static final String SPLEEN_HINT = message("spleen.hint");
			public static final String PORT_BUSY = message("port_busy");
			public static final String PORT_ENDPOINT = message("port_endpoint");
			public static final String PREVIEW = message("preview");
			public static final String SELECT_START = message("select_start");
			public static final String UNREACHABLE = message("unreachable");
			public static final String WAYPOINT_ADDED = message("waypoint_added");
			public static final String WAYPOINT_LIMIT = message("waypoint_limit");

			private static String message(String name)
			{
				return rl("message.construction." + name).toLanguageKey();
			}
		}

		public static final class Receptors
		{
			public static final String SERVO = key("servo");
			public static final String FILTER = key("filter");
			public static final String RETRIEVER = key("retriever");
			public static final String TITLE = key("title");
			public static final String NONE = key("none");
			public static final String APPLY = key("apply");
			public static final String SAMPLE_HELP = key("sample_help");
			public static final String FILTER_COPY = key("filter_copy");
			public static final String FILTER_CLEAR = key("filter_clear");
			public static final String FILTER_COUNT = key("filter_count");
			public static final String FILTER_TAG_HELP = key("filter_tag_help");
			public static final String FILTER_TAGS = key("filter_tags");
			public static final String FILTER_NO_TAGS = key("filter_no_tags");
			public static final String FILTER_RULES = key("filter_rules");
			public static final String FILTER_KIND = key("filter_kind.");
			public static final String FILTER_ANY = key("filter_any");
			public static final String FILTER_ALL = key("filter_all");
			public static final String FILTER_ANY_HELP = key("filter_any_help");
			public static final String FILTER_ALL_HELP = key("filter_all_help");
			public static final String FILTER_LEGACY = key("filter_legacy");
			public static final String REFRESH = key("refresh");
			public static final String ONLINE = key("powered");
			public static final String OFFLINE = key("unpowered");
			public static final String INVALID = key("invalid");
			public static final String ENDPOINT = key("endpoint");
			public static final String SOURCE_ALL = key("source_all");
			public static final String SOURCE_EMPTY = key("source_empty");
			public static final String SOURCE_HELP = key("source_help");
			public static final String SOURCE_RESET = key("source_reset");
			public static final String SOURCE_UNAVAILABLE = key("source_unavailable");
			public static final String SOURCE_COUNT = key("source_count");
			public static final String STATUS = key("status.");
			public static final String BATCH_INFO = key("batch_info");
			public static final String ACTIVE_INFO = key("active_info");
			public static final String STOCK_INFO = key("stock_info");
			public static final String TARGET_INFO = key("target_info");
			public static final String LIMIT_INFO = key("limit_info");
			public static final String RULE_INFO = key("rule_info");
			public static final String PAUSED = key("paused");
			public static final String SOURCE = key("source");
			public static final String RECIPIENT = key("recipient");
			public static final String SAMPLE_LABEL = key("sample");
			public static final String AMOUNT = key("amount");
			public static final String INTERVAL = key("interval");
			public static final String PRIORITY = key("priority");
			public static final String RESERVE = key("reserve");
			public static final String TARGET_STOCK = key("target_stock");
			public static final String EXTRACTION = key("extraction");
			public static final String DIRECTION = key("direction");
			public static final String BOTH = key("direction.both");
			public static final String FORWARD = key("direction.forward");
			public static final String REVERSE = key("direction.reverse");
			public static final String DENY = key("deny");
			public static final String DENY_MATCH = key("deny_match");
			public static final String ALLOW_MATCH = key("allow_match");
			public static final String SOURCES = key("sources");
			public static final String FLUID = key("fluid");
			public static final String ITEM = key("item");

			private static String key(String name)
			{
				return rl("gui.receptor." + name).toLanguageKey();
			}
		}

		public static final class Peristalsis
		{
			public static final String HELD = message("held");
			public static final String COUNT = message("count");
			public static final String CHANGE_RESULT = message("change_result");
			public static final String CHANGE_FAILED = message("change_failed");
			public static final String ORGAN_ENABLED = message("organ_enabled");
			public static final String ORGAN_DISABLED = message("organ_disabled");

			private static String message(String path)
			{
				return rl("message.peristalsis." + path).toLanguageKey();
			}
		}

		public static final class DeathMessages
		{
			private static final String CATEGORY = "death.attack";
			private static final String VANILLA_PREFIX = CATEGORY + "." + MOD_ID + ":";

			public static String key(ResourceLocation damageType)
			{
				return descriptionKey(CATEGORY, damageType);
			}

			public static String normalize(String vanillaKey)
			{
				if (vanillaKey.startsWith(VANILLA_PREFIX))
					return MOD_ID + "." + CATEGORY + "." + vanillaKey.substring(VANILLA_PREFIX.length()).replace('/', '.');
				return vanillaKey;
			}
		}

		public static final class WorldObjects
		{
			public static final String NODE_SELECTED = rl("message.trophic_node.selected").toLanguageKey();
			public static final String VESSEL_CARGO = rl("message.vessel.cargo").toLanguageKey();
			public static final String VESSEL_STATE = rl("message.vessel.state").toLanguageKey();
			public static final String VESSEL_EMPTY = rl("message.vessel.empty").toLanguageKey();
			public static final String VESSEL_FLUID = rl("message.vessel.fluid").toLanguageKey();
			public static final String VESSEL_MORE = rl("message.vessel.more").toLanguageKey();
			public static final String WALL = rl("message.vessel.wall").toLanguageKey();
			public static final String VESSEL_INTEGRITY = rl("message.vessel.integrity").toLanguageKey();
			public static final String VESSEL_SELECTED = rl("message.vessel.selected").toLanguageKey();
			public static final String INSPECT_COUNT = rl("message.world_object.inspect.count").toLanguageKey();
			public static final String INSPECT_ENTRY = rl("message.world_object.inspect.entry").toLanguageKey();
		}

		public static final class FluidCapsule
		{
			public static final String EMPTY = rl("item.fluid_capsule.empty").toLanguageKey();
			public static final String AMOUNT = rl("item.fluid_capsule.amount").toLanguageKey();
		}

		public static final class OrganicArmor
		{
			public static final BiFunction<ResourceLocation, EquipmentSlot, String> NAME =
					(typeId, slot) -> typeId.withPrefix(GUI + ".organic_armor.").withSuffix("." + slot.getName()).toLanguageKey();

			public static final class Tooltip
			{
				public static final String EMPTY = rl(GUI + ".tooltip.organic_armor.empty").toLanguageKey();
				public static final String EFFECTS = rl(GUI + ".tooltip.organic_armor.effects").toLanguageKey();
				public static final String STATS = rl(GUI + ".tooltip.organic_armor.stats").toLanguageKey();
				public static final Function<ResourceLocation, String> FLUID_EFFECT = input -> input.withPrefix(GUI + ".tooltip.organic_armor.effect.").toLanguageKey();
			}
		}

		public static final class OrganicArmorInventory
		{
			public static final String TITLE = rl(GUI + ".organic_armor_inventory.title").toLanguageKey();
			public static final String BUTTON = rl(GUI + ".organic_armor_inventory.button").toLanguageKey();
			public static final String EFFECTS = rl(GUI + ".organic_armor_inventory.effects").toLanguageKey();
			public static final String NO_ARMOR = rl(GUI + ".organic_armor_inventory.no_armor").toLanguageKey();
			public static final String ARMOR = rl(GUI + ".organic_armor_inventory.armor").toLanguageKey();
		}
		
        public static final class InfoArea
        {
            public static final class ProgressBar
            {
                public static class Tooltip
                {
                    public static final String PERCENT = rl(GUI + ".tooltip.info.progress_bar.percent").toLanguageKey();
                    public static final String DIRECT = rl(GUI + ".tooltip.info.progress_bar.direct").toLanguageKey();
                }
            }
            public static final class FluidArea
            {
                public static final class Tooltip
                {
                    public static final String NORMAL_SHORT_TOOLTIP = rl(GUI + ".tooltip.info.fluid.normal.short").toLanguageKey();
                    public static final String NORMAL_EXTENDED_TOOLTIP = rl(GUI + ".tooltip.info.fluid.normal.extended").toLanguageKey();
                    public static final String ADVANCED_TOOLTIP_DENSITY = rl(GUI + ".tooltip.info.fluid.advanced.density").toLanguageKey();
                    public static final String ADVANCED_TOOLTIP_TEMPERATURE = rl(GUI + ".tooltip.info.fluid.advanced.temperature").toLanguageKey();
                    public static final String ADVANCED_TOOLTIP_VISCOSITY = rl(GUI + ".tooltip.info.fluid.advanced.viscosity").toLanguageKey();
                }
            }
			
			public static final class GenomeStabilityInfoArea
			{
				public static final String STABILITY = rl(GUI + ".label.info.genome.stability").toLanguageKey();
				public static final String LOW_STABILITY = rl(GUI + ".label.info.genome.low_stability").toLanguageKey();
				
				public static final class Tooltip
				{
					public static final String STABILITY_TOOLTIP = rl(GUI + ".tooltip.info.genome.stability").toLanguageKey();
				}
			}
			
			public static final class ErrorInfoArea
			{
				public static final String UNKNOWN_GENE = rl (GUI + ".label.info.error.unknow_gene").toLanguageKey();
				public static final String UNKNOWN_RARITY_DATA = rl (GUI + ".label.info.error.unknow_rarity_data").toLanguageKey();
				public static final String INCOMPATIBLE_GENES = rl (GUI + ".label.info.error.incompatible_genes").toLanguageKey();
				public static final String MORE_POWERFUL_GENE = rl (GUI + ".label.info.error.more_powerful_gene").toLanguageKey();
				public static final String LOCKED_GENE = rl (GUI + ".label.info.error.locked_gene").toLanguageKey();
				public static final String DUPLICATE_GENE = rl (GUI + ".label.info.error.duplicate_gene").toLanguageKey();
			}
        }

        public static final class Textures
        {
            public static final class Tooltip
            {
                public static final ResourceLocation TOOLTIP_BACKGROUND = Database.rl("special");
                public static final ResourceLocation TOOLTIP_DECORATIONS = Database.rl("special");
            }
            public static final class JEI
            {
                public static final ResourceLocation TIME = Database.rl("textures/" + GUI + "/elements/jei/time.png");
                public static final ResourceLocation SECONDARY_OUTPUT = Database.rl("textures/" + GUI + "/elements/jei/secondary_output.png");
            }
        }

		public static final class Genome
		{
			public static final GeneInfo ACCURACY = new GeneInfo(Database.rl("accuracy"));
			public static final GeneInfo BALANCE = new GeneInfo(Database.rl("balance"));
			public static final GeneInfo SWIM_SPEED = new GeneInfo(Database.rl("swim_speed"));
			public static final GeneInfo JUMP_STRENGTH = new GeneInfo(Database.rl("jump_strength"));
			public static final GeneInfo DAMAGE = new GeneInfo(Database.rl("damage"));
			public static final GeneInfo FOOD = new GeneInfo(Database.rl("food"));
			public static final GeneInfo HEALTH = new GeneInfo(Database.rl("health"));
			public static final GeneInfo PROTECTION = new GeneInfo(Database.rl("protection"));
			public static final GeneInfo SPEED = new GeneInfo(Database.rl("speed"));
			public static final GeneInfo VAMPIRISM = new GeneInfo(Database.rl("vampirism"));
			public static final GeneInfo WINGS = new GeneInfo(Database.rl("wings"));

			public static final class Translations
			{
				public static final String GENE_RARITY = rl(GUI + ".tooltip.genome.gene.rarity").toLanguageKey();
				public static final String GENE_INSTABILITY = rl(GUI + ".tooltip.genome.gene.instability").toLanguageKey();
				public static final String GENE_INCOMPATIBILITIES = rl(GUI + ".tooltip.genome.gene.incompatibility").toLanguageKey();
				public static final String GENE_EFFECTS = rl(GUI + ".tooltip.genome.gene.effects").toLanguageKey();
				public static final String NO_GENES = rl(GUI + ".tooltip.genome.no_genes").toLanguageKey();
				public static final Function<ResourceLocation, String> GENE_NAME = input -> input.withPrefix(GUI + ".tooltip.genome.gene.name.").toLanguageKey();
				public static final String NO_GENE_EFFECT = rl(GUI + ".tooltip.genome.effect.no_effect").toLanguageKey();
				public static final Function<ResourceLocation, String> GENE_EFFECT_DESCRIPTION = input -> input.withPrefix(GUI + ".tooltip.genome.effect.").toLanguageKey();
			}
			
			public record GeneInfo(ResourceLocation id, ResourceLocation image)
			{
				public GeneInfo (ResourceLocation id)
				{
					this(id, id.withPrefix("textures/genome/").withSuffix(".png"));
				}

				public ResourceLocation getImageWithSuffix(String suffix)
				{
					return this.id.withPrefix("textures/genome/").withSuffix(suffix).withSuffix(".png");
				}
			}
		}
		
        public static final class GuideBook
        {
            public static final class Chapters
            {
                public static final ChapterInfo TITLE = new ChapterInfo(rl("title"));
                public static final ChapterInfo BASIC = new ChapterInfo(rl("basic"));
                public static final ChapterInfo ADVANCED = new ChapterInfo(rl("advanced"));
				public static final ChapterInfo LARVA = new ChapterInfo(rl("larva"));

                public record ChapterInfo(ResourceLocation location, String langKey)
                {
                    public ChapterInfo(ResourceLocation location)
                    {
                        this(location, location.withPrefix("book.chapter.").toLanguageKey());
                    }
                }
            }

            public static final class Pages
            {
                public static final PageInfo V001 = new PageInfo(rl("v001"));
                public static final PageInfo V002 = new PageInfo(rl("v002"));
                public static final PageInfo V003 = new PageInfo(rl("v003"));
                public static final PageInfo V004 = new PageInfo(rl("v004"));
                public static final PageInfo V005 = new PageInfo(rl("v005"));
				public static final PageInfo V006 = new PageInfo(rl("v006"));
	            public static final PageInfo V007 = new PageInfo(rl("v007"));
	            public static final PageInfo V0071 = new PageInfo(rl("v0071"));
				public static final PageInfo V008 = new PageInfo(rl("v008"));
	            public static final PageInfo V0081 = new PageInfo(rl("v0081"));
	            public static final PageInfo V0082 = new PageInfo(rl("v0082"));
				public static final PageInfo V261 = new PageInfo(rl("v261"));
	            public static final PageInfo V2611 = new PageInfo(rl("v2611"));
	            public static final PageInfo V262 = new PageInfo(rl("v262"));
	            public static final PageInfo V2632 = new PageInfo(rl("v2632"));
	            public static final PageInfo V2633 = new PageInfo(rl("v2633"));
	            public static final PageInfo V264 = new PageInfo(rl("v264"));
                public static final PageInfo FLESH = new PageInfo(rl("flesh"));
                public static final PageInfo NORPH_SOURCE = new PageInfo(rl("norph_source"));
                public static final PageInfo CHAMBER = new PageInfo(rl("chamber"));
				public static final PageInfo FARMING = new PageInfo(rl("farming"));
				public static final PageInfo STORAGES = new PageInfo(rl("storages"));
				public static final PageInfo CRUSHER = new PageInfo(rl("crusher"));
				public static final PageInfo SQUEEZER = new PageInfo(rl("squeezer"));
				public static final PageInfo FORGE = new PageInfo(rl("forge"));
				public static final PageInfo STOMACH = new PageInfo(rl("stomach"));
				public static final PageInfo CATCHER = new PageInfo(rl("catcher"));
				public static final PageInfo MANIPULATOR = new PageInfo(rl("manipulator"));
				public static final PageInfo FLUID_TRANSMITTER = new PageInfo(rl("fluid_transmitter"));
	            public static final PageInfo TURRET = new PageInfo(rl("turret"));
	            public static final PageInfo CHRYSALIS = new PageInfo(rl("chrysalis"));
	            public static final PageInfo ORGANIC_ARMOR = new PageInfo(rl("organic_armor"));
	            public static final PageInfo ABILITIES = new PageInfo(rl("abilities"));
				public static final PageInfo LARVA = new PageInfo(rl("larva"));
				public static final PageInfo LARVA_MORPHS = new PageInfo(rl("larva_morphs"));

                public record PageInfo(ResourceLocation location, String titleLangKey, String textLangKey)
                {
                    public PageInfo(ResourceLocation location)
                    {
                        this(location,
                                location.withPrefix("book.page.title.").toLanguageKey(),
                                location.withPrefix("book.page.text.").toLanguageKey());
                    }
                }

                public static final class Components
                {
                    public static final String SHAPED = rl(GUI + ".book.page.component.recipe.shaped").toLanguageKey();
                    public static final String SHAPELESS = rl(GUI + ".book.page.component.recipe.shapeless").toLanguageKey();
                    public static final String TICKS = rl(GUI + ".book.page.component.recipe.ticks").toLanguageKey();
                    public static final String EXP = rl(GUI + ".book.page.component.recipe.experience").toLanguageKey();
                    public static final String ARROW_LEFT = rl(GUI + ".book.page.component.arrow.back").toLanguageKey();
                    public static final String ARROW_RIGHT = rl(GUI + ".book.page.component.arrow.forward").toLanguageKey();
                    public static final String ARROW_TO_TITLE = rl(GUI + ".book.page.component.arrow.to_title").toLanguageKey();
                }
            }
        }

		public static final class Sounds
		{
	        public static final String MULTIBLOCK_MORPH_COMPLETE = Database.rl("sound.subtitle.block.morph_complete").toLanguageKey();
			public static final String ADVANCEMENT_RECEIVE = Database.rl("sound.subtitle.advancement.receive").toLanguageKey();
			public static final String WAVE_CAST = Database.rl("sound.subtitle.wave.cast").toLanguageKey();
			public static final String WAVE_TRAVEL = Database.rl("sound.subtitle.wave.travel").toLanguageKey();
			public static final String HOOK_FLY = Database.rl("sound.subtitle.hook.fly").toLanguageKey();
			public static final String HOOK_GET_OVER_HERE = Database.rl("sound.subtitle.hook.get_over_here").toLanguageKey();

            public static final String BLOCK_DESTROYED = Database.rl("sound.subtitle.block.destroyed").toLanguageKey();
            public static final String BLOCK_PLACED = Database.rl("sound.subtitle.block.placed").toLanguageKey();
            public static final String BLOCK_STEP_NORMAL = Database.rl("sound.subtitle.block.step.normal").toLanguageKey();
            public static final String BLOCK_STEP_TRAMPLED = Database.rl("sound.subtitle.block.step.trampled").toLanguageKey();
            public static final String BLOCK_STEP_LEAF = Database.rl("sound.subtitle.block.step.leaf").toLanguageKey();

            public static final String BLOCK_CHEST_OPEN = Database.rl("sound.subtitle.block.chest.open").toLanguageKey();
            public static final String BLOCK_CHEST_CLOSE = Database.rl("sound.subtitle.block.chest.close").toLanguageKey();

            public static final String BLOCK_HIVE_DECO = Database.rl("sound.subtitle.block.hive_deco").toLanguageKey();

            public static final EntitySoundSubtitle QUEEN = new EntitySoundSubtitle("queen");
            public static final EntitySoundSubtitle KSIGG = new EntitySoundSubtitle("ksigg");
            public static final EntitySoundSubtitle LARVA = new EntitySoundSubtitle("larva");
            public static final EntitySoundSubtitle ZIRIS = new EntitySoundSubtitle("ziris");
            public static final EntitySoundSubtitle INFESTOR = new EntitySoundSubtitle("infestor");
            public static final EntitySoundSubtitle SWARMLING = new EntitySoundSubtitle("swarmling");
	        public static final EntitySoundSubtitle MELONMAW = new EntitySoundSubtitle("melonmaw");
            public static final EntitySoundSubtitle GUARD = new EntitySoundSubtitle("guard");
            public static final EntitySoundSubtitle WORKER = new EntitySoundSubtitle("worker");
			public static final EntitySoundSubtitle SOLDIER = new EntitySoundSubtitle("soldier");
	        public static final EntitySoundSubtitle SERGEANT = new EntitySoundSubtitle("sergeant");
	        public static final EntitySoundSubtitle CAPTAIN = new EntitySoundSubtitle("captain");
	        public static final EntitySoundSubtitle BLACKSMITH = new EntitySoundSubtitle("blacksmith");

            public static class EntitySoundSubtitle
            {
                private final String IDLE;
                private final String HURT;
                private final String DEATH;

                public EntitySoundSubtitle(String name)
                {
                    this.IDLE = Database.rl("sound.subtitle." + name + ".idle").toLanguageKey();
                    this.HURT = Database.rl("sound.subtitle." + name + ".hurt").toLanguageKey();
                    this.DEATH = Database.rl("sound.subtitle." + name + ".death").toLanguageKey();
                }

                public String getIdle()
                {
                    return this.IDLE;
                }

                public String getHurt()
                {
                    return this.HURT;
                }

                public String getDeath()
                {
                    return this.DEATH;
                }
            }
        }

		public static final class Overlays
		{
			public static final class Tooltip
			{




			}
			
			public static final class Advancements
			{
				public static final String RECEIVE_GENE = rl(GUI + ".overlay.advancement.receive_gene").toLanguageKey();
				public static final String RECEIVE_ABILITY = rl(GUI + ".overlay.advancement.receive_ability").toLanguageKey();
			}
		}
		
        public static ResourceLocation getTexturePath(String str)
        {
            return rl("textures/" + str + ".png");
        }
    }

    public static final class Capabilities
    {
        public static final class Fluids
        {
            public static final String HANDLER = "fluid_handler";
            public static final String TANK = "tank";
            public static final String TANKS = "tanks";
            public static final String MODE = "mode";
            public static final String MODES = "modes";
            public static final String INTS = "ints";
            public static final String INDEX_TO_MODE = "index_to_mode";
            public static final class Holder
            {
                public static final String FLUID = "fluid";
                public static final String CAPACITY = "capacity";
            }
        }

        public static final class Items
        {
            public static final String HANDLER = "item_handler";
            public static final String HOLDER = "holder";
            public static final String HOLDERS = "holders";
            public static final String MODE = "mode";
            public static final String MODES = "modes";
            public static final String INTS = "ints";
            public static final String INDEX_TO_MODE = "index_to_mode";
            
			public static final class Holder
            {
                public static final String ITEM = "item";
                public static final String CAPACITY = "capacity";
            }
        }
    }
	
	public static final class SquadControl
	{
		private static final String PREFIX = "gui.squad_control";

		public static final String ABILITIES = rl(PREFIX + ".abilities").toLanguageKey();
		public static final String ABILITIES_CAST = rl(PREFIX + ".abilities_cast").toLanguageKey();
		public static final String CONTROL = rl(PREFIX + ".control").toLanguageKey();
		public static final String CONTROL_FULL = rl(PREFIX + ".control_full").toLanguageKey();
		public static final String CONTROL_OVER_LIMIT = rl(PREFIX + ".control_over_limit").toLanguageKey();
		public static final String NO_ABILITY_READY = rl(PREFIX + ".no_ability_ready").toLanguageKey();
		public static final String BLOCK = rl(PREFIX + ".block").toLanguageKey();
		public static final String LINE = rl(PREFIX + ".line").toLanguageKey();
		public static final String COLUMN = rl(PREFIX + ".column").toLanguageKey();
		public static final String ASSIGNED = rl(PREFIX + ".assigned").toLanguageKey();
		public static final String ATTACK = rl(PREFIX + ".attack").toLanguageKey();
		public static final String ATTACK_HINT = rl(PREFIX + ".attack_hint").toLanguageKey();
		public static final String EMPTY = rl(PREFIX + ".empty").toLanguageKey();
		public static final String FOLLOW = rl(PREFIX + ".follow").toLanguageKey();
		public static final String FREE = rl(PREFIX + ".free").toLanguageKey();
		public static final String HOLD = rl(PREFIX + ".hold").toLanguageKey();
		public static final String MOVE = rl(PREFIX + ".move").toLanguageKey();
		public static final String NO_ATTACK_TARGET = rl(PREFIX + ".no_attack_target").toLanguageKey();
		public static final String NO_SQUAD = rl(PREFIX + ".no_squad").toLanguageKey();
		public static final String NO_TARGET = rl(PREFIX + ".no_target").toLanguageKey();
		public static final String STATUS = rl(PREFIX + ".status").toLanguageKey();
		public static final String TITLE = rl(PREFIX + ".title").toLanguageKey();
		public static final String OTHER_OWNER = rl(PREFIX + ".other_owner").toLanguageKey();
		public static final String UNOWNED = rl(PREFIX + ".unowned").toLanguageKey();
		public static final String UNASSIGNED = rl(PREFIX + ".unassigned").toLanguageKey();
	}

	public static final class HotKeys
	{
		private static final String LEGACY_OPTION_PREFIX = "key_key." + MOD_ID + ".";
		private static final String OPTION_PREFIX = "key_" + MOD_ID + ".key.";

		public static final String CATEGORY = rl("key.categories").toLanguageKey();
		public static final String WINGS = rl("key.wings").toLanguageKey();
		public static final String CONSTRUCTION_MODE = rl("key.construction.mode").toLanguageKey();
		public static final String CONSTRUCTION_CONFIRM = rl("key.construction.confirm").toLanguageKey();
		public static final String CONSTRUCTION_CLEAR = rl("key.construction.clear").toLanguageKey();

		public static String abilitySlot(int slot)
		{
			return rl("key.ability_slot_" + (slot + 1)).toLanguageKey();
		}

		public static String normalizeOptionName(String optionName)
		{
			if (optionName.startsWith(LEGACY_OPTION_PREFIX))
				return OPTION_PREFIX + optionName.substring(LEGACY_OPTION_PREFIX.length());
			return optionName;
		}
	}

	public static final class WorldObjects
	{
		public static final ResourceLocation REGISTRY = rl("world_object_type");
		public static final String SAVED_DATA = MOD_ID + "_world_objects";
		public static final String COMMAND = MOD_ID + "_object";
	}

	public static final class SpatialAttachments
	{
		public static final ResourceLocation REGISTRY = rl("spatial_attachment_type");
		public static final ResourceLocation POLICY_REGISTRY = rl("attachment_lifecycle");
		public static final ResourceLocation BLOCK = rl("block");
		public static final ResourceLocation SURFACE = rl("surface");
		public static final ResourceLocation OBJECT = rl("object");
		public static final ResourceLocation PORT = rl("port");
		public static final ResourceLocation ALONG = rl("along");
		public static final ResourceLocation REMOVE_INVALID = rl("remove_invalid");
	}

	public static final class Vessels
	{
		public static final ResourceLocation VESSEL = rl("vessel");
		public static final ResourceLocation TROPHIC_NODE = rl("trophic_node");
		public static final ResourceLocation DEFAULT_PROFILE = rl("standard");
		public static final ResourceLocation COLLISION_SURFACE = rl("collision_surface");
		public static final ResourceLocation SURFACE_RULE_REGISTRY = rl("vessel_surface_rule");
		public static final String VESSEL_PROFILES = "vessel_profiles";
		public static final String TROPHIC_NODE_PROFILES = "trophic_node_profiles";
		public static final String PERISTALTIC_PROFILES = "peristaltic_profiles";
	}

	public static final class Receptors
	{
		public static final ResourceLocation OBJECT = rl("receptor");
		public static final ResourceLocation MODE_REGISTRY = rl("receptor_mode");
		public static final ResourceLocation SERVO = rl("servo");
		public static final ResourceLocation FILTER = rl("filter");
		public static final ResourceLocation RETRIEVER = rl("retriever");
	}

	public static final class Interactions
	{
		public static final String WALL_GROUPS = "transport_wall_groups";
		public static final String REACTIONS = "transport_reactions";
		public static final ResourceLocation PARTICIPANTS = rl("interaction_participant_type");
		public static final ResourceLocation PREDICATES = rl("interaction_predicate_type");
		public static final ResourceLocation CONDITIONS = rl("interaction_condition_type");
		public static final ResourceLocation EFFECTS = rl("interaction_effect_type");
		public static final ResourceLocation TRIGGERS = rl("interaction_trigger_type");
		public static final ResourceLocation ROUTING = rl("interaction_routing_type");
		public static final ResourceLocation CARGO = rl("cargo");
		public static final ResourceLocation WORLD_OBJECT = rl("world_object");
		public static final ResourceLocation BLOCK = rl("block");
		public static final ResourceLocation WORLD_FLUID = rl("world_fluid");
		public static final ResourceLocation ENTITY = rl("entity");
		public static final ResourceLocation SHELL = rl("shell");
		public static final ResourceLocation RESOURCE = rl("resource");
		public static final ResourceLocation ALL_OF = rl("all_of");
		public static final ResourceLocation ANY_OF = rl("any_of");
		public static final ResourceLocation NOT = rl("not");
		public static final ResourceLocation PARTICIPANT_TYPE = rl("participant_type");
		public static final ResourceLocation OBJECT_TYPE = rl("object_type");
		public static final ResourceLocation OBJECT_PROFILE_TAG = rl("object_profile_tag");
		public static final ResourceLocation OBJECT_PROFILE = rl("object_profile");
		public static final ResourceLocation BLOCK_STATE = rl("block_state");
		public static final ResourceLocation FLUID_STATE = rl("fluid_state");
		public static final ResourceLocation ENTITY_TYPE = rl("entity_type");
		public static final ResourceLocation SHELL_PROPERTY = rl("shell_property");
		public static final ResourceLocation MEDIUM = rl("medium");
		public static final ResourceLocation RELATIVE_SPEED = rl("relative_speed");
		public static final ResourceLocation DIRECTION = rl("direction");
		public static final ResourceLocation DURATION = rl("duration");
		public static final ResourceLocation PARTICIPANT = rl("participant");
		public static final ResourceLocation ENVIRONMENT = rl("environment");
		public static final ResourceLocation ON_CONTACT = rl("on_contact");
		public static final ResourceLocation PERIODIC_CONTACT = rl("periodic_contact");
		public static final ResourceLocation ON_SEPARATION = rl("on_separation");
		public static final ResourceLocation ACCUMULATED_CONTACT = rl("accumulated_contact");
		public static final ResourceLocation AFTER_CONTACT = rl("after_contact");
		public static final ResourceLocation DOMINANT_FLOW = rl("dominant_flow");
		public static final ResourceLocation CONSUME = rl("consume");
		public static final ResourceLocation CREATE_CARGO = rl("create_cargo");
		public static final ResourceLocation CHANGE_AMOUNT = rl("change_amount");
		public static final ResourceLocation CHANGE_COMPONENTS = rl("change_components");
		public static final ResourceLocation MERGE = rl("merge");
		public static final ResourceLocation SPLIT = rl("split");
		public static final ResourceLocation DAMAGE_OBJECT = rl("damage_object");
		public static final ResourceLocation RUPTURE_VESSEL = rl("rupture_vessel");
		public static final ResourceLocation DAMAGE_SHELL = rl("damage_shell");
		public static final ResourceLocation OPEN_SHELL = rl("open_shell");
		public static final ResourceLocation RELEASE = rl("release");
		public static final ResourceLocation TRUNK = rl("trunk");
		public static final ResourceLocation FELL_TREE = rl("fell_tree");
		public static final ResourceLocation HAS_ITEM_ABILITY = rl("has_item_ability");
		public static final ResourceLocation USE_ITEM_ABILITY = rl("use_item_ability");
		public static final ResourceLocation RANDOM_TICK_BLOCK = rl("random_tick_block");
		public static final ResourceLocation CHANGE_DIRECTION = rl("change_direction");
		public static final ResourceLocation REDIRECT = rl("redirect");
		public static final ResourceLocation SOUND = rl("sound");
		public static final ResourceLocation PARTICLES = rl("particles");
	}

	public static final class Transport
	{
		public static final ResourceLocation RESOURCE_REGISTRY = rl("transport_resource_type");
		public static final ResourceLocation PREDICATE_REGISTRY = rl("transport_resource_predicate_type");
		public static final ResourceLocation ENDPOINT_REGISTRY = rl("transport_endpoint_adapter");
		public static final ResourceLocation MEDIUM_REGISTRY = rl("transport_medium");
		public static final ResourceLocation PERISTALTIC = rl("peristaltic");
		public static final String PERISTALTIC_DATA = MOD_ID + "_peristalsis";
		public static final String PERISTALTIC_COMMAND = MOD_ID + "_transport";
		public static final String TRANSMITTER_ENABLED = "peristalsis_enabled";
		public static final String PROFILES = "transport_resource_profiles";
		public static final String PREDICATES = "transport_resource_predicates";
		public static final ResourceLocation ITEM = rl("item");
		public static final ResourceLocation FLUID = rl("fluid");
		public static final ResourceLocation ITEM_UNIT = rl("item_unit");
		public static final ResourceLocation MILLIBUCKET_UNIT = rl("millibucket");
		public static final ResourceLocation ANY = rl("any");
		public static final ResourceLocation RESOURCE_TYPE = rl("resource_type");
		public static final ResourceLocation TAG = rl("tag");
		public static final ResourceLocation RECEPTOR_RULES = rl("receptor_rules");
		public static final ResourceLocation AMOUNT = rl("amount");
		public static final ResourceLocation COMPONENTS = rl("components");
		public static final ResourceLocation SAMPLE = rl("sample");
		public static final ResourceLocation ALL_OF = rl("all_of");
		public static final ResourceLocation ANY_OF = rl("any_of");
		public static final ResourceLocation NOT = rl("not");
		public static final ResourceLocation BLOCK_ITEM = rl("block_item");
		public static final ResourceLocation BLOCK_FLUID = rl("block_fluid");
	}

	public static final class Network
	{
		public static final ResourceLocation C2S_RECEPTOR_EDIT = rl("c2s_receptor_edit");
		public static final ResourceLocation C2S_RECEPTOR_FILTER_RULES = rl("c2s_receptor_filter_rules");
		public static final ResourceLocation S2C_RECEPTOR_VIEW = rl("s2c_receptor_view");
		public static final ResourceLocation C2S_ACTIVATE_ABILITY = rl("c2s_activate_ability");
		public static final ResourceLocation C2S_ADD_UNLOCKED_GENES = rl("c2s_add_unlocked_genes");
		public static final ResourceLocation C2S_GUI_DATA = rl("c2s_gui_data");
		public static final ResourceLocation C2S_LARVA_MORPH_ACTION = rl("c2s_larva_morph_action");
		public static final ResourceLocation C2S_OPEN_ORGANIC_ARMOR_INVENTORY = rl("c2s_open_organic_armor_inventory");
		public static final ResourceLocation C2S_RECIPE_REQUEST = rl("c2s_recipe_request");
		public static final ResourceLocation C2S_SQUAD_ABILITY = rl("c2s_squad_ability");
		public static final ResourceLocation C2S_SQUAD_CONTROL = rl("c2s_squad_control");
		public static final ResourceLocation C2S_VESSEL_TOOL_ACTION = rl("c2s_vessel_tool_action");
		public static final ResourceLocation C2S_WINGS = rl("c2s_wings");
		public static final ResourceLocation C2S_WINGS_FLIGHT_INPUT = rl("c2s_wings_flight_input");
		public static final ResourceLocation C2S_WORLD_OBJECT_ACTION = rl("c2s_world_object_action");
		public static final ResourceLocation S2C_ABILITY_CAST = rl("s2c_ability_cast");
		public static final ResourceLocation S2C_GENOME_EFFECTS_SYNC = rl("s2c_genome_effects_sync");
		public static final ResourceLocation S2C_GENOME_SYNC = rl("s2c_genome_sync");
		public static final ResourceLocation S2C_HOOK = rl("s2c_hook");
		public static final ResourceLocation S2C_LARVA_MORPH_VIEW = rl("s2c_larva_morph_view");
		public static final ResourceLocation S2C_MORPHER_CONTENTS = rl("s2c_morpher_contents");
		public static final ResourceLocation S2C_ORGANIC_ARMOR_SYNC = rl("s2c_organic_armor_sync");
		public static final ResourceLocation S2C_RECIPE_RESPONSE = rl("s2c_recipe_response");
		public static final ResourceLocation S2C_SPIKE = rl("s2c_spike");
		public static final ResourceLocation S2C_SPIKE_BARRAGE_CAST = rl("s2c_spike_barrage_cast");
		public static final ResourceLocation S2C_SPIKE_IMPACT = rl("s2c_spike_impact");
		public static final ResourceLocation S2C_SQUAD_CONTROL = rl("s2c_squad_control");
		public static final ResourceLocation S2C_UNLOCKED_ABILITIES = rl("s2c_unlocked_abilities");
		public static final ResourceLocation S2C_UNLOCKED_GENOME_SYNC = rl("s2c_unlocked_genome_sync");
		public static final ResourceLocation S2C_VESSEL_PREVIEW = rl("s2c_vessel_preview");
		public static final ResourceLocation S2C_BALLISTIC_AIM = rl("s2c_ballistic_aim");
		public static final ResourceLocation C2S_BALLISTIC_AIM = rl("c2s_ballistic_aim");
		public static final ResourceLocation S2C_BALLISTIC_FLIGHT = rl("s2c_ballistic_flight");
		public static final ResourceLocation S2C_VESSEL_WALL = rl("s2c_vessel_wall");
		public static final ResourceLocation C2S_VESSEL_WALL = rl("c2s_vessel_wall");
		public static final ResourceLocation C2S_INSPECT_TRANSPORT = rl("c2s_inspect_transport");
		public static final ResourceLocation S2C_RECEPTOR_STATUS = rl("s2c_receptor_status");
		public static final ResourceLocation S2C_VESSEL_CONTENTS = rl("s2c_vessel_contents");
		public static final ResourceLocation S2C_VESSEL_FLOW = rl("s2c_vessel_flow");
		public static final ResourceLocation S2C_WAVE = rl("s2c_wave");
		public static final ResourceLocation S2C_WINGS = rl("s2c_wings");
		public static final ResourceLocation S2C_WORLD_OBJECT = rl("s2c_world_object");
	}

	public static String descriptionKey(String type, ResourceLocation id)
	{
		return id.getNamespace() + "." + type + "." + id.getPath().replace('/', '.');
	}

	public static String blockDescriptionKey(Block block)
	{
		return descriptionKey("block", BuiltInRegistries.BLOCK.getKey(block));
	}

	public static String itemDescriptionKey(Item item)
	{
		return descriptionKey("item", BuiltInRegistries.ITEM.getKey(item));
	}

	public static String effectDescriptionKey(MobEffect effect)
	{
		return descriptionKey("effect", BuiltInRegistries.MOB_EFFECT.getKey(effect));
	}

	public static String entityDescriptionKey(EntityType<?> entityType)
	{
		return descriptionKey("entity", BuiltInRegistries.ENTITY_TYPE.getKey(entityType));
	}

    public static ResourceLocation rl(String name)
    {
        Preconditions.checkNotNull(name);
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, name);
    }

    public static ResourceLocation mineRl(String name)
    {
        Preconditions.checkNotNull(name);
        return ResourceLocation.withDefaultNamespace(name);
    }

    public static ResourceLocation neoRl(String name)
    {
        Preconditions.checkNotNull(name);
        return ResourceLocation.fromNamespaceAndPath("neoforge", name);
    }

    public static String rlStr(String name)
    {
        return rl(name).toString();
    }
}
