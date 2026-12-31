/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.entity.BioEntityType;
import com.arcanc.biomorphosis.content.entity.Infestor;
import com.arcanc.biomorphosis.content.entity.Ksigg;
import com.arcanc.biomorphosis.content.entity.MelonMaw;
import com.arcanc.biomorphosis.content.entity.Queen;
import com.arcanc.biomorphosis.content.entity.QueenGuard;
import com.arcanc.biomorphosis.content.entity.Swarmling;
import com.arcanc.biomorphosis.content.entity.StarLanceProjectile;
import com.arcanc.biomorphosis.content.entity.CollapseEntity;
import com.arcanc.biomorphosis.content.entity.ForetellingEntity;
import com.arcanc.biomorphosis.content.entity.TurretProjectile;
import com.arcanc.biomorphosis.content.entity.Worker;
import com.arcanc.biomorphosis.content.entity.Ziris;
import com.arcanc.biomorphosis.content.entity.ZirisProjectile;
import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.content.entity.renderer.InfestorRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.KsiggRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.LarvaRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.MelonMawRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.QueenGuardRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.QueenRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.SwarmlingRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.CollapseRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.ForetellingRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.StarLanceRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.TurretProjectileRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.WorkerRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.ZirisProjectileRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.ZirisRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.BlacksmithRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.CaptainRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SergeantRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SeerRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SoldierRenderer;
import com.arcanc.biomorphosis.content.entity.srf.Blacksmith;
import com.arcanc.biomorphosis.content.entity.srf.Captain;
import com.arcanc.biomorphosis.content.entity.srf.Sergeant;
import com.arcanc.biomorphosis.content.entity.srf.Seer;
import com.arcanc.biomorphosis.content.entity.srf.Soldier;
import com.arcanc.biomorphosis.content.item.BioSpawnEgg;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.enumextensions.RarityExtension;
import com.arcanc.biomorphosis.util.helper.MathHelper;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public class EntityReg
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

	public static final EntityEntry<CollapseEntity> COLLAPSE = makeEntityType(
			"collapse",
			CollapseEntity.class,
			CollapseEntity :: new,
			MobCategory.MISC,
			builder -> builder.
					sized(1.0f, 1.0f).
					noSave().
					noSummon().
					clientTrackingRange(6).
					updateInterval(20).
					rendererProvider(FMLLoader.getDist().isClient() ? CollapseRenderer::new : null),
			null);

	public static final EntityEntry<ForetellingEntity> FORETELLING = makeEntityType(
			"foretelling",
			ForetellingEntity.class,
			ForetellingEntity :: new,
			MobCategory.MISC,
			builder -> builder.
					sized(0.96f, 0.1f).
					noSummon().
					clientTrackingRange(6).
					updateInterval(20).
					rendererProvider(FMLLoader.getDist().isClient() ? ForetellingRenderer::new : null),
			null);

	public static final EntityEntry<StarLanceProjectile> STAR_LANCE = makeEntityType(
			"star_lance",
			StarLanceProjectile.class,
			StarLanceProjectile :: new,
			MobCategory.MISC,
			builder -> builder.
					sized(0.16f, 0.16f).
					noSave().
					noSummon().
					clientTrackingRange(6).
					updateInterval(1).
					rendererProvider(FMLLoader.getDist().isClient() ? StarLanceRenderer::new : null),
			null);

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

	public static final EntityEntry<Seer> MOB_SEER = makeEntityType(
			"seer",
			Seer.class,
			Seer :: new,
			MobCategory.CREATURE,
			builder -> builder.
					canSpawnFarFromPlayer().
					clientTrackingRange(4).
					eyeHeight(1.62f).
					sized(0.6f, 1.9f).
					backgroundSpawnEggColor(MathHelper.ColorHelper.color(42, 34, 73)).
					highlightSpawnEggColor(MathHelper.ColorHelper.color(235, 194, 99)).
					attributeProvider(() -> PathfinderMob.createMobAttributes().
							add(Attributes.MAX_HEALTH, 36).
							add(Attributes.FOLLOW_RANGE, 32).
							add(Attributes.MOVEMENT_SPEED, 0.25f).
							add(Attributes.ARMOR, 2)).
					rendererProvider(FMLLoader.getDist().isClient() ? SeerRenderer::new : null),
			itemProps -> itemProps.rarity(RarityExtension.BIO_ULTRA_RARE.getValue()));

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
				this.eggHolder = ItemReg.register(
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
