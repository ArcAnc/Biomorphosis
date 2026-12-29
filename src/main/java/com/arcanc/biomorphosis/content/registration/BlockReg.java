/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.block.BioBallisticReceiverBlock;
import com.arcanc.biomorphosis.content.block.BioBaseBlock;
import com.arcanc.biomorphosis.content.block.BioBaseEntityBlock;
import com.arcanc.biomorphosis.content.block.BioBushBlock;
import com.arcanc.biomorphosis.content.block.BioCatcherBlock;
import com.arcanc.biomorphosis.content.block.BioChestBlock;
import com.arcanc.biomorphosis.content.block.BioCrusherBlock;
import com.arcanc.biomorphosis.content.block.BioFarmland;
import com.arcanc.biomorphosis.content.block.BioFluidStorageBlock;
import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.block.BioForgeBlock;
import com.arcanc.biomorphosis.content.block.BioHangingMossBlock;
import com.arcanc.biomorphosis.content.block.BioMeatMelonBlock;
import com.arcanc.biomorphosis.content.block.BioShitBlock;
import com.arcanc.biomorphosis.content.block.BioSlabBlock;
import com.arcanc.biomorphosis.content.block.BioSqueezerBlock;
import com.arcanc.biomorphosis.content.block.BioStairBlock;
import com.arcanc.biomorphosis.content.block.BioStemBlock;
import com.arcanc.biomorphosis.content.block.BioStomachBlock;
import com.arcanc.biomorphosis.content.block.GlowMossBlock;
import com.arcanc.biomorphosis.content.block.LureCampfireBlock;
import com.arcanc.biomorphosis.content.block.block_entity.EggsDeco;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamberBlock;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChrysalisBlock;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockFluidStorageBlock;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockMorpherBlock;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurretBlock;
import com.arcanc.biomorphosis.content.block.norph.NorphBlock;
import com.arcanc.biomorphosis.content.block.norph.NorphOverlay;
import com.arcanc.biomorphosis.content.block.norph.NorphStairs;
import com.arcanc.biomorphosis.content.block.norph.source.NorphSourceBlock;
import com.arcanc.biomorphosis.content.item.BallisticLauncherBlockItem;
import com.arcanc.biomorphosis.content.item.BallisticReceiverBlockItem;
import com.arcanc.biomorphosis.content.item.BioBaseBlockItem;
import com.arcanc.biomorphosis.content.item.BioHoeItem;
import com.arcanc.biomorphosis.content.item.MultiblockChamberBlockItem;
import com.arcanc.biomorphosis.content.item.MultiblockChrysalisBlockItem;
import com.arcanc.biomorphosis.content.item.MultiblockMorpherBlockItem;
import com.arcanc.biomorphosis.content.item.MultiblockTurretBlockItem;
import com.arcanc.biomorphosis.content.item.TransmitterBlockItem;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.enumextensions.RarityExtension;

import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlowLichenBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public class BlockReg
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
	static BlockBehaviour.Properties setId(String id, BlockBehaviour.Properties props)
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

	static void init (final IEventBus bus)
	{
		BLOCKS.register(bus);
	}
}
