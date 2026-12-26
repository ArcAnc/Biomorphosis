/**
 * @author ArcAnc
 * Created at: 27.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.ability.*;
import com.arcanc.biomorphosis.content.ability.hook.HookAbility;
import com.arcanc.biomorphosis.content.ability.hook.HookAbilityType;
import com.arcanc.biomorphosis.content.ability.spike.SpikeBarrageAbility;
import com.arcanc.biomorphosis.content.ability.spike.SpikeBarrageAbilityType;
import com.arcanc.biomorphosis.content.ability.wave.WaveAbility;
import com.arcanc.biomorphosis.content.ability.wave.WaveAbilityType;
import com.arcanc.biomorphosis.content.block.*;
import com.arcanc.biomorphosis.content.block.block_entity.*;
import com.arcanc.biomorphosis.content.block.block_entity.ber.*;
import com.arcanc.biomorphosis.content.block.multiblock.*;
import com.arcanc.biomorphosis.content.block.multiblock.definition.IMultiblockDefinition;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.*;
import com.arcanc.biomorphosis.content.block.norph.NorphBlock;
import com.arcanc.biomorphosis.content.block.norph.NorphOverlay;
import com.arcanc.biomorphosis.content.block.norph.NorphStairs;
import com.arcanc.biomorphosis.content.block.norph.source.NorphSource;
import com.arcanc.biomorphosis.content.block.norph.source.NorphSourceBlock;
import com.arcanc.biomorphosis.content.book_data.BookChapterData;
import com.arcanc.biomorphosis.content.book_data.BookPageData;
import com.arcanc.biomorphosis.content.effect.AcidEffect;
import com.arcanc.biomorphosis.content.effect.InfestationEffect;
import com.arcanc.biomorphosis.content.entity.*;
import com.arcanc.biomorphosis.content.entity.ai.brain.sensor.SwarmHurtBySensor;
import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.content.entity.renderer.*;
import com.arcanc.biomorphosis.content.entity.renderer.srf.BlacksmithRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.CaptainRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SergeantRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SoldierRenderer;
import com.arcanc.biomorphosis.content.entity.squad.SwarmControlLimit;
import com.arcanc.biomorphosis.content.entity.squad.SwarmUnit;
import com.arcanc.biomorphosis.content.entity.srf.Blacksmith;
import com.arcanc.biomorphosis.content.entity.srf.Captain;
import com.arcanc.biomorphosis.content.entity.srf.Sergeant;
import com.arcanc.biomorphosis.content.entity.srf.Soldier;
import com.arcanc.biomorphosis.content.fluid.BioBaseFluid;
import com.arcanc.biomorphosis.content.fluid.BioFluidType;
import com.arcanc.biomorphosis.content.fluid.client.FluidClientCallbacks;
import com.arcanc.biomorphosis.content.gui.container_menu.*;
import com.arcanc.biomorphosis.content.gui.screen.container.*;
import com.arcanc.biomorphosis.content.item.*;
import com.arcanc.biomorphosis.content.mutations.GeneDefinition;
import com.arcanc.biomorphosis.content.mutations.GenomeInstance;
import com.arcanc.biomorphosis.content.mutations.PausedMutation;
import com.arcanc.biomorphosis.content.mutations.UnlockedGenome;
import com.arcanc.biomorphosis.content.mutations.templates.GenomeTemplate;
import com.arcanc.biomorphosis.content.mutations.types.*;
import com.arcanc.biomorphosis.content.mutations.wings.WingsFlightData;
import com.arcanc.biomorphosis.content.mutations.wings.WingsFlightInput;
import com.arcanc.biomorphosis.content.organic_armor.*;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionTypes;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterMenu;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTypes;
import com.arcanc.biomorphosis.content.worldgen.biome.wastes.WastesSpireFeature;
import com.arcanc.biomorphosis.content.worldgen.spawner.SpawnerStructure;
import com.arcanc.biomorphosis.content.worldgen.srf.SRFChestLootProcessor;
import com.arcanc.biomorphosis.content.worldgen.srf.SRFHeadquarters;
import com.arcanc.biomorphosis.content.worldgen.srf.orders.PalladinOrder;
import com.arcanc.biomorphosis.content.worldgen.swarm_village.SwarmChestLootProcessor;
import com.arcanc.biomorphosis.content.worldgen.swarm_village.SwarmVillageStructure;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectTypes;
import com.arcanc.biomorphosis.content.worldobject.attachment.AttachmentTypes;
import com.arcanc.biomorphosis.data.loot.modifiers.FleshLootModifier;
import com.arcanc.biomorphosis.data.recipe.*;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.data.recipe.input.*;
import com.arcanc.biomorphosis.mixin.FluidTypeRarityAccessor;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.enumextensions.RarityExtension;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.*;
import org.apache.commons.lang3.mutable.Mutable;
import org.apache.commons.lang3.mutable.MutableObject;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public final class Registration
{
    public static class DataComponentsReg
    {
        public static final DeferredRegister.DataComponents TYPES = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Database.MOD_ID);

		public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> RECEPTOR_FILTER_SAMPLES =
				TYPES.registerComponentType(Database.DataComponents.RECEPTOR_FILTER_SAMPLES, builder -> builder.
						persistent(ReceptorFilterItem.SAMPLES_CODEC).
						networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ReceptorFilterItem.SAMPLES_CODEC)));
		public static final DeferredHolder<DataComponentType<?>, DataComponentType<ReceptorFilterRules>> RECEPTOR_FILTER_RULES =
				TYPES.registerComponentType(Database.DataComponents.RECEPTOR_FILTER_RULES, builder -> builder.
						persistent(ReceptorFilterRules.CODEC).networkSynchronized(ReceptorFilterRules.STREAM_CODEC));

		public static final DeferredHolder<DataComponentType<?>, DataComponentType<VesselTool.Mode>> VESSEL_TOOL_MODE =
				TYPES.registerComponentType(Database.DataComponents.VESSEL_TOOL_MODE, builder -> builder.
						persistent(VesselTool.Mode.CODEC).
						networkSynchronized(ByteBufCodecs.fromCodec(VesselTool.Mode.CODEC)));

	    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FluidCapsuleItem.CapsuleContainer>> FLUID_CAPSULE = TYPES.registerComponentType(
			    Database.DataComponents.FLUID_CAPSULE,
			    builder -> builder.
					    persistent(FluidCapsuleItem.CapsuleContainer.CODEC).
					    networkSynchronized(FluidCapsuleItem.CapsuleContainer.STREAM_CODEC));

        private static void init (final IEventBus bus)
        {
            TYPES.register(bus);
        }
    }

	public static class DataAttachmentsReg
	{
		public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Database.MOD_ID);

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<VesselTool.Draft>> VESSEL_DRAFT =
				TYPES.register(Database.DataAttachments.VESSEL_DRAFT, () -> AttachmentType.builder(VesselTool.Draft :: new).build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<AcidEffect.AcidStacks>> ACID_STACKS = TYPES.register(
				Database.DataAttachments.ACID_STACKS,
				() -> AttachmentType.builder(() -> AcidEffect.AcidStacks.EMPTY).
						serialize(AcidEffect.AcidStacks.CODEC).
						sync(AcidEffect.AcidStacks.STREAM_CODEC).
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<UUID>> SWARM_OWNER = TYPES.register(
				"swarm_owner",
				() -> AttachmentType.builder(() -> Util.NIL_UUID).
						serialize(UUIDUtil.CODEC).
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<MobAbilityCaster>> MOB_ABILITY_CASTS = TYPES.register(
				"mob_ability_casts",
				() -> AttachmentType.builder(MobAbilityCaster :: new).serialize(MobAbilityCaster.CODEC).build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<GenomeInstance>> GENOME = TYPES.register(
				Database.DataAttachments.GENOME,
				() -> AttachmentType.builder(GenomeInstance :: empty).
						serialize(GenomeInstance.CODEC).
						copyOnDeath().
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<PausedMutation>>> PAUSED_MUTATION = TYPES.register(
				"paused_mutation",
				() -> AttachmentType.<Optional<PausedMutation>>builder(Optional :: empty).
						serialize(PausedMutation.ATTACHMENT_CODEC).
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<UnlockedGenome>> UNLOCKED_GENOME = TYPES.register(
				Database.DataAttachments.UNLOCKED_GENOME,
				() -> AttachmentType.builder(UnlockedGenome :: empty).
						serialize(UnlockedGenome.CODEC).
						copyOnDeath().
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<OrganicArmorState>> ORGANIC_ARMOR = TYPES.register(
				Database.DataAttachments.ORGANIC_ARMOR,
				() -> AttachmentType.builder(OrganicArmorState :: empty).
						serialize(OrganicArmorState.CODEC).
						copyOnDeath().
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<WingsFlightData>> WINGS_FLIGHT = TYPES.register(
				Database.DataAttachments.WINGS_FLIGHT,
				() -> AttachmentType.builder(WingsFlightData :: empty).
						serialize(WingsFlightData.CODEC).
						sync(WingsFlightData.STREAM_CODEC).
						build());
		
		public static final DeferredHolder<AttachmentType<?>, AttachmentType<WingsFlightInput>> WINGS_FLIGHT_INPUT = TYPES.register(
				Database.DataAttachments.WINGS_FLIGHT_INPUT,
				() -> AttachmentType.builder(() -> WingsFlightInput.EMPTY).build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityLoadout>> ABILITY_LOADOUT = TYPES.register(
				Database.DataAttachments.ABILITY_LOADOUT,
				() -> AttachmentType.builder(AbilityLoadout :: empty).
						serialize(AbilityLoadout.CODEC).
						sync(AbilityLoadout.STREAM_CODEC).
						copyOnDeath().
						build());

		public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityCastingState>> ABILITY_CASTING = TYPES.register(
				Database.DataAttachments.ABILITY_CASTING,
				() -> AttachmentType.builder(AbilityCastingState :: empty).
						serialize(AbilityCastingState.CODEC).
						build());

		private static void init (final IEventBus bus)
		{
			TYPES.register(bus);
		}
	}

	public static class GlobalLootModifiersReg
	{
		public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Database.MOD_ID);

		public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<FleshLootModifier>> FLESH_MODIFIER = MODIFIERS.register(
				"flesh_modifier", () -> FleshLootModifier.CODEC);

		private static void init (final IEventBus bus)
		{
			MODIFIERS.register(bus);
		}
	}

    public static class EntityReg
    {

        public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, Database.MOD_ID);

        public static final EntityEntry<Queen> MOB_QUEEN = makeEntityType(
                "queen",
                Queen.class,
                Queen :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        sized(1.5f, 2.3f).
                        eyeHeight(2.05f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(12654873).
		                highlightSpawnEggColor(7475473).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 50).
                                add(Attributes.ATTACK_DAMAGE, 10).
                                add(Attributes.KNOCKBACK_RESISTANCE, 1.0f).
                                add(Attributes.FOLLOW_RANGE, 32).
                                add(Attributes.MOVEMENT_SPEED, 0.2f).
                                add(Attributes.ARMOR, 5)).
                        rendererProvider(FMLLoader.getDist().isClient() ? QueenRenderer::new : null),
                itemProps -> ItemReg.baseProps.
                        andThen(props -> props.rarity(RarityExtension.BIO_ULTRA_RARE.getValue())).
                        accept(itemProps));

        public static final EntityEntry<QueenGuard> MOB_QUEEN_GUARD = makeEntityType(
                "guard",
                QueenGuard.class,
                QueenGuard :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(2.1f).
                        sized(1.2f, 2.2f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(3).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(0, 40, 2)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(43, 3, 99)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 25).
                                add(Attributes.ATTACK_DAMAGE, 6).
                                add(Attributes.KNOCKBACK_RESISTANCE, 1.0f).
                                add(Attributes.FOLLOW_RANGE, 16).
                                add(Attributes.MOVEMENT_SPEED, 0.3f).
                                add(Attributes.ARMOR, 10).
                                add(Attributes.ARMOR_TOUGHNESS, 5)).
                        rendererProvider(FMLLoader.getDist().isClient() ? QueenGuardRenderer::new : null),
                itemProps -> ItemReg.baseProps.
                        andThen(props -> props.rarity(RarityExtension.BIO_ULTRA_RARE.getValue())).
                        accept(itemProps));

        public static final EntityEntry<Worker> MOB_WORKER = makeEntityType(
                "worker",
                Worker.class,
                Worker::new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(1.6f).
                        sized(0.8f, 1.65f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(5).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(34, 97, 13)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(33, 26, 93)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 40).
                                add(Attributes.ATTACK_DAMAGE, 6).
                                add(Attributes.FOLLOW_RANGE, 12).
                                add(Attributes.MOVEMENT_SPEED, 0.2f)).
                        rendererProvider(FMLLoader.getDist().isClient() ? WorkerRenderer::new : null),
                itemProps -> ItemReg.baseProps.
                        andThen(props -> props.rarity(RarityExtension.BIO_ULTRA_RARE.getValue())).
                        accept(itemProps));

        public static final EntityEntry<Ksigg> MOB_KSIGG = makeEntityType(
                "ksigg",
                Ksigg.class,
                Ksigg :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(0.5f).
                        sized(1.4f, 1.3f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(42, 34, 23)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(14, 71, 20)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 30).
                                add(Attributes.ATTACK_DAMAGE, 8).
                                add(Attributes.FOLLOW_RANGE, 12).
                                add(Attributes.MOVEMENT_SPEED, 0.15f)).
                        rendererProvider(FMLLoader.getDist().isClient() ? KsiggRenderer::new : null),
                itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

        public static final EntityEntry<Larva> MOB_LARVA = makeEntityType(
                "larva",
                Larva.class,
                Larva :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(0.05f).
                        sized(0.5f, 0.3f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(81, 39, 6)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(237, 159, 1)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 6).
                                add(Attributes.ATTACK_DAMAGE, 2).
                                add(Attributes.MOVEMENT_SPEED, 0.1f).
                                add(Attributes.FOLLOW_RANGE, 12).
                                add(Attributes.ARMOR, 20).
                                add(Attributes.ARMOR_TOUGHNESS, 10)).
                        rendererProvider(FMLLoader.getDist().isClient() ? LarvaRenderer::new : null),
                itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

        public static final EntityEntry<Ziris> MOB_ZIRIS = makeEntityType(
                "ziris",
                Ziris.class,
                Ziris :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(8).
                        eyeHeight(1.0f).
                        sized(0.5f, 1.2f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(38, 29, 12)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(76, 89, 34)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 40).
                                add(Attributes.ATTACK_DAMAGE, 8).
                                add(Attributes.FLYING_SPEED, 0.4f).
                                add(Attributes.MOVEMENT_SPEED, 0.4f).
                                add(Attributes.FOLLOW_RANGE, 16f)).
                        rendererProvider(FMLLoader.getDist().isClient() ? ZirisRenderer::new : null),
                itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

        public static final EntityEntry<Infestor> MOB_INFESTOR = makeEntityType(
                "infestor",
                Infestor.class,
                Infestor :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(1.5f).
                        sized(1.2f, 1.6f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(19, 54, 34)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(64, 94, 14)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 30).
                                add(Attributes.ATTACK_DAMAGE, 1).
                                add(Attributes.MOVEMENT_SPEED, 0.2f).
                                add(Attributes.FOLLOW_RANGE, 16).
                                add(Attributes.ARMOR, 2)).
                        rendererProvider(FMLLoader.getDist().isClient() ? InfestorRenderer::new : null),
                itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

        public static final EntityEntry<Swarmling> MOB_SWARMLING= makeEntityType(
                "swarmling",
                Swarmling.class,
                Swarmling :: new,
                MobCategory.MONSTER,
                builder -> builder.
                        canSpawnFarFromPlayer().
                        clientTrackingRange(6).
                        eyeHeight(0.55f).
                        sized(0.6f, 0.6f).
                        immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
                        updateInterval(4).
		                backgroundSpawnEggColor(MathHelper.ColorHelper.color(17, 91, 23)).
		                highlightSpawnEggColor(MathHelper.ColorHelper.color(42, 92, 77)).
                        attributeProvider(() -> LivingEntity.createLivingAttributes().
                                add(Attributes.MAX_HEALTH, 30).
                                add(Attributes.ATTACK_DAMAGE, 8).
                                add(Attributes.MOVEMENT_SPEED, 0.3f).
                                add(Attributes.FOLLOW_RANGE, 16).
                                add(Attributes.ARMOR, 2)).
                        rendererProvider(FMLLoader.getDist().isClient() ? SwarmlingRenderer::new : null),
                itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

		public static final EntityEntry<MelonMaw> MOB_MELON_MAW = makeEntityType(
				"melonmaw",
				MelonMaw.class,
				MelonMaw :: new,
				MobCategory.MONSTER,
				builder -> builder.
						canSpawnFarFromPlayer().
						clientTrackingRange(6).
						eyeHeight(0.95f).
						sized(0.7f, 0.98f).
						immuneTo(Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH).
						updateInterval(4).
						backgroundSpawnEggColor(MathHelper.ColorHelper.color(144, 159, 23)).
						highlightSpawnEggColor(MathHelper.ColorHelper.color(223, 255, 0)).
						attributeProvider(() -> LivingEntity.createLivingAttributes().
								add(Attributes.MAX_HEALTH, 20).
								add(Attributes.ATTACK_DAMAGE, 8).
								add(Attributes.MOVEMENT_SPEED, 0.4f).
								add(Attributes.FOLLOW_RANGE, 16).
								add(Attributes.ARMOR, 2)).
						rendererProvider(FMLLoader.getDist().isClient() ? MelonMawRenderer::new : null),
				itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

		public static final EntityEntry<TurretProjectile> PROJECTILE_TURRET = makeEntityType(
				"projectile_turret",
				TurretProjectile.class,
				TurretProjectile::new,
				MobCategory.MISC,
				builder -> builder.
						sized(0.5f, 0.5f).
						eyeHeight(0.13f).
						clientTrackingRange(4).
						updateInterval(20).
						rendererProvider(FMLLoader.getDist().isClient() ? TurretProjectileRenderer::new : null),
				null);

		public static final EntityEntry<ZirisProjectile> PROJECTILE_ZIRIS = makeEntityType(
				"projectile_ziris",
				ZirisProjectile.class,
				ZirisProjectile::new,
				MobCategory.MISC,
				builder -> builder.
						sized(0.5f, 0.5f).
						eyeHeight(0.13f).
						clientTrackingRange(4).
						updateInterval(20).
						rendererProvider(FMLLoader.getDist().isClient() ? ZirisProjectileRenderer::new : null),
				null);

		public static final EntityEntry<Soldier> MOB_BASE_SOLDIER = makeEntityType(
				"soldier",
				Soldier.class,
				Soldier :: new,
				MobCategory.CREATURE,
				builder -> builder.
						canSpawnFarFromPlayer().
						clientTrackingRange(4).
						eyeHeight(1.62f).
						sized(0.6f, 1.95f).
						backgroundSpawnEggColor(MathHelper.ColorHelper.color(193, 163, 134)).
						highlightSpawnEggColor(MathHelper.ColorHelper.color(119, 119, 119)).
						attributeProvider(() -> PathfinderMob.createMobAttributes().
								add(Attributes.MAX_HEALTH, 30).
								add(Attributes.ATTACK_DAMAGE, 8).
								add(Attributes.MOVEMENT_SPEED, 0.27f).
								add(Attributes.ARMOR, 4)).
						rendererProvider(FMLLoader.getDist().isClient() ? SoldierRenderer::new : null),
				itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

	    public static final EntityEntry<Sergeant> MOB_BASE_SERGEANT = makeEntityType(
			    "sergeant",
			    Sergeant.class,
			    Sergeant :: new,
			    MobCategory.CREATURE,
			    builder -> builder.
					    canSpawnFarFromPlayer().
					    clientTrackingRange(4).
					    eyeHeight(1.62f).
					    sized(0.6f, 1.95f).
					    backgroundSpawnEggColor(MathHelper.ColorHelper.color(193, 163, 134)).
					    highlightSpawnEggColor(MathHelper.ColorHelper.color(249, 179, 5)).
					    attributeProvider(() -> PathfinderMob.createMobAttributes().
					            add(Attributes.MAX_HEALTH, 40).
					            add(Attributes.ATTACK_DAMAGE, 10).
					            add(Attributes.MOVEMENT_SPEED, 0.27f).
					            add(Attributes.ARMOR, 6)).
					    rendererProvider(FMLLoader.getDist().isClient() ? SergeantRenderer::new : null),
			    itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

	    public static final EntityEntry<Captain> MOB_BASE_CAPTAIN = makeEntityType(
			    "captain",
			    Captain.class,
			    Captain :: new,
			    MobCategory.CREATURE,
			    builder -> builder.
					    canSpawnFarFromPlayer().
					    clientTrackingRange(4).
					    eyeHeight(1.62f).
					    sized(0.6f, 1.95f).
					    backgroundSpawnEggColor(MathHelper.ColorHelper.color(193, 163, 134)).
					    highlightSpawnEggColor(MathHelper.ColorHelper.color(68, 219, 224)).
					    attributeProvider(() -> PathfinderMob.createMobAttributes().
					            add(Attributes.MAX_HEALTH, 50).
					            add(Attributes.ATTACK_DAMAGE, 12).
					            add(Attributes.MOVEMENT_SPEED, 0.27f).
					            add(Attributes.ARMOR, 8)).
					    rendererProvider(FMLLoader.getDist().isClient() ? CaptainRenderer::new : null),
			    itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

	    public static final EntityEntry<Blacksmith> MOB_BASE_BLACKSMITH = makeEntityType(
			    "blacksmith",
			    Blacksmith.class,
			    Blacksmith :: new,
			    MobCategory.CREATURE,
			    builder -> builder.
					    canSpawnFarFromPlayer().
					    clientTrackingRange(4).
					    eyeHeight(1.62f).
					    sized(0.6f, 1.95f).
					    backgroundSpawnEggColor(MathHelper.ColorHelper.color(193, 163, 134)).
					    highlightSpawnEggColor(MathHelper.ColorHelper.color(108, 47, 25)).
					    attributeProvider(() -> PathfinderMob.createMobAttributes().
					            add(Attributes.MAX_HEALTH, 30).
					            add(Attributes.ATTACK_DAMAGE, 8).
					            add(Attributes.MOVEMENT_SPEED, 0.27f).
					            add(Attributes.ARMOR, 4)).
					    rendererProvider(FMLLoader.getDist().isClient() ? BlacksmithRenderer::new : null),
			    itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

        private static <T extends Entity> EntityEntry<T> makeEntityType(String name,
                                                                      Class<T> entityClass,
                                                                      EntityType.EntityFactory<T> factory,
                                                                      MobCategory category,
                                                                      UnaryOperator<BioEntityType.BioTypeBuilder<T>> typeBuilder,
                                                                      Consumer<Item.Properties> additionalProperties)
        {
            return new EntityEntry<>(name, entityClass, factory, category, typeBuilder, additionalProperties);
        }

        public static class EntityEntry<T extends Entity>
        {
            private final DeferredHolder<EntityType<?>, EntityType<T>> entityHolder;
            private final DeferredHolder<Item, SpawnEggItem> eggHolder;
			private final EntitySoundEntry sounds;

            @SuppressWarnings("unchecked")
            public EntityEntry(String name,
                               Class<T> entityClass,
                               EntityType.EntityFactory<T> factory,
                               MobCategory category,
                               UnaryOperator<BioEntityType.BioTypeBuilder<T>> typeBuilder,
                               Consumer<Item.Properties> additionalProperties)
            {
                this.entityHolder = ENTITY_TYPES.register(name, key -> typeBuilder.apply(BioEntityType.BioTypeBuilder.of(entityClass, factory, category)).build(key.toString()));
				if (Mob.class.isAssignableFrom(entityClass))
				{
					Supplier<EntityType<? extends Mob>> mobTypeSupplier =
							(Supplier<EntityType<? extends Mob>>) (Supplier<?>) entityHolder;
					this.eggHolder = Registration.ItemReg.register(
							"spawning_egg_" + name,
							properties -> new BioSpawnEgg(
									mobTypeSupplier,
									((BioEntityType<T>)entityHolder.get()).getBackgroundSpawnEggColor(),
									((BioEntityType<T>)entityHolder.get()).getHighlightSpawnEggColor(),
									properties),
							additionalProperties);
					this.sounds = new EntitySoundEntry(name);
				}
				else
				{
					this.eggHolder = null;
					this.sounds = null;
				}
            }

            public DeferredHolder<EntityType<?>, EntityType<T>> getEntityHolder()
            {
                return this.entityHolder;
            }

            @Nullable
            public DeferredHolder<Item, SpawnEggItem> getEggHolder()
            {
                return this.eggHolder;
            }

	        public EntitySoundEntry getSounds()
	        {
		        return this.sounds;
	        }
        }

	    public static class EntitySoundEntry
	    {
		    private final DeferredHolder<SoundEvent, SoundEvent> DEATH;
		    private final DeferredHolder<SoundEvent, SoundEvent> IDLE;
		    private final DeferredHolder<SoundEvent, SoundEvent> HURT;
		    private final String name;

		    public EntitySoundEntry(String name)
		    {
			    this.DEATH = SoundReg.variable(name + "_death");
			    this.IDLE = SoundReg.variable(name + "_idle");
			    this.HURT = SoundReg.variable(name + "_hurt");
			    this.name = name;
		    }

		    public DeferredHolder<SoundEvent, SoundEvent> getDeathSound()
		    {
			    return this.DEATH;
		    }

		    public DeferredHolder<SoundEvent, SoundEvent> getHurtSound()
		    {
			    return this.HURT;
		    }

		    public DeferredHolder<SoundEvent, SoundEvent> getIdleSound()
		    {
			    return this.IDLE;
		    }

		    public String getName()
		    {
			    return this.name;
		    }
	    }

        public static void init(IEventBus bus)
        {
            ENTITY_TYPES.register(bus);
        }
    }

    public static class BlockReg
    {
        public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Database.MOD_ID);

        private static final Consumer<BlockBehaviour.Properties> baseProps = props -> props.
                mapColor(MapColor.PODZOL).
                strength(2, 2).
                sound(SoundReg.BLOCK_SOUNDS).
                instrument(NoteBlockInstrument.BIT);

        public static final DeferredBlock<BioBaseBlock> FLESH = register("flesh", BioBaseBlock :: new,
                properties -> properties.
                        mapColor(MapColor.COLOR_PURPLE).
                        strength(3, 3).
                        isValidSpawn((state, level, pos, value) -> false).
                        sound(SoundReg.BLOCK_SOUNDS),
                ItemReg.baseProps);

        public static final DeferredBlock<LureCampfireBlock> LURE_CAMPFIRE = register("lure_campfire", LureCampfireBlock :: new,
                properties -> properties.
                        mapColor(MapColor.PODZOL).
                        instrument(NoteBlockInstrument.BASS).
                        strength(2, 2).
                        sound(SoundType.WOOD).
                        lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0).
                        noOcclusion().
                        ignitedByLava(),
                ItemReg.baseProps);

        public static final DeferredBlock<NorphSourceBlock> NORPH_SOURCE = register("norph_source", NorphSourceBlock:: new,
                properties -> baseProps.
                        andThen(props -> props.
                        noOcclusion().
                        randomTicks().
                        isValidSpawn((state, level, pos, value) -> false)).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<NorphBlock> NORPH = register("norph", NorphBlock :: new,
                properties -> baseProps.
                        andThen(props -> props.
                        strength(0.3f).
                        isValidSpawn((state, level, pos, value) -> false)).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<NorphStairs> NORPH_STAIRS = register("norph_stairs", properties -> new NorphStairs(NORPH.get().defaultBlockState(), properties),
                properties -> baseProps.
                        andThen(props -> props.
                        strength(0.3f).
                        noOcclusion().
                        isValidSpawn((state, level, pos, value) -> false)).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<NorphOverlay> NORPH_OVERLAY = register("norph_overlay", NorphOverlay :: new,
                properties -> baseProps.
                        andThen(props -> props.
                        strength(0.3f).
                        noOcclusion().
                        noCollission().
                        isValidSpawn((state, level, pos, value) -> false)).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioFluidStorageBlock> FLUID_STORAGE = register("fluid_storage", BioFluidStorageBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

		public static final DeferredBlock<BioFluidTransmitterBlock> FLUID_TRANSMITTER = register("fluid_transmitter", BioFluidTransmitterBlock :: new,
				properties -> baseProps.
						andThen(BlockBehaviour.Properties :: noOcclusion).
						accept(properties),
				TransmitterBlockItem :: new,
				ItemReg.baseProps,
				true);

		public static final DeferredBlock<BioBallisticLauncherBlock> BALLISTIC_LAUNCHER = register("ballistic_launcher",
				BioBallisticLauncherBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
						pushReaction(PushReaction.BLOCK).
						noOcclusion()).
						accept(properties),
				BallisticLauncherBlockItem :: new,
				ItemReg.baseProps,
				true);

		public static final DeferredBlock<BioBallisticReceiverBlock> BALLISTIC_RECEIVER = register("ballistic_receiver",
				BioBallisticReceiverBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
						pushReaction(PushReaction.BLOCK).
						noOcclusion()).
						accept(properties),
				BallisticReceiverBlockItem :: new,
				ItemReg.baseProps,
				true);

        public static final DeferredBlock<BioCrusherBlock> CRUSHER = register("crusher", BioCrusherBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

	    public static final DeferredBlock<BioSqueezerBlock> SQUEEZER = register("squeezer", BioSqueezerBlock :: new,
			    properties -> baseProps.
					    andThen(BlockBehaviour.Properties :: noOcclusion).
					    accept(properties),
			    ItemReg.baseProps);

        public static final DeferredBlock<BioStomachBlock> STOMACH = register("stomach", BioStomachBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioCatcherBlock> CATCHER = register("catcher", BioCatcherBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioForgeBlock> FORGE = register("forge", BioForgeBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<MultiblockFluidStorageBlock> MULTIBLOCK_FLUID_STORAGE = register("multiblock_fluid_storage", MultiblockFluidStorageBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps.andThen(properties -> properties.
                        rarity(RarityExtension.BIO_RARE.getValue())));

        public static final DeferredBlock<MultiblockChamberBlock> MULTIBLOCK_CHAMBER = register("multiblock_chamber", MultiblockChamberBlock :: new,
                properties -> baseProps.
                        andThen(props -> props.
		                        noOcclusion().
		                        dynamicShape()).
                        accept(properties),
                MultiblockChamberBlockItem :: new,
                ItemReg.baseProps.andThen(props -> props.
                        rarity(RarityExtension.BIO_RARE.getValue())),
                false);

		public static final DeferredBlock<MultiblockChrysalisBlock> MULTIBLOCK_CHRYSALIS = register("multiblock_chrysalis",
				MultiblockChrysalisBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
								noOcclusion().
								dynamicShape()).
						accept(properties),
				MultiblockChrysalisBlockItem :: new,
				ItemReg.baseProps.andThen(props -> props.rarity(RarityExtension.BIO_RARE.getValue())),
				false);

		public static final DeferredBlock<MultiblockTurretBlock> MULTIBLOCK_TURRET = register("multiblock_turret", MultiblockTurretBlock :: new,
			    properties -> baseProps.
					    andThen(props -> props.
					            noOcclusion().
					            dynamicShape()).
					    accept(properties),
			    MultiblockTurretBlockItem :: new,
			    ItemReg.baseProps.andThen(props -> props.
					    rarity(RarityExtension.BIO_RARE.getValue())),
			    false);

        public static final DeferredBlock<MultiblockMorpherBlock> MULTIBLOCK_MORPHER = register("multiblock_morpher", MultiblockMorpherBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
				MultiblockMorpherBlockItem :: new,
                ItemReg.baseProps.andThen(props -> props.
                        rarity(RarityExtension.BIO_RARE.getValue())),
		        true);

        public static final DeferredBlock<BioBaseBlock> PROP_0 = register("prop_0",
                properties -> new BioBaseBlock(properties)
                {
                    private static final VoxelShape SHAPE = Block.box(0,0,0, 16, 8, 16);

                    @Override
                    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
                    {
                        return SHAPE;
                    }
                },
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> PROP_1 = register("prop_1",
                properties -> new BioBaseBlock(properties)
                {
                    private static final VoxelShape SHAPE = Block.box(0,0,0, 16, 8, 16);

                    @Override
                    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
                    {
                        return SHAPE;
                    }
                },
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> PROP_2 = register("prop_2",
                properties -> new BioBaseBlock(properties)
                {
                    private static final VoxelShape SHAPE = Block.box(0,0,0, 16, 8, 16);

                    @Override
                    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
                    {
                        return SHAPE;
                    }
                },
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<GlowMossBlock> GLOW_MOSS = register("glow_moss",
                GlowMossBlock :: new,
                properties -> baseProps.
                        andThen(props -> props.
                        noOcclusion().
                        noCollission().
                        replaceable().
                        lightLevel(GlowLichenBlock.emission(7))).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<VineBlock> MOSS = register("moss",
                properties -> new VineBlock(properties)
                {
					@Override
					public String getDescriptionId()
					{
						if (this.descriptionId == null)
							this.descriptionId = Database.blockDescriptionKey(this);
						return this.descriptionId;
					}

                    @Override
                    protected void randomTick(BlockState state,
                                              ServerLevel level,
                                              BlockPos pos,
                                              RandomSource randomSource)
                    {
                    }
                },
                properties -> baseProps.
                    andThen(BlockBehaviour.Properties :: noOcclusion).
                    accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioHangingMossBlock> HANGING_MOSS = register("moss_hanging",
		        BioHangingMossBlock :: new,
                properties -> baseProps.
                        andThen(props -> props.
                        ignitedByLava().
                        noOcclusion().
                        noCollission().
                        pushReaction(PushReaction.DESTROY)).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> NORPHED_DIRT_0 = register("norphed_dirt_0",
                props -> new BioBaseBlock(props)
                {
	                @Override
	                public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate)
	                {
		                ItemStack itemStack = context.getItemInHand();
		                if (!itemStack.canPerformAction(itemAbility))
			                return null;

						if (itemAbility == BioHoeItem.BIO_HOE_TILL &&
								context.getLevel().getBlockState(context.getClickedPos().below()).isEmpty())
							return BlockReg.BIO_FARMLAND.get().defaultBlockState();
						else
							return null;
	                }
                },
                baseProps,
                ItemReg.baseProps);

        public static final DeferredBlock<StairBlock> NORPHED_DIRT_STAIR_0 = register("norphed_dirt_stair_0",
                properties -> new BioStairBlock(NORPHED_DIRT_0.get().
                        defaultBlockState(), properties),
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<SlabBlock> NORPHED_DIRT_SLAB_0 = register("norphed_dirt_slab_0",
                BioSlabBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> NORPHED_DIRT_1 = register("norphed_dirt_1",
                props ->  new BioBaseBlock(props)
                {
	                @Override
	                public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate)
	                {
		                ItemStack itemStack = context.getItemInHand();
		                if (!itemStack.canPerformAction(itemAbility))
			                return null;

		                if (itemAbility == BioHoeItem.BIO_HOE_TILL &&
				                context.getLevel().getBlockState(context.getClickedPos().below()).isEmpty())
			                return BlockReg.BIO_FARMLAND.get().defaultBlockState();
		                else
			                return null;
	                }
                },
                baseProps,
                ItemReg.baseProps);

        public static final DeferredBlock<StairBlock> NORPHED_DIRT_STAIR_1 = register("norphed_dirt_stair_1",
                properties -> new BioStairBlock(NORPHED_DIRT_1.get().
                        defaultBlockState(), properties),
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<SlabBlock> NORPHED_DIRT_SLAB_1 = register("norphed_dirt_slab_1",
                BioSlabBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        /*FIXME: нужно сменить название для блока. Сейчас это выглядит тупо...*/
        public static final DeferredBlock<BioBaseBlock> INNER = register("inner",
                BioBaseBlock :: new,
                baseProps,
                ItemReg.baseProps);

        /*FIXME: нужно сменить название для блока. Сейчас это выглядит тупо...*/

        public static final DeferredBlock<BioBaseBlock> ROOF_DIRT = register("roof_dirt",
                BioBaseBlock :: new,
                baseProps,
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> ROOF = register("roof",
                properties -> new BioBaseBlock(properties)
                {
                    @Override
                    protected void randomTick(BlockState state,
                                              ServerLevel level,
                                              BlockPos pos,
                                              RandomSource random)
                    {
                        if (!level.isAreaLoaded(pos, 3))
                            return;

                        if (!canBeGrass(state, level, pos))
                            level.setBlockAndUpdate(pos, ROOF_DIRT.get().defaultBlockState());
                        else
                        {
                            BlockState defState = this.getInitDefaultState();

                            for (int q = 0; q < 4; q++)
                            {
                                BlockPos targetPos = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
                                if (level.getBlockState(targetPos).is(ROOF_DIRT.get()) && canBeGrass(defState, level, targetPos))
                                    level.setBlockAndUpdate(targetPos, defState);
                            }
                        }
                    }

                    private boolean canBeGrass(BlockState state,
                                               LevelReader levelReader,
                                               BlockPos pos)
                    {
                        BlockPos targetPos = pos.above();
                        BlockState targetState = levelReader.getBlockState(targetPos);
                        boolean sturdy = targetState.isFaceSturdy(levelReader, pos, Direction.DOWN);
                        return LightEngine.getLightBlockInto(levelReader, state, pos, targetState, targetPos, Direction.UP, targetState.getLightBlock(levelReader, targetPos)) < 15 && !sturdy;
                    }
                },
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: randomTicks).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<StairBlock> ROOF_STAIRS = register("roof_stairs",
                properties -> new BioStairBlock(ROOF.get().defaultBlockState(), properties),
                properties -> baseProps.
                    andThen(BlockBehaviour.Properties :: noOcclusion).
                    accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<SlabBlock> ROOF_SLAB = register("roof_slab",
                BioSlabBlock :: new,
                properties -> baseProps.
                    andThen(BlockBehaviour.Properties :: noOcclusion).
                    accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> TRAMPLED_DIRT = register("trampled_dirt",
                BioBaseBlock :: new,
                baseProps,
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseBlock> HIVE_DECO = register("hive_deco",
                properties -> new BioBaseBlock(properties)
                {
                    @Override
                    public void animateTick(BlockState state,
                                            Level level,
                                            BlockPos pos,
                                            RandomSource random)
                    {
                        double centerX = pos.getX() + 0.5d;
                        double centerY = pos.getY() + 0.5d;
                        double centerZ = pos.getZ() + 0.5d;
                        int particleAmount = 4 + random.nextInt(5);

                        for (int q = 0; q < particleAmount; q++)
                        {
                            double initialAngle = random.nextDouble() * Math.PI * 2.0d;
                            double angularSpeed = 0.12d + random.nextDouble() * 0.15d;
                            double radialSpeed = 0.05d + random.nextDouble() * 0.0012d;

                            level.addParticle(
                                    ParticleReg.HIVE_DECO.get(),
                                    centerX,
                                    centerY,
                                    centerZ,
                                    initialAngle,
                                    angularSpeed,
                                    radialSpeed);
                        }

                        if (random.nextInt(75) == 0)
                            level.playLocalSound(
                                    pos.getX() + 0.5d,
                                    pos.getY() + 0.5d,
                                    pos.getZ() + 0.5d,
                                    SoundReg.BLOCK_HIVE.get(),
                                    SoundSource.BLOCKS,
                                    0.5f,
                                    random.nextFloat() * 0.4F + 0.8F,
                                    false);
                    }
                },
                baseProps,
                ItemReg.baseProps);

        public static final DeferredBlock<BioChestBlock> CHEST = register("chest",
                BioChestBlock :: new,
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

        public static final DeferredBlock<BioBaseEntityBlock<EggsDeco>> EGGS_DECO = register("eggs",
                properties -> new BioBaseEntityBlock<>(EggsDeco :: new, properties)
                {
                    private static final VoxelShape SHAPE = Shapes.or(
                            Shapes.box(0.375, 0.125, 0.75, 0.5625, 0.3125, 0.9375),
                            Shapes.box(0.0625, 0.125, 0.625, 0.25, 0.3125, 0.8125),
                            Shapes.box(0, 0, 0, 1, 0.0625, 1),
                            Shapes.box(0.0625, 0.0625, 0.0625, 0.9375, 0.125, 0.9375),
                            Shapes.box(0.25, 0.125, 0.5625, 0.4375, 0.3125, 0.75),
                            Shapes.box(0.25, 0.125, 0.3125, 0.4375, 0.3125, 0.5),
                            Shapes.box(0.0625, 0.125, 0.375, 0.25, 0.3125, 0.5625),
                            Shapes.box(0.4375, 0.125, 0.5625, 0.625, 0.3125, 0.75),
                            Shapes.box(0.625, 0.125, 0.375, 0.8125, 0.3125, 0.5625),
                            Shapes.box(0.4375, 0.125, 0.25, 0.625, 0.3125, 0.4375),
                            Shapes.box(0.4375, 0.125, 0.0625, 0.625, 0.3125, 0.25),
                            Shapes.box(0.75, 0.125, 0.5625, 0.9375, 0.3125, 0.75),
                            Shapes.box(0.625, 0.125, 0.75, 0.8125, 0.3125, 0.9375),
                            Shapes.box(0.6875, 0.125, 0.1875, 0.875, 0.3125, 0.375),
                            Shapes.box(0.125, 0.125, 0.125, 0.3125, 0.3125, 0.3125),
                            Shapes.box(0.625, 0.3125, 0.625, 0.8125, 0.5, 0.8125),
                            Shapes.box(0.4375, 0.3125, 0.6875, 0.625, 0.5, 0.875),
                            Shapes.box(0.1875, 0.3125, 0.625, 0.375, 0.5, 0.8125),
                            Shapes.box(0.125, 0.3125, 0.375, 0.3125, 0.5, 0.5625),
                            Shapes.box(0.3125, 0.3125, 0.1875, 0.5, 0.5, 0.375),
                            Shapes.box(0.625, 0.3125, 0.1875, 0.8125, 0.5, 0.375),
                            Shapes.box(0.3125, 0.3125, 0.4375, 0.5, 0.5, 0.625),
                            Shapes.box(0.5625, 0.3125, 0.4375, 0.75, 0.5, 0.625),
                            Shapes.box(0.5, 0.5, 0.625, 0.6875, 0.6875, 0.8125),
                            Shapes.box(0.25, 0.5, 0.5, 0.4375, 0.6875, 0.6875),
                            Shapes.box(0.25, 0.5, 0.25, 0.4375, 0.6875, 0.4375),
                            Shapes.box(0.4375, 0.5, 0.4375, 0.625, 0.6875, 0.625),
                            Shapes.box(0.5625, 0.5, 0.25, 0.75, 0.6875, 0.4375),
                            Shapes.box(0.5, 0.6875, 0.3125, 0.6875, 0.875, 0.5),
                            Shapes.box(0.3125, 0.6875, 0.375, 0.5, 0.875, 0.5625),
                            Shapes.box(0.4375, 0.6875, 0.5625, 0.625, 0.875, 0.75),
                            Shapes.box(0.125, 0.1875, 0.6875, 0.1875, 0.25, 0.75),
                            Shapes.box(0.125, 0.1875, 0.4375, 0.1875, 0.25, 0.5),
                            Shapes.box(0.1875, 0.1875, 0.1875, 0.25, 0.25, 0.25),
                            Shapes.box(0.5, 0.1875, 0.125, 0.5625, 0.25, 0.1875),
                            Shapes.box(0.75, 0.1875, 0.25, 0.8125, 0.25, 0.3125),
                            Shapes.box(0.6875, 0.1875, 0.4375, 0.75, 0.25, 0.5),
                            Shapes.box(0.8125, 0.1875, 0.625, 0.875, 0.25, 0.6875),
                            Shapes.box(0.6875, 0.1875, 0.8125, 0.75, 0.25, 0.875),
                            Shapes.box(0.4375, 0.1875, 0.8125, 0.5, 0.25, 0.875),
                            Shapes.box(0.25, 0.375, 0.6875, 0.3125, 0.4375, 0.75),
                            Shapes.box(0.5, 0.375, 0.75, 0.5625, 0.4375, 0.8125),
                            Shapes.box(0.6875, 0.375, 0.6875, 0.75, 0.4375, 0.75),
                            Shapes.box(0.625, 0.375, 0.5, 0.6875, 0.4375, 0.5625),
                            Shapes.box(0.6875, 0.375, 0.25, 0.75, 0.4375, 0.3125),
                            Shapes.box(0.375, 0.375, 0.25, 0.4375, 0.4375, 0.3125),
                            Shapes.box(0.1875, 0.375, 0.4375, 0.25, 0.4375, 0.5),
                            Shapes.box(0.3125, 0.5625, 0.5625, 0.375, 0.625, 0.625),
                            Shapes.box(0.3125, 0.5625, 0.3125, 0.375, 0.625, 0.375),
                            Shapes.box(0.625, 0.5625, 0.3125, 0.6875, 0.625, 0.375),
                            Shapes.box(0.5, 0.5625, 0.5, 0.5625, 0.625, 0.5625),
                            Shapes.box(0.5625, 0.5625, 0.6875, 0.625, 0.625, 0.75),
                            Shapes.box(0.5, 0.75, 0.625, 0.5625, 0.8125, 0.6875),
                            Shapes.box(0.375, 0.75, 0.4375, 0.4375, 0.8125, 0.5),
                            Shapes.box(0.5625, 0.75, 0.375, 0.625, 0.8125, 0.4375));



                    @Override
                    protected RenderShape getRenderShape(BlockState state)
                    {
                        return RenderShape.INVISIBLE;
                    }

                    @Override
                    protected VoxelShape getShape(BlockState state,
                                                           BlockGetter level,
                                                           BlockPos pos,
                                                           CollisionContext context)
                    {
                        return SHAPE;
                    }

                    @Override
                    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
                    {
                        builder.add(BlockStateProperties.WATERLOGGED);
                    }
                },
                properties -> baseProps.
                        andThen(BlockBehaviour.Properties :: noOcclusion).
                        accept(properties),
                ItemReg.baseProps);

		public static final DeferredBlock<BioFarmland> BIO_FARMLAND = register("norphed_farmland", BioFarmland :: new,
				properties -> baseProps.
						andThen(props -> props.
								randomTicks().
								sound(SoundType.GRAVEL).
								isViewBlocking((state, level, pos) -> true).
								isSuffocating((state, level, pos) -> true)).
						accept(properties),
				ItemReg.baseProps,
				false,
				false);

		public static final DeferredBlock<BioMeatMelonBlock> MEAT_MELON_BLOCK = register("meat_melon", BioMeatMelonBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
								strength(1.0f).
								sound(SoundType.WOOD).
								pushReaction(PushReaction.DESTROY).
								noOcclusion()).
						accept(properties),
				ItemReg.baseProps);

		public static final DeferredBlock<BioStemBlock> MEAT_MELON_STEM = register("meat_melon_stem", properties -> new BioStemBlock(
				MEAT_MELON_BLOCK.getKey(),
				ItemReg.MEAT_MELON_SEEDS.getKey(),
				properties),
				properties -> baseProps.
						andThen(props -> props.
								noOcclusion().
								noCollission().
								randomTicks().
								instabreak().
								sound(SoundType.HARD_CROP).
								pushReaction(PushReaction.DESTROY)).
						accept(properties),
				ItemReg.baseProps,
				false,
				false);

		public static final DeferredBlock<BioShitBlock> BIO_SHIT = register("shit", BioShitBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
								mapColor(MapColor.COLOR_ORANGE).
								sound(SoundType.MOSS_CARPET).
								pushReaction(PushReaction.DESTROY).
								noOcclusion().
								replaceable()).
						accept(properties),
				ItemReg.baseProps);

		public static final DeferredBlock<BioBushBlock> BIO_BUSH = register("bush", BioBushBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
								mapColor(MapColor.COLOR_BLACK).
								sound(SoundType.GRASS).
								replaceable().
								noCollission().
								instabreak().
								ignitedByLava().
								pushReaction(PushReaction.DESTROY)).
						accept(properties),
				ItemReg.baseProps);

		public static final DeferredBlock<BioBaseBlock> NORPHED_STONE = register("norphed_stone", BioBaseBlock :: new,
				properties -> baseProps.
						andThen(props -> props.
								requiresCorrectToolForDrops().
								pushReaction(PushReaction.NORMAL).
								mapColor(MapColor.COLOR_ORANGE)).
						accept(properties),
				ItemReg.baseProps);

        private static <B extends Block> DeferredBlock<B> register (String name, Function<BlockBehaviour.Properties, B> block, Consumer<BlockBehaviour.Properties> additionalProps, Consumer<Item.Properties> itemAddProps)
        {
            return register(name, block, additionalProps, itemAddProps, true);
        }

        private static <B extends Block> DeferredBlock<B> register (String name, Function<BlockBehaviour.Properties, B> block, Consumer<BlockBehaviour.Properties> additionalProps, Consumer<Item.Properties> itemAddProps, boolean addItemToCreative)
        {
            return register(name, block, additionalProps, itemAddProps, addItemToCreative, true);
        }

        private static <B extends Block> DeferredBlock<B> register (String name, Function<BlockBehaviour.Properties, B> block, Consumer<BlockBehaviour.Properties> additionalProps, Consumer<Item.Properties> itemAddProps, boolean addItemToCreative, boolean createBlockItem)
        {
            BlockBehaviour.Properties props = setId(name, props(additionalProps));
            DeferredBlock<B> blockGetter = BLOCKS.register(name, ()-> block.apply(props));
            if (createBlockItem)
            {
                Item.Properties itemProps = ItemReg.setId(name, ItemReg.props(itemAddProps), true);
                ItemReg.ITEMS.register(name, () -> new BioBaseBlockItem(blockGetter.get(), itemProps, addItemToCreative));
            }
            return blockGetter;
        }

        private static <B extends Block, I extends BioBaseBlockItem> DeferredBlock<B> register (String name, Function<BlockBehaviour.Properties, B> block, Consumer<BlockBehaviour.Properties> additionalProps, BlockItemFactory<I> itemFactory, Consumer<Item.Properties> itemAddProps, boolean addItemToCreative)
        {
            return register(name, block, additionalProps, itemFactory, itemAddProps, addItemToCreative, true);
        }

        private static <B extends Block, I extends BioBaseBlockItem> DeferredBlock<B> register (String name, Function<BlockBehaviour.Properties, B> block, Consumer<BlockBehaviour.Properties> additionalProps, BlockItemFactory<I> itemFactory, Consumer<Item.Properties> itemAddProps, boolean addItemToCreative, boolean createBlockItem)
        {
            BlockBehaviour.Properties props = setId(name, props(additionalProps));
            DeferredBlock<B> blockGetter = BLOCKS.register(name, ()-> block.apply(props));
            if (createBlockItem)
            {
                Item.Properties itemProps = ItemReg.setId(name, ItemReg.props(itemAddProps), true);
                ItemReg.ITEMS.register(name, () -> itemFactory.create(blockGetter.get(), itemProps, addItemToCreative));
            }
            return blockGetter;
        }

		//FIXME: those method are not needed in 1.21.1. Should be removed. But it's still required in newest versions
	    @Deprecated(since = "1.21.1", forRemoval = true)
        private static BlockBehaviour.Properties setId(String id, BlockBehaviour.Properties props)
        {
            //ResourceKey<Block> resourceKey = ResourceKey.create(Registries.BLOCK, Database.rl(id));
            return props;//.setId(resourceKey).overrideDescription(resourceKey.location().withPrefix("block.").toLanguageKey().replace(':', '.').replace('/', '.'));
        }

        private static BlockBehaviour.Properties props (Consumer<BlockBehaviour.Properties> additionalProps)
        {
            return Util.make(BlockBehaviour.Properties.of(), additionalProps);
        }

        @FunctionalInterface
        private interface BlockItemFactory<ITEM extends BioBaseBlockItem>
        {
            ITEM create(Block block, Item.Properties itemProps, boolean addToCreative);
        }

        private static void init (final IEventBus bus)
        {
            BLOCKS.register(bus);
        }
    }

    public static class BETypeReg
    {
        public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(
                BuiltInRegistries.BLOCK_ENTITY_TYPE, Database.MOD_ID);

		public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioBallisticOrganBlockEntity>> BE_BALLISTIC_ORGAN = BLOCK_ENTITIES.register(
				"ballistic_organ",
				makeTypeMultipleBlocks(BioBallisticOrganBlockEntity :: new,
						FMLLoader.getDist().isClient() ? BallisticOrganRenderer :: new : null,
						null,
						null,
						List.of(BlockReg.BALLISTIC_LAUNCHER, BlockReg.BALLISTIC_RECEIVER)));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LureCampfireBE>> BE_LURE_CAMPFIRE = BLOCK_ENTITIES.register(
                "lure_campfire",
                makeType(LureCampfireBE :: new,
						FMLLoader.getDist().isClient() ? LureCampfireRenderer :: new : null,
                         BlockReg.LURE_CAMPFIRE));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioFluidStorage>> BE_FLUID_STORAGE = BLOCK_ENTITIES.register(
                "fluid_storage",
                makeType(BioFluidStorage :: new,
						FMLLoader.getDist().isClient() ? BioFluidStorageRenderer :: new : null,
                         BlockReg.FLUID_STORAGE));

		public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioFluidTransmitter>> BE_FLUID_TRANSMITTER = BLOCK_ENTITIES.register(
				"fluid_transmitter",
				makeType(BioFluidTransmitter :: new,
						FMLLoader.getDist().isClient() ? TransmitterRenderer :: new : null,
						BlockReg.FLUID_TRANSMITTER));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NorphSource>> BE_NORPH_SOURCE = BLOCK_ENTITIES.register(
                "norph_source",
                makeType(NorphSource :: new,
						FMLLoader.getDist().isClient() ? NorphSourceRenderer :: new : null,
                        BlockReg.NORPH_SOURCE));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioCrusher>> BE_CRUSHER = BLOCK_ENTITIES.register(
                "crusher",
                makeType(BioCrusher :: new,
						FMLLoader.getDist().isClient() ? BioCrusherRenderer :: new : null,
                        BlockReg.CRUSHER));

	    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioSqueezer>> BE_SQUEEZER = BLOCK_ENTITIES.register(
			    "squeezer",
			    makeType(BioSqueezer :: new,
						FMLLoader.getDist().isClient() ? BioSqueezerRenderer :: new : null,
					    BlockReg.SQUEEZER));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioStomach>> BE_STOMACH = BLOCK_ENTITIES.register(
                "stomach",
                makeType(BioStomach :: new,
						FMLLoader.getDist().isClient() ? BioStomachRenderer :: new : null,
                        BlockReg.STOMACH));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioCatcher>> BE_CATCHER = BLOCK_ENTITIES.register(
                "catcher",
                makeType(BioCatcher :: new,
						FMLLoader.getDist().isClient() ? BioCatcherRenderer :: new : null,
                        BlockReg.CATCHER));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioForge>> BE_FORGE = BLOCK_ENTITIES.register(
                "forge",
                makeType(BioForge :: new,
						FMLLoader.getDist().isClient() ? BioForgeRenderer :: new : null,
                        BlockReg.FORGE));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockFluidStorage>> BE_MULTIBLOCK_FLUID_STORAGE = BLOCK_ENTITIES.register(
                "multiblock_fluid_storage",
                makeType(MultiblockFluidStorage :: new,
						FMLLoader.getDist().isClient() ? MultiblockFluidStorageRenderer :: new : null,
                        BlockReg.MULTIBLOCK_FLUID_STORAGE));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockMorpher>> BE_MULTIBLOCK_MORPHER = BLOCK_ENTITIES.register(
                "multiblock_morpher",
                makeType(MultiblockMorpher :: new,
						FMLLoader.getDist().isClient() ? MultiblockMorpherRenderer :: new : null,
                        BlockReg.MULTIBLOCK_MORPHER));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockChamber>> BE_MULTIBLOCK_CHAMBER = BLOCK_ENTITIES.register(
                "multiblock_chamber",
                makeType(MultiblockChamber :: new,
						FMLLoader.getDist().isClient() ? MultiblockChamberRenderer :: new : null,
                        MenuTypeReg.CHAMBER,
						FMLLoader.getDist().isClient() ? ChamberScreen :: new : null,
                        BlockReg.MULTIBLOCK_CHAMBER));

		public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockChrysalis>> BE_MULTIBLOCK_CHRYSALIS = BLOCK_ENTITIES.register(
				"multiblock_chrysalis",
				makeType(MultiblockChrysalis :: new,
						FMLLoader.getDist().isClient() ? MultiblockChrysalisRenderer :: new : null,
						MenuTypeReg.CHRYSALIS,
						FMLLoader.getDist().isClient() ? ChrysalisScreen :: new : null,
						BlockReg.MULTIBLOCK_CHRYSALIS));

	    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockTurret>> BE_MULTIBLOCK_TURRET = BLOCK_ENTITIES.register(
			    "multiblock_turret",
			    makeType(MultiblockTurret :: new,
						FMLLoader.getDist().isClient() ? MultiblockTurretRenderer :: new : null,
					    MenuTypeReg.TURRET,
						FMLLoader.getDist().isClient() ? TurretScreen :: new : null,
					    BlockReg.MULTIBLOCK_TURRET));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EggsDeco>> BE_EGGS_DECO = BLOCK_ENTITIES.register(
                "eggs_deco",
                makeType(EggsDeco :: new,
						FMLLoader.getDist().isClient() ? EggsDecoRenderer :: new : null,
                        BlockReg.EGGS_DECO));

        public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioChest>> BE_CHEST = BLOCK_ENTITIES.register(
                "chest",
                makeType(BioChest :: new,
						FMLLoader.getDist().isClient() ? BioChestRenderer :: new : null,
                        MenuTypeReg.CHEST,
						FMLLoader.getDist().isClient() ? ChestScreen :: new : null,
                        BlockReg.CHEST));

        public static <T extends BlockEntity,  C extends BioContainerMenu, S extends BioContainerScreen<C>> Supplier<BlockEntityType<T>> makeType(BlockEntityType.BlockEntitySupplier<T> create,
                                                                                                                                                           BlockEntityRendererProvider<T> provider,
                                                                                                                                                           MenuTypeReg.ArgContainer<T, C> menuProvider,
                                                                                                                                                           MenuScreens.ScreenConstructor<C, S> screenConstructor,
                                                                                                                                                           Supplier<? extends Block> valid)
        {
            return makeTypeMultipleBlocks(create, provider, menuProvider, screenConstructor, ImmutableSet.of(valid));
        }
        public static <T extends BlockEntity> Supplier<BlockEntityType<T>> makeType(BlockEntityType.BlockEntitySupplier<T> create,
                                                                                             BlockEntityRendererProvider<T> provider,
                                                                                             Supplier<? extends Block> valid)
        {
            return makeTypeMultipleBlocks(create, provider, null, null, ImmutableSet.of(valid));
        }

        public static <T extends BlockEntity> Supplier<BlockEntityType<T>> makeType(BlockEntityType.BlockEntitySupplier<T> create, Supplier<? extends Block> valid)
        {
            return makeTypeMultipleBlocks(create, null, null, null, ImmutableSet.of(valid));
        }

        public static <T extends BlockEntity, C extends BioContainerMenu, S extends BioContainerScreen<C>> Supplier<BlockEntityType<T>> makeTypeMultipleBlocks(
                BlockEntityType.BlockEntitySupplier<T> create,
                BlockEntityRendererProvider<T> rendererProvider,
                MenuTypeReg.ArgContainer<T, C> menuProvider,
                MenuScreens.ScreenConstructor<C, S> screenConstructor,
                Collection<? extends Supplier<? extends Block>> valid
        )
        {
            if (!FMLLoader.getDist().isClient())
                return () -> new BioBlockEntityType<>(create, null, menuProvider, null,
                        valid.stream().map(Supplier::get).collect(Collectors.toUnmodifiableSet()));
            return () -> new BioBlockEntityType<>(
                    create, rendererProvider, menuProvider, screenConstructor, valid.stream().map(Supplier :: get).collect(Collectors.toUnmodifiableSet()));
        }

        public static class BioBlockEntityType<T extends BlockEntity, C extends BioContainerMenu, S extends BioContainerScreen<C>> extends BlockEntityType<T>
        {

            private final BlockEntityRendererProvider<T> renderer;
            private final MenuTypeReg.ArgContainer<T, C> menuProvider;
            private final MenuScreens.ScreenConstructor<C, S> screenConstructor;

            /*public BioBlockEntityType(BlockEntitySupplier<? extends T> factory, BlockEntityRendererProvider<T> provider, MenuTypeReg.ArgContainer<T, C> menuProvider, MenuScreens.ScreenConstructor<C, S> screenConstructor, Set<Block> validBlocks)
            {
                this(factory, provider, menuProvider, screenConstructor, validBlocks, false);
            }
			*/
            public BioBlockEntityType(BlockEntitySupplier<? extends T> factory, BlockEntityRendererProvider<T> provider, MenuTypeReg.ArgContainer<T, C> menuProvider, MenuScreens.ScreenConstructor<C, S> screenConstructor, Set<Block> validBlocks)
            {
                super(factory, validBlocks, null);
                this.renderer = provider;
                this.menuProvider = menuProvider;
                this.screenConstructor = screenConstructor;
            }

            public BlockEntityRendererProvider<T> getRenderer()
            {
                return renderer;
            }

            public MenuTypeReg.ArgContainer<T, C> getMenuProvider()
            {
                return menuProvider;
            }

            public MenuScreens.ScreenConstructor<C, S> getScreenConstructor()
            {
                return screenConstructor;
            }
        }

        public static void init (final IEventBus modEventBus)
        {
            BLOCK_ENTITIES.register(modEventBus);
        }
    }

	public static class ArmorMaterialReg
	{
		public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(BuiltInRegistries.ARMOR_MATERIAL, Database.MOD_ID);
		
		public static final DeferredHolder<ArmorMaterial, ArmorMaterial> LIFELESS = register("lifeless",
				Util.make(new EnumMap<>(ArmorItem.Type.class), map ->
						{
							map.put(ArmorItem.Type.BOOTS, 1);
							map.put(ArmorItem.Type.LEGGINGS, 2);
							map.put(ArmorItem.Type.CHESTPLATE, 3);
							map.put(ArmorItem.Type.HELMET, 1);
							map.put(ArmorItem.Type.BODY, 3);
						}),
				SoundEvents.ARMOR_EQUIP_LEATHER,
				() -> Ingredient.of(ItemReg.FLESH_PIECE.get()),
				0,
				0,
				0);
		
		private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(
				String name,
				Map<ArmorItem.Type, Integer> map,
				Holder<SoundEvent> sound,
				Supplier<Ingredient> repairIngredient,
				int enchantmentValue,
				float toughness,
				float knockbackResistance)
		{
			return register(name,
							map,
							sound,
							repairIngredient,
							List.of(new ArmorMaterial.Layer(Database.rl(name))),
							enchantmentValue,
							toughness,
							knockbackResistance);
		}
		
		private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(
				String name,
				Map<ArmorItem.Type, Integer> map,
				Holder<SoundEvent> sound,
				Supplier<Ingredient> repairIngredient,
				List<ArmorMaterial.Layer> layers,
				int enchantmentValue,
				float toughness,
				float knockbackResistance)
		{
			return MATERIALS.register(name, () ->
					new ArmorMaterial(map,
							enchantmentValue,
							sound,
							repairIngredient,
							layers,
							toughness,
							knockbackResistance));
		}
		
		private static void init (final IEventBus bus)
		{
			MATERIALS.register(bus);
		}
	}
	
    public static class ItemReg
    {
        public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Database.MOD_ID);

        private static final Consumer<Item.Properties> baseProps = props -> props.rarity(RarityExtension.BIO_COMMON.getValue());

        public static final DeferredItem<BioIconItem> CREATIVE_TAB_ICON = registerIcon("creative_tab_icon");
        public static final DeferredItem<BioBaseItem> QUEENS_BRAIN = register("queens_brain", BioBaseItem :: new, properties -> properties.rarity(RarityExtension.BIO_RARE.getValue()));
        public static final DeferredItem<BioBaseItem> ANTENNAS = register("antennas", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	    public static final DeferredItem<BioBaseItem> GUARD_ARMOR_PIECE = register("guard_armor_piece", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	    public static final DeferredItem<BioBaseItem> INFESTOR_STING = register("infestor_sting", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	    public static final DeferredItem<BioBaseItem> SWARMLING_HEAD = register("swarmling_head", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	    public static final DeferredItem<BioBaseItem> ZIRIS_WING = register("ziris_wing", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
		public static final DeferredItem<SquadCommanderItem> SQUAD_COMMANDER = register("squad_commander", SquadCommanderItem :: new,
				properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
		public static final DeferredItem<WrenchItem> WRENCH = register("wrench", WrenchItem :: new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
		public static final DeferredItem<ReceptorFilterItem> RECEPTOR_FILTER = register("receptor_filter", ReceptorFilterItem :: new,
				properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
        public static final DeferredItem<BioBaseItem> FLESH_PIECE = register("flesh_piece", BioBaseItem ::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	    public static final DeferredItem<FluidCapsuleItem> FLUID_CAPSULE = register("fluid_capsule", FluidCapsuleItem :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
        public static final DeferredItem<BioBook> BOOK = register("book", BioBook :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
        public static final DeferredItem<Item> FORGE_UPGRADE = register("forge_upgrade", BioBaseItem :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_RARE.getValue()));
		public static final DeferredItem<GeneInjector> INJECTOR = register("injector", GeneInjector :: new, properties -> properties.stacksTo(1).durability(100).attributes(ItemAttributeModifiers.builder().
						add(
								Attributes.ATTACK_DAMAGE,
								new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 3, AttributeModifier.Operation.ADD_VALUE),
								EquipmentSlotGroup.MAINHAND
						).
						add(
								Attributes.ATTACK_SPEED,
								new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.4d, AttributeModifier.Operation.ADD_VALUE),
								EquipmentSlotGroup.MAINHAND
						).
						build()).
						rarity(RarityExtension.BIO_COMMON.getValue()));

		public static final DeferredItem<BioBaseBlockItem> MEAT_MELON_SEEDS = register("meat_melon_seeds", props -> new BioBaseBlockItem(BlockReg.MEAT_MELON_STEM.get(), props)
				{
					@Override
					public String getDescriptionId()
					{
						return this.getOrCreateDescriptionId();
					}

					@Override
					protected String getOrCreateDescriptionId()
					{
						if (this.descriptionId == null)
							this.descriptionId = Database.itemDescriptionKey(this);
						return this.descriptionId;
					}
				},
				properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));

		public static final DeferredItem<BioHoeItem> FLESH_HOE = register("flesh_hoe", properties -> new BioHoeItem(BioTiers.FLESH, properties),
				properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).
						attributes(HoeItem.createAttributes(BioTiers.FLESH, 0, -3)));

		public static final DeferredHolder<Item, BioArmorItem> LIFELESS_HELMET = register("lifeless_helmet",
				properties ->
						new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.HELMET, properties),
				properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));
	    
	    public static final DeferredHolder<Item, BioArmorItem> LIFELESS_CHESTPLATE = register("lifeless_chestplate",
			    properties ->
					    new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.CHESTPLATE, properties),
			    properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));
	    
	    public static final DeferredHolder<Item, BioArmorItem> LIFELESS_LEGGINGS = register("lifeless_leggings",
			    properties ->
					    new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.LEGGINGS, properties),
			    properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));
	    
	    public static final DeferredHolder<Item, BioArmorItem> LIFELESS_BOOTS = register("lifeless_boots",
			    properties ->
					    new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.BOOTS, properties),
			    properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));
		
        private static DeferredItem<BioIconItem> registerIcon(String name)
        {
            Item.Properties props = setId(name, new Item.Properties().stacksTo(1), false);
            return ITEMS.register(name, ()-> new BioIconItem(props));
        }

        private static <I extends Item> DeferredItem<I> register(String name, Function<Item.Properties, I> item, Consumer<Item.Properties> additionalProps)
        {
            Item.Properties props = setId(name, props(additionalProps), false);
            return ITEMS.register(name, ()-> item.apply(props));
        }

		//FIXME: this method is missed in 1.21.1 mc version, but present in newest. Remove here
        @Deprecated(since = "1.21.1")
		private static Item.Properties setId(String id, Item.Properties props, boolean blockItem)
        {
            //ResourceKey<Item> resourceKey = ResourceKey.create(Registries.ITEM, Database.rl(id));
            return props;//.setId(resourceKey).overrideDescription(resourceKey.location().withPrefix(blockItem ? "block." : "item." ).toLanguageKey().replace(':', '.').replace('/', '.'));
        }

        private static Item.Properties props (Consumer<Item.Properties> additionalProps)
        {
            return Util.make(new Item.Properties(), additionalProps);
        }

        private static void init (final IEventBus bus)
        {
            ITEMS.register(bus);
        }
    }

    public static class FluidReg
    {
        public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Database.MOD_ID);
        public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Database.MOD_ID);

        public static final FluidEntry BIOMASS = FluidEntry.make("biomass",
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.biomassColor()
                        : BioFluidType.ColorParams.constantColor(new Vector4f(112, 15, 37, 255)),
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
                props -> props.slopeFindDistance(2).
                        levelDecreasePerBlock(2).
                        explosionResistance(100),
                typeProps -> typeProps.
                        lightLevel(0).
                        density(3000).
                        viscosity(6000).
                        rarity(RarityExtension.BIO_COMMON.getValue()).
                        canSwim(true).
                        canExtinguish(true).
                        canHydrate(false).
                        fallDistanceModifier(0f));

        public static final FluidEntry ACID = FluidEntry.make("acid",
                BioFluidType.ColorParams.constantColor(new Vector4f(230, 255, 200, 255)),
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
                props -> props.slopeFindDistance(3).
                        levelDecreasePerBlock(1).
                        explosionResistance(100),
                typeProps -> typeProps.
                        lightLevel(0).
                        density(1500).
                        viscosity(1500).
                        rarity(RarityExtension.BIO_COMMON.getValue()).
                        canHydrate(true).
                        canExtinguish(true).
                        canHydrate(false).
                        fallDistanceModifier(0f));

        public static final FluidEntry ADRENALINE = FluidEntry.make("adrenaline",
                BioFluidType.ColorParams.constantColor(new Vector4f(173, 216, 230, 255)),
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
                FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
                props -> props.slopeFindDistance(4).
                        levelDecreasePerBlock(1).
                        explosionResistance(100),
                typeProps -> typeProps.
                        lightLevel(0).
                        density(1000).
                        viscosity(1000).
                        rarity(RarityExtension.BIO_RARE.getValue()).
                        canHydrate(true).
                        canExtinguish(true).
                        canHydrate(false).
                        fallDistanceModifier(0f));

        public record FluidEntry(DeferredHolder<Fluid, BioBaseFluid> still,
                                  DeferredHolder<Fluid, BioBaseFluid> flowing,
                                  DeferredBlock<LiquidBlock> block,
                                  DeferredItem<BucketItem> bucket,
                                  DeferredHolder<FluidType, BioFluidType> type,
                                  List<Property<?>> properties)
        {
            private static FluidEntry make(String name, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
            {
                return make(name, new BioFluidType.ColorParams(new Vector4f(0,0,0,0), new Vector4f(0,0,0,0), 1, (vector4f, vector4f2, integer) -> 0xffffffff), fogColor, fogOptions, props);
            }

            private static FluidEntry make(String name, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
            {
                return make(name, 0, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props);
            }

            private static FluidEntry make(String name, int burnTime, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
            {
                return make(name, burnTime, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props);
            }

            private static FluidEntry make(String name, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
            {
                return make(name, 0, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props);
            }

            private static FluidEntry make(
		            String name, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props, Consumer<FluidType.Properties> buildAttributes
            )
            {
                return make(name, 0, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props, buildAttributes);
            }

            private static FluidEntry make(String name, int burnTime, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
            {
                return make(name, burnTime, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props, null);
            }

            private static FluidEntry make(
                    String name, int burnTime,
                    ResourceLocation stillTex,
                    ResourceLocation flowingTex,
                    ResourceLocation overlayTex,
                    BioFluidType.ColorParams colorParams,
                    BioFluidType.FogGetter fogColor,
                    BioFluidType.FogOptionsGetter fogOptions,
                    @Nullable Consumer<BaseFlowingFluid.Properties> props,
                    @Nullable Consumer<FluidType.Properties> buildAttributes
            )
            {
                return make(
                        name, burnTime, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, BioBaseFluid.BioFluidSource :: new, BioBaseFluid.BioFluidFlowing :: new, props, buildAttributes,
                        ImmutableList.of()
                );
            }

            private static FluidEntry make(
                    String name,
                    int burnTime,
                    ResourceLocation stillTex,
                    ResourceLocation flowingTex,
                    ResourceLocation overlayTex,
                    BioFluidType.ColorParams colorParams,
                    BioFluidType.FogGetter fogColor,
                    BioFluidType.FogOptionsGetter fogOptions,
                    Function<BaseFlowingFluid.Properties, ? extends BioBaseFluid> makeStill,
                    Function<BaseFlowingFluid.Properties, ? extends BioBaseFluid> makeFlowing,
                    @Nullable Consumer<BaseFlowingFluid.Properties> props,
                    @Nullable Consumer<FluidType.Properties> buildAttributes,
                    List<Property<?>> properties)
            {
                FluidType.Properties builder = FluidType.Properties.create().
                        sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).
                        sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY).
                        descriptionId(Database.rl("fluid_type" + "." + name).toLanguageKey());
                if(buildAttributes != null)
                    buildAttributes.accept(builder);
                DeferredHolder<FluidType, BioFluidType> type = FLUID_TYPES.register(
                        name, () -> makeTypeWithTextures(builder, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions)
                );
                Mutable<FluidEntry> thisMutable = new MutableObject<>();
                BioBaseFluid.FluidPropsGetter fluidProps = BaseFlowingFluid.Properties :: new;
                DeferredHolder<Fluid, BioBaseFluid> still = FLUIDS.register(Database.FluidInfo.getStillLoc(name).getPath(), () -> BioBaseFluid.makeFluid(makeStill,
                        fluidProps.get(
                                        thisMutable.getValue().type(),
                                        thisMutable.getValue().still(),
                                        thisMutable.getValue().flowing()).
                                block(thisMutable.getValue().block()).
                                bucket(thisMutable.getValue().bucket()),
                        props));
                DeferredHolder<Fluid, BioBaseFluid> flowing = FLUIDS.register(Database.FluidInfo.getFlowLoc(name).getPath(), () -> BioBaseFluid.makeFluid(makeFlowing,
                        fluidProps.get(
                                        thisMutable.getValue().type(),
                                        thisMutable.getValue().still(),
                                        thisMutable.getValue().flowing()).
                                block(thisMutable.getValue().block()).
                                bucket(thisMutable.getValue().bucket()),
                        props));
                ResourceLocation blockId = Database.FluidInfo.getBlockLocation(name);
                DeferredBlock<LiquidBlock> block = BlockReg.BLOCKS.register(blockId.getPath(),
                        () -> new BioLiquidBlock(thisMutable.getValue().still().get(), BlockReg.setId(blockId.getPath(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).
                                noLootTable())));
                ResourceLocation bucketId = Database.FluidInfo.getBucketLocation(name);
                DeferredItem<BucketItem> bucket = ItemReg.ITEMS.register(bucketId.getPath(), () -> makeBucket(bucketId, still, builder, burnTime));
                FluidEntry entry = new FluidEntry(still, flowing, block, bucket, type, properties);
                thisMutable.setValue(entry);
                return entry;
            }

            private static BioFluidType makeTypeWithTextures(FluidType.Properties props, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions)
            {
                return new BioFluidType(stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props);
            }

            private static BucketItem makeBucket (ResourceLocation id, DeferredHolder<Fluid, BioBaseFluid> still, FluidType.Properties props, int burnTime)
            {
                return new BioBucketItem(still.get(), ItemReg.setId(id.getPath(), new Item.Properties().
                        stacksTo(1).
                        rarity(((FluidTypeRarityAccessor) (Object)props).getRarity()).
                        craftRemainder(Items.BUCKET),
                        false))
                {
	                @Override
                    public int getBurnTime(ItemStack itemStack,
                                           @Nullable RecipeType<?> recipeType)
                    {
                        return burnTime;
                    }
                };
            }
        }

        private static void init (final IEventBus bus)
        {
            FLUIDS.register(bus);
            FLUID_TYPES.register(bus);
        }
    }

    public static class MenuTypeReg
    {
        public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(BuiltInRegistries.MENU, Database.MOD_ID);

		public static final DeferredHolder<MenuType<?>, MenuType<SpleenMenu>> SPLEEN = MENU_TYPES.register(
				"spleen", () -> IMenuTypeExtension.create((id, inventory, data) -> new SpleenMenu(id, inventory, null)));

		public static final DeferredHolder<MenuType<?>, MenuType<ReceptorFilterMenu>> RECEPTOR_FILTER = MENU_TYPES.register(
				"receptor_filter", () -> IMenuTypeExtension.create(ReceptorFilterMenu :: fromNetwork));

        public static final ArgContainer<MultiblockChamber, ChamberMenu> CHAMBER = registerArg(
                "chamber",
                ChamberMenu :: makeServer,
                ChamberMenu :: makeClient);

	    public static final ArgContainer<MultiblockTurret, TurretMenu> TURRET = registerArg(
			    "turret",
			    TurretMenu :: makeServer,
			    TurretMenu :: makeClient);

	    public static final ArgContainer<MultiblockChrysalis, ChrysalisMenu> CHRYSALIS = registerArg(
			    "chrysalis",
			    ChrysalisMenu :: makeServer,
			    ChrysalisMenu :: makeClient);

        public static final ArgContainer<BioChest, ChestMenu> CHEST = registerArg(
                "chest",
                ChestMenu :: makeServer,
                ChestMenu :: makeClient);

		public static final ArgContainer<Player, OrganicArmorInventoryMenu> ORGANIC_ARMOR_INVENTORY = registerArg(
				"organic_armor_inventory",
				OrganicArmorInventoryMenu :: makeServer,
				OrganicArmorInventoryMenu :: makeClient);

        public static <T, C extends BioContainerMenu>
        ArgContainer<T, C> registerArg(
                String name, ArgContainerConstructor<T, C> container, ClientContainerConstructor<C> client
        )
        {
            DeferredHolder<MenuType<?>, MenuType<C>> typeRef = registerType(name, client);
            return new ArgContainer<>(typeRef, container);
        }

        private static <C extends BioContainerMenu>
        DeferredHolder<MenuType<?>, MenuType<C>> registerType(String name, ClientContainerConstructor<C> client)
        {
            return MENU_TYPES.register(
                    name, () -> {
                        Mutable<MenuType<C>> typeBox = new MutableObject<>();
                        MenuType<C> type = IMenuTypeExtension.create((id, inv, data) -> client.construct(typeBox.getValue(), id, inv, data.readBlockPos()));
                        typeBox.setValue(type);
                        return type;
                    }
            );
        }

        public static class ArgContainer<T, C extends BioContainerMenu>
        {
            private final DeferredHolder<MenuType<?>, MenuType<C>> type;
            private final ArgContainerConstructor<T, C> factory;

            private ArgContainer(DeferredHolder<MenuType<?>, MenuType<C>> type, ArgContainerConstructor<T, C> factory)
            {
                this.type = type;
                this.factory = factory;
            }

            public C create(int windowId, Inventory playerInv, T tile)
            {
                return factory.construct(getType(), windowId, playerInv, tile);
            }

            public MenuProvider provide(T arg)
            {
                return new MenuProvider()
                {
                    @Override
                    public Component getDisplayName()
                    {
                        return Component.empty();
                    }

                    @Override
                    public AbstractContainerMenu createMenu(
                            int containerId, Inventory inventory, Player player
                    )
                    {
                        return create(containerId, inventory, arg);
                    }
                };
            }

            public MenuType<C> getType()
            {
                return type.get();
            }
        }

        public interface ArgContainerConstructor<T, C extends BioContainerMenu>
        {
            C construct(MenuType<C> type, int windowId, Inventory inventoryPlayer, T te);
        }

        public interface ClientContainerConstructor<C extends BioContainerMenu>
        {
            C construct(MenuType<C> type, int windowId, Inventory inventoryPlayer, BlockPos pos);
        }

        private static void init (final IEventBus bus)
        {
            MENU_TYPES.register(bus);
        }
    }

	public static class DamageTypeReg
	{
		public static final ResourceKey<DamageType> ACID = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("acid"));
		public static final ResourceKey<DamageType> SPIKE_BARRAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("spike_barrage"));
		public static final ResourceKey<DamageType> TURRET_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("turret"));
		public static final ResourceKey<DamageType> IMPOSSIBLE_MUTATION = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("impossible_mutation"));
		public static final ResourceKey<DamageType> INFESTATION = ResourceKey.create(Registries.DAMAGE_TYPE, Database.rl("infestation"));
	}

	public static class EffectReg
	{
		public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, Database.MOD_ID);

		public static final DeferredHolder<MobEffect, AcidEffect> ACID = EFFECTS.register("acid", AcidEffect :: new);
		public static final DeferredHolder<MobEffect, InfestationEffect> INFESTATION = EFFECTS.register("infestation", InfestationEffect :: new);

		private static void init (final IEventBus bus)
		{
			EFFECTS.register(bus);
		}
	}

    public static class RecipeReg
    {
        public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, Database.MOD_ID);
        public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, Database.MOD_ID);

        public static final RecipeEntry<CrusherRecipe, CrusherRecipeInput> CRUSHER_RECIPE = new RecipeEntry<>("crusher", CrusherRecipe.CrusherRecipeSerializer :: new);
        public static final RecipeEntry<StomachRecipe, StomachRecipeInput> STOMACH_RECIPE = new RecipeEntry<>("stomach", StomachRecipe.StomachRecipeSerializer :: new);
        public static final RecipeEntry<ForgeRecipe, ForgeRecipeInput> FORGE_RECIPE = new RecipeEntry<>("forge", ForgeRecipe.ForgeRecipeSerializer :: new);
        public static final RecipeEntry<ChamberRecipe, ChamberRecipeInput> CHAMBER_RECIPE = new RecipeEntry<>("chamber", ChamberRecipe.ChamberRecipeSerializer :: new);
	    public static final RecipeEntry<SqueezerRecipe, SqueezerRecipeInput> SQUEEZER_RECIPE = new RecipeEntry<>("squeezer", SqueezerRecipe.SqueezerRecipeSerializer :: new);

		public static final RecipeEntry<LarvaMorphRecipe, LarvaMorphRecipeInput> LARVA_MORPH_RECIPE =
				new RecipeEntry<>("larva_morph", LarvaMorphRecipe.LarvaMorphRecipeSerializer :: new);

        public static class RecipeEntry<R extends Recipe<I>, I extends RecipeInput>
        {
            private final DeferredHolder<RecipeType<?>, RecipeType<R>> recipeType;
            private final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<R>> serializer;

            public RecipeEntry(String name, Supplier<RecipeSerializer<R>> serializer)
            {
                this.recipeType = RECIPE_TYPES.register(name, () -> new RecipeType<>()
                {
                    @Override
                    public String toString()
                    {
                        return Database.rl(name).toString();
                    }
                });
                this.serializer = RECIPE_SERIALIZERS.register(name, serializer);
            }

            public DeferredHolder<RecipeType<?>, RecipeType<R>> getRecipeType()
            {
                return this.recipeType;
            }

            public DeferredHolder<RecipeSerializer<?>, RecipeSerializer<R>> getSerializer()
            {
                return this.serializer;
            }
        }

        private static void init(IEventBus bus)
        {
            RECIPE_TYPES.register(bus);
            RECIPE_SERIALIZERS.register(bus);
        }
    }

    public static class IngredientReg
    {
        public static final DeferredRegister<IngredientType<?>> INGREDIENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, Database.MOD_ID);

        public static final DeferredHolder<IngredientType<?>, IngredientType<IngredientWithSize>> SIZED_INGREDIENT = INGREDIENT_TYPES.register(
                "sized_ingredient",
                () -> new IngredientType<>(IngredientWithSize.CODEC, IngredientWithSize.STREAM_CODEC));

        private static void init (IEventBus bus)
        {
            INGREDIENT_TYPES.register(bus);
        }
    }

    public static class CreativeTabReg
    {
        public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Database.MOD_ID);

        public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register("main", () ->
                CreativeModeTab.builder().
                icon(() -> new ItemStack(ItemReg.CREATIVE_TAB_ICON.get())).
                title(Component.literal(Database.MOD_NAME)).
                displayItems(CreativeTabReg:: fill).
                build());

        private static void fill(CreativeModeTab.ItemDisplayParameters itemDisplayParameters, CreativeModeTab.Output output)
        {
            for(DeferredHolder<Item, ? extends Item> holder : ItemReg.ITEMS.getEntries())
            {
                Item item = holder.value();

                if(item instanceof ItemInterfaces.IMustAddToCreativeTab i && i.addSelfToCreativeTab())
                    output.accept(item);
            }
        }

        private static void init (final IEventBus bus)
        {
            CREATIVE_MODE_TABS.register(bus);
        }
    }

    public static class BookDataReg
    {
        public static final ResourceKey<Registry<BookPageData>> PAGE_KEY = ResourceKey.createRegistryKey(Database.mineRl("book/page"));
        public static final ResourceKey<Registry<BookChapterData>> CHAPTER_KEY = ResourceKey.createRegistryKey(Database.mineRl("book/chapter"));

        private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
        {
            event.dataPackRegistry(PAGE_KEY, BookPageData.CODEC, BookPageData.CODEC, regBuilder -> makeRegistry(regBuilder, PAGE_KEY));
            event.dataPackRegistry(CHAPTER_KEY, BookChapterData.CODEC, BookChapterData.CODEC, regBuilder -> makeRegistry(regBuilder, CHAPTER_KEY));
        }

        public static void init (final IEventBus modEventBus)
        {
            modEventBus.addListener(BookDataReg :: registerDataPackRegister);
        }
    }

    public static class MultiblockReg
    {
        public static final ResourceKey<Registry<IMultiblockDefinition>> DEFINITION_KEY = ResourceKey.createRegistryKey(Database.mineRl("multiblock"));

        private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
        {
            event.dataPackRegistry(DEFINITION_KEY, IMultiblockDefinition.CODEC, IMultiblockDefinition.CODEC, regBuilder -> makeRegistry(regBuilder, DEFINITION_KEY));
        }

        public static void init(final IEventBus modEventBus)
        {
            modEventBus.addListener(MultiblockReg :: registerDataPackRegister);
        }
    }

	public static class SwarmControlReg
	{
		public static final ResourceKey<Registry<SwarmUnit>> UNIT_KEY = ResourceKey.createRegistryKey(Database.mineRl("swarm_unit"));
		public static final ResourceKey<Registry<SwarmControlLimit>> LIMIT_KEY = ResourceKey.createRegistryKey(Database.mineRl("swarm_control_limit"));

		private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
		{
			event.dataPackRegistry(UNIT_KEY, SwarmUnit.CODEC, SwarmUnit.CODEC);
			event.dataPackRegistry(LIMIT_KEY, SwarmControlLimit.CODEC);
		}

		private static void init(final IEventBus modEventBus)
		{
			modEventBus.addListener(SwarmControlReg :: registerDataPackRegistry);
		}
	}

    public static class SoundReg
    {
        public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Database.MOD_ID);

        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_DESTROY = variable("block_destroy");
        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_PLACE = variable("block_place");
        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_NORMAL = variable("block_step");
        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_TRAMPLED = variable("block_step_trampled");
        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_STEP_LEAF = variable("block_step_leaf");
	    public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_MORPH_COMPLETE = variable("block_morph_complete");

        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_CHEST_OPEN = variable("block_chest_open");
        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_CHEST_CLOSE = variable("block_chest_close");

        public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_HIVE = variable("block_hive_deco");

		public static final DeferredHolder<SoundEvent, SoundEvent> ADVANCEMENT = variable("advancement");
		public static final DeferredHolder<SoundEvent, SoundEvent> WINGS_FLYING = variable("wings_flying");
		public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_CAST = variable("wave_cast");
		public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_TRAVEL = variable("wave_travel");
		public static final DeferredHolder<SoundEvent, SoundEvent> HOOK_FLY = variable("hook_fly");
		public static final DeferredHolder<SoundEvent, SoundEvent> HOOK_GET_OVER_HERE = variable("hook_get_over_here");
		public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_START = variable("spike_start");

        public static final DeferredSoundType BLOCK_SOUNDS = new DeferredSoundType(1.0f, 1.0f, BLOCK_DESTROY, BLOCK_STEP_NORMAL, BLOCK_PLACE, () -> SoundEvents.GRAVEL_HIT, () -> SoundEvents.GRAVEL_FALL);

        private static DeferredHolder<SoundEvent, SoundEvent> variable(String name)
        {
            return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Database.rl(name)));
        }

        private static DeferredHolder<SoundEvent, SoundEvent> fixed(String name, float range)
        {
            return SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(Database.rl(name), range));
        }

        private static void init (final IEventBus bus)
        {
            SOUNDS.register(bus);
        }
    }

	public static class ParticleReg
	{
		public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, Database.MOD_ID);

		public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HIVE_DECO =
				TYPES.register("hive_deco", () -> new SimpleParticleType(false));

		private static void init(IEventBus bus)
		{
			TYPES.register(bus);
		}
	}

    public static class AIReg
    {
        public static final DeferredRegister<MemoryModuleType<?>> MEMORY_MODULES = DeferredRegister.create(BuiltInRegistries.MEMORY_MODULE_TYPE, Database.MOD_ID);
        public static final DeferredRegister<SensorType<?>> SENSOR_TYPES = DeferredRegister.create(BuiltInRegistries.SENSOR_TYPE, Database.MOD_ID);

        public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<UUID>> QUEEN_GUARD_QUEEN_UUID = register("queen_uuid", UUIDUtil.CODEC);
        public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> QUEEN_GUARD_PATROL_POS = register("patrol_pos", BlockPos.CODEC);
        public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> INFESTOR_HOME_POS = register("infestor_home_pos", BlockPos.CODEC);
        public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> INFESTOR_RETURN_POS = register("infestor_return_pos", BlockPos.CODEC);
        public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<LivingEntity>> INFESTOR_ALERT_TARGET = register("infestor_alert_target");

        public static final DeferredHolder<SensorType<?>, SensorType<SwarmHurtBySensor>> INFESTOR_SWARM_HURT_BY = SENSOR_TYPES.register(
                "infestor_swarm_hurt_by",
                () -> new SensorType<>(SwarmHurtBySensor :: new));

        private static <T> DeferredHolder<MemoryModuleType<?>, MemoryModuleType<T>> register(String name, Codec<T> codec)
        {
            return MEMORY_MODULES.register(name, () -> new MemoryModuleType<>(Optional.ofNullable(codec)));
        }

        private static <T> DeferredHolder<MemoryModuleType<?>, MemoryModuleType<T>> register(String name)
        {
            return MEMORY_MODULES.register(name, () -> new MemoryModuleType<>(Optional.empty()));
        }

        private static void init (final IEventBus bus)
        {
            MEMORY_MODULES.register(bus);
            SENSOR_TYPES.register(bus);
        }
    }

	public static class GenomeReg
	{
		public static final ResourceKey<Registry<IGeneEffectType<?>>> EFFECT_TYPE_KEY = ResourceKey.createRegistryKey(Database.rl("genome_effect_type"));
		public static final ResourceKey<Registry<GeneDefinition>> DEFINITION_KEY = ResourceKey.createRegistryKey(Database.mineRl("genome/effect"));
		public static final ResourceKey<Registry<GenomeTemplate>> GENOME_TEMPLATES_KEY = ResourceKey.createRegistryKey(Database.mineRl("genome/templates"));

		public static final DeferredRegister<IGeneEffectType<?>> EFFECT_TYPES = DeferredRegister.create(EFFECT_TYPE_KEY, Database.MOD_ID);
		public static Registry<IGeneEffectType<?>> EFFECT_TYPE_REGISTRY;

		public static final DeferredHolder<IGeneEffectType<?>, BalanceEffectType> BALANCE = EFFECT_TYPES.register("balance", BalanceEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, DamageEffectType> DAMAGE = EFFECT_TYPES.register("damage", DamageEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, JumpStrengthEffectType> JUMP_STRENGTH = EFFECT_TYPES.register("jump_strength", JumpStrengthEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, HealthEffectType> HEALTH = EFFECT_TYPES.register("health", HealthEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, ProtectionEffectType> PROTECTION = EFFECT_TYPES.register("protection", ProtectionEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, SpeedEffectType> SPEED = EFFECT_TYPES.register("speed", SpeedEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, SwimSpeedEffectType> SWIM_SPEED = EFFECT_TYPES.register("swim_speed", SwimSpeedEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, VampirismEffectType> VAMPIRISM = EFFECT_TYPES.register("vampirism", VampirismEffectType :: new);
		public static final DeferredHolder<IGeneEffectType<?>, WingsEffectType> WINGS = EFFECT_TYPES.register("wings", WingsEffectType :: new);
		
		private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
		{
			event.dataPackRegistry(DEFINITION_KEY, GeneDefinition.CODEC, GeneDefinition.CODEC, regBuilder -> makeRegistry(regBuilder, DEFINITION_KEY));
			event.dataPackRegistry(GENOME_TEMPLATES_KEY, GenomeTemplate.CODEC, GenomeTemplate.CODEC, regBuilder -> makeRegistry(regBuilder, GENOME_TEMPLATES_KEY));
		}

		public static void init(final IEventBus modEventBus)
		{
			EFFECT_TYPE_REGISTRY = EFFECT_TYPES.makeRegistry(builder -> makeRegistry(builder, EFFECT_TYPE_KEY));
			EFFECT_TYPES.register(modEventBus);
			modEventBus.addListener(GenomeReg :: registerDataPackRegister);
		}
	}

	public static class OrganicArmorReg
	{
		public static final ResourceKey<Registry<IOrganicArmorEffect>> EFFECT_KEY = ResourceKey.createRegistryKey(Database.rl("organic_armor_effect"));
		public static final ResourceKey<Registry<OrganicArmorType>> TYPE_KEY = ResourceKey.createRegistryKey(Database.mineRl("organic_armor/type"));
		public static final ResourceKey<Registry<OrganicArmorFluidEffect>> EFFECT_DATA_KEY = ResourceKey.createRegistryKey(Database.mineRl("organic_armor/effect"));

		public static final DeferredRegister<IOrganicArmorEffect> EFFECTS = DeferredRegister.create(EFFECT_KEY, Database.MOD_ID);
		public static Registry<IOrganicArmorEffect> EFFECT_REGISTRY;

		public static final DeferredHolder<IOrganicArmorEffect, AcidOrganicArmorEffect> ACID = EFFECTS.register("acid", AcidOrganicArmorEffect :: new);
		public static final DeferredHolder<IOrganicArmorEffect, AdrenalineOrganicArmorEffect> ADRENALINE = EFFECTS.register("adrenaline", AdrenalineOrganicArmorEffect :: new);
		public static final DeferredHolder<IOrganicArmorEffect, BiomassOrganicArmorEffect> BIOMASS = EFFECTS.register("biomass", BiomassOrganicArmorEffect :: new);

		private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
		{
			event.dataPackRegistry(TYPE_KEY, OrganicArmorType.CODEC, OrganicArmorType.CODEC, regBuilder -> makeRegistry(regBuilder, TYPE_KEY));
			event.dataPackRegistry(EFFECT_DATA_KEY, OrganicArmorFluidEffect.CODEC, OrganicArmorFluidEffect.CODEC, regBuilder -> makeRegistry(regBuilder, EFFECT_DATA_KEY));
		}

		public static void init(final IEventBus modEventBus)
		{
			EFFECT_REGISTRY = EFFECTS.makeRegistry(builder -> makeRegistry(builder, EFFECT_KEY));
			EFFECTS.register(modEventBus);
			modEventBus.addListener(OrganicArmorReg :: registerDataPackRegister);
		}
	}

	public static class AbilityReg
	{
		public static final ResourceKey<Registry<IAbilityType<?>>> TYPE_KEY = ResourceKey.createRegistryKey(Database.rl("ability_type"));
		public static final ResourceKey<Registry<IAbility>> ABILITY_KEY = ResourceKey.createRegistryKey(Database.rl("ability"));
		public static final ResourceKey<Registry<EntityAbilityDefinition>> ENTITY_ABILITY_KEY = ResourceKey.createRegistryKey(Database.mineRl("entity_ability"));

		public static final DeferredRegister<IAbilityType<?>> TYPES = DeferredRegister.create(TYPE_KEY, Database.MOD_ID);
		public static final DeferredRegister<IAbility> ABILITIES = DeferredRegister.create(ABILITY_KEY, Database.MOD_ID);

		public static Registry<IAbilityType<?>> TYPE_REGISTRY;
		public static Registry<IAbility> ABILITY_REGISTRY;
		
		public static final DeferredHolder<IAbilityType<?>, IAbilityType<Ability>> BASIC = registerType(
				"basic", () -> new AbilityType<>(Ability.class));
		public static final DeferredHolder<IAbilityType<?>, IAbilityType<WaveAbility>> WAVE_TYPE = registerType(
				"wave", WaveAbilityType :: new);
		public static final DeferredHolder<IAbilityType<?>, IAbilityType<HookAbility>> HOOK_TYPE = registerType(
				"hook", HookAbilityType :: new);
		public static final DeferredHolder<IAbilityType<?>, IAbilityType<SpikeBarrageAbility>> SPIKE_BARRAGE_TYPE = registerType(
				"spike_barrage", SpikeBarrageAbilityType :: new);

		public static final DeferredHolder<IAbility, WaveAbility> WAVE = register(
				"wave", () -> new WaveAbility(WAVE_TYPE));
		public static final DeferredHolder<IAbility, HookAbility> HOOK = register(
				"hook", () -> new HookAbility(HOOK_TYPE));
		public static final DeferredHolder<IAbility, SpikeBarrageAbility> SPIKE_BARRAGE = register(
				"spike_barrage", () -> new SpikeBarrageAbility(SPIKE_BARRAGE_TYPE));
		
		public static <A extends IAbility> DeferredHolder<IAbilityType<?>, IAbilityType<A>> registerType(
				String name, Supplier<? extends IAbilityType<A>> type)
		{
			return TYPES.register(name, type);
		}
		
		public static DeferredHolder<IAbility, Ability> register(String name, int cooldownTicks)
		{
			return register(name, () -> new Ability(BASIC, cooldownTicks));
		}
		
		public static <A extends IAbility> DeferredHolder<IAbility, A> register(String name, Supplier<? extends A> ability)
		{
			return ABILITIES.register(name, ability);
		}

		private static void registerDataPackRegistry(final DataPackRegistryEvent.NewRegistry event)
		{
			event.dataPackRegistry(ENTITY_ABILITY_KEY, EntityAbilityDefinition.CODEC, EntityAbilityDefinition.CODEC,
					regBuilder -> makeRegistry(regBuilder, ENTITY_ABILITY_KEY));
		}

		public static void init(final IEventBus modEventBus)
		{
			TYPE_REGISTRY = TYPES.makeRegistry(builder -> makeRegistry(builder, TYPE_KEY));
			ABILITY_REGISTRY = ABILITIES.makeRegistry(builder -> makeRegistry(builder, ABILITY_KEY));
			TYPES.register(modEventBus);
			ABILITIES.register(modEventBus);
			modEventBus.addListener(AbilityReg :: registerDataPackRegistry);
		}
	}

	public static class StructureTypeReg
	{
		public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(BuiltInRegistries.STRUCTURE_TYPE, Database.MOD_ID);

		public static final DeferredHolder<StructureType<?>, StructureType<SwarmVillageStructure>> SWARM_VILLAGE_TYPE = STRUCTURE_TYPES.register("swarm_village",
				() -> () -> SwarmVillageStructure.CODEC);

		public static final DeferredHolder<StructureType<?>, StructureType<SpawnerStructure>> SPAWNER_STRUCTURE = STRUCTURE_TYPES.register("spawner",
				() -> () -> SpawnerStructure.CODEC);

		public static final DeferredHolder<StructureType<?>, StructureType<SRFHeadquarters>> SRF_HEADQUARTERS = STRUCTURE_TYPES.register("srf_headquarters",
				() -> () -> SRFHeadquarters.CODEC);

		private static void init (final IEventBus bus)
		{
			STRUCTURE_TYPES.register(bus);
		}
	}

	public static class StructurePieceTypeReg
	{
		public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES = DeferredRegister.create(BuiltInRegistries.STRUCTURE_PIECE, Database.MOD_ID);

		public static final DeferredHolder<StructurePieceType, StructurePieceType> SPAWNER_STRUCTURE = STRUCTURE_PIECE_TYPES.register("spawner",
				() -> (context, tag) -> new SpawnerStructure.Piece(context.structureTemplateManager(), tag));

		private static void init(final IEventBus bus)
		{
			STRUCTURE_PIECE_TYPES.register(bus);
		}
	}

	public static class StructureProcessorReg
	{
		public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(BuiltInRegistries.STRUCTURE_PROCESSOR, Database.MOD_ID);

		public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<SwarmChestLootProcessor>> SWARM_CHEST_LOOT = PROCESSORS.register(
				"swarm_chest_loot",
				() -> () -> SwarmChestLootProcessor.CODEC);

		public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<SRFChestLootProcessor>> SRF_CHEST_LOOT = PROCESSORS.register(
				"srf_chest_loot",
				() -> () -> SRFChestLootProcessor.CODEC);

		private static void init(final IEventBus bus)
		{
			PROCESSORS.register(bus);
		}
	}

    public static class FeatureReg
    {
        public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(BuiltInRegistries.FEATURE, Database.MOD_ID);

        public static final DeferredHolder<Feature<?>, WastesSpireFeature> SPIRE = FEATURES.register("spire",
                () -> new WastesSpireFeature(NoneFeatureConfiguration.CODEC));

        private static void init (final IEventBus bus)
        {
            FEATURES.register(bus);
        }
    }

	public static class PalladinOrderReg
	{
		public static final ResourceKey<Registry<PalladinOrder>> ORDER_KEY = ResourceKey.createRegistryKey(Database.mineRl("palladin_order"));

		private static void registerDataPackRegister(final DataPackRegistryEvent.NewRegistry event)
		{
			event.dataPackRegistry(ORDER_KEY, PalladinOrder.CODEC, PalladinOrder.CODEC, regBuilder -> makeRegistry(regBuilder, ORDER_KEY));
		}

		public static void init(final IEventBus modEventBus)
		{
			modEventBus.addListener(PalladinOrderReg :: registerDataPackRegister);
		}

	}

    public static void init(final IEventBus bus)
    {
	    GlobalLootModifiersReg.init(bus);
	    WorldObjectTypes.register(bus);
	    DataAttachmentsReg.init(bus);
        DataComponentsReg.init(bus);
	    ArmorMaterialReg.init(bus);
	    SwarmControlReg.init(bus);
        IngredientReg.init(bus);
        MultiblockReg.init(bus);
        BookDataReg.init(bus);
        RecipeReg.init(bus);
	    EffectReg.init(bus);
	    SoundReg.init(bus);
        BlockReg.init(bus);
        ItemReg.init(bus);
        AIReg.init(bus);
        FluidReg.init(bus);
	    GenomeReg.init(bus);
        BETypeReg.init(bus);
        EntityReg.init(bus);
	    FeatureReg.init(bus);
	    AbilityReg.init(bus);
	    MenuTypeReg.init(bus);
	    ParticleReg.init(bus);
        CreativeTabReg.init(bus);
	    OrganicArmorReg.init(bus);
	    VesselTypes.register(bus);
	    StructureTypeReg.init(bus);
	    PalladinOrderReg.init(bus);
	    ReceptorTypes.register(bus);
	    VesselProfiles.register(bus);
	    AttachmentTypes.register(bus);
	    InteractionTypes.register(bus);
	    StructurePieceTypeReg.init(bus);
	    StructureProcessorReg.init(bus);
	    TransportRegistries.register(bus);
    }

    private static <T> void makeRegistry(RegistryBuilder<T> registryBuilder, ResourceKey<? extends Registry<T>> key)
    {
        registryBuilder.defaultKey(key.location()).maxId(Integer.MAX_VALUE - 1).sync(true);
    }
}
