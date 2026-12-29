/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity;
import com.arcanc.biomorphosis.content.block.block_entity.BioCatcher;
import com.arcanc.biomorphosis.content.block.block_entity.BioChest;
import com.arcanc.biomorphosis.content.block.block_entity.BioCrusher;
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidStorage;
import com.arcanc.biomorphosis.content.block.block_entity.BioFluidTransmitter;
import com.arcanc.biomorphosis.content.block.block_entity.BioForge;
import com.arcanc.biomorphosis.content.block.block_entity.BioSqueezer;
import com.arcanc.biomorphosis.content.block.block_entity.BioStomach;
import com.arcanc.biomorphosis.content.block.block_entity.EggsDeco;
import com.arcanc.biomorphosis.content.block.block_entity.LureCampfireBE;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BallisticOrganRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioCatcherRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioChestRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioCrusherRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioFluidStorageRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioForgeRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioSqueezerRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioStomachRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.EggsDecoRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.LureCampfireRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.NorphSourceRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.TransmitterRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamber;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChrysalis;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockFluidStorage;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockMorpher;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurret;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockChamberRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockChrysalisRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockFluidStorageRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockMorpherRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockTurretRenderer;
import com.arcanc.biomorphosis.content.block.norph.source.NorphSource;
import com.arcanc.biomorphosis.content.gui.container_menu.BioContainerMenu;
import com.arcanc.biomorphosis.content.gui.screen.container.BioContainerScreen;
import com.arcanc.biomorphosis.content.gui.screen.container.ChamberScreen;
import com.arcanc.biomorphosis.content.gui.screen.container.ChestScreen;
import com.arcanc.biomorphosis.content.gui.screen.container.ChrysalisScreen;
import com.arcanc.biomorphosis.content.gui.screen.container.TurretScreen;
import com.arcanc.biomorphosis.util.Database;
import com.google.common.collect.ImmutableSet;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class BETypeReg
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
