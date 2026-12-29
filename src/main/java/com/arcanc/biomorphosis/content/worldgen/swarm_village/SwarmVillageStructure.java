/**
 * @author ArcAnc
 * Created at: 23.08.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.worldgen.swarm_village;


import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.StructureTypeReg;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.List;
import java.util.Optional;

public class SwarmVillageStructure extends Structure
{
	public static final DimensionPadding DEFAULT_DIMENSION_PADDING = DimensionPadding.ZERO;
	public static final LiquidSettings DEFAULT_LIQUID_SETTINGS = LiquidSettings.APPLY_WATERLOGGING;
	public static final int MAX_TOTAL_STRUCTURE_RANGE = 128;
	public static final int MIN_DEPTH = 0;
	public static final int MAX_DEPTH = 20;

	public static final MapCodec<SwarmVillageStructure> CODEC = RecordCodecBuilder.<SwarmVillageStructure>mapCodec(
			instance -> instance.group(
					settingsCodec(instance),
					StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.startPool),
					ResourceLocation.CODEC.optionalFieldOf("start_jigsaw_name").forGetter(structure -> structure.startJigsawName),
					Codec.intRange(MIN_DEPTH, MAX_DEPTH).fieldOf("size").forGetter(structure -> structure.maxDepth),
					HeightProvider.CODEC.fieldOf("start_height").forGetter(structure -> structure.startHeight),
					Codec.BOOL.fieldOf("use_expansion_hack").forGetter(structure -> structure.useExpansionHack),
					Heightmap.Types.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(structure -> structure.projectStartToHeightmap),
					Codec.intRange(1, MAX_TOTAL_STRUCTURE_RANGE).fieldOf("max_distance_from_center").forGetter(structure -> structure.maxDistanceFromCenter),
					Codec.list(PoolAliasBinding.CODEC).optionalFieldOf("pool_aliases", List.of()).forGetter(structure -> structure.poolAliases),
					DimensionPadding.CODEC.
							optionalFieldOf("dimension_padding", DEFAULT_DIMENSION_PADDING).
							forGetter(structure -> structure.dimensionPadding),
					LiquidSettings.CODEC.optionalFieldOf("liquid_settings", DEFAULT_LIQUID_SETTINGS).forGetter(structure -> structure.liquidSettings)
			).apply(instance, SwarmVillageStructure :: new)).
			validate(SwarmVillageStructure :: verifyRange);


	private final Holder<StructureTemplatePool> startPool;
	private final Optional<ResourceLocation> startJigsawName;
	private final int maxDepth;
	private final HeightProvider startHeight;
	private final boolean useExpansionHack;
	private final Optional<Heightmap.Types> projectStartToHeightmap;
	private final int maxDistanceFromCenter;
	private final List<PoolAliasBinding> poolAliases;
	private final DimensionPadding dimensionPadding;
	private final LiquidSettings liquidSettings;

	private static DataResult<SwarmVillageStructure> verifyRange(SwarmVillageStructure structure)
	{
		int i = switch (structure.terrainAdaptation())
		{
			case NONE -> 0;
			case BURY, BEARD_THIN, BEARD_BOX, ENCAPSULATE -> 12;
		};
		return structure.maxDistanceFromCenter + i > MAX_TOTAL_STRUCTURE_RANGE
					   ? DataResult.error(() -> "Structure size including terrain adaptation must not exceed 128")
					   : DataResult.success(structure);
	}

	public SwarmVillageStructure(
			Structure.StructureSettings settings,
			Holder<StructureTemplatePool> startPool,
			Optional<ResourceLocation> startJigsawName,
			int maxDepth,
			HeightProvider startHeight,
			boolean useExpansionHack,
			Optional<Heightmap.Types> projectStartToHeightmap,
			int maxDistanceFromCenter,
			List<PoolAliasBinding> poolAliases,
			DimensionPadding dimensionPadding,
			LiquidSettings liquidSettings)
	{
		super(settings);
		this.startPool = startPool;
		this.startJigsawName = startJigsawName;
		this.maxDepth = maxDepth;
		this.startHeight = startHeight;
		this.useExpansionHack = useExpansionHack;
		this.projectStartToHeightmap = projectStartToHeightmap;
		this.maxDistanceFromCenter = maxDistanceFromCenter;
		this.poolAliases = poolAliases;
		this.dimensionPadding = dimensionPadding;
		this.liquidSettings = liquidSettings;
	}

	public SwarmVillageStructure(
			Structure.StructureSettings settings,
			Holder<StructureTemplatePool> startPool,
			int maxDepth,
			HeightProvider startHeight,
			boolean useExpansionHack,
			Heightmap.Types projectStartToHeightmap
	)
	{
		this(
				settings,
				startPool,
				Optional.empty(),
				maxDepth,
				startHeight,
				useExpansionHack,
				Optional.of(projectStartToHeightmap),
				80,
				List.of(),
				DEFAULT_DIMENSION_PADDING,
				DEFAULT_LIQUID_SETTINGS
		);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context)
	{
		ChunkPos chunkpos = context.chunkPos();
		int height = this.startHeight.sample(context.random(), new WorldGenerationContext(context.chunkGenerator(), context.heightAccessor()));
		BlockPos blockpos = new BlockPos(chunkpos.getMiddleBlockX(), height, chunkpos.getMiddleBlockZ());

		//if (!hasBiomeArea(context, blockpos, this.maxDistanceFromCenter, 16))
		//	return Optional.empty();

		return JigsawPlacement.addPieces(
				context,
				this.startPool,
				this.startJigsawName,
				this.maxDepth,
				blockpos,
				this.useExpansionHack,
				this.projectStartToHeightmap,
				this.maxDistanceFromCenter,
				PoolAliasLookup.create(this.poolAliases, blockpos, context.seed()),
				this.dimensionPadding,
				this.liquidSettings
		);

		/*if (stub.isEmpty())
			return Optional.empty();

		Structure.GenerationStub generation = stub.get();
		StructurePiecesBuilder piecesBuilder = generation.getPiecesBuilder();
		PiecesContainer pieces = piecesBuilder.build();

		return arePiecesInsideValidBiome(context, pieces)
				? Optional.of(new GenerationStub(generation.position(), Either.right(piecesBuilder)))
				: Optional.empty();*/
	}

	private static boolean hasBiomeArea(GenerationContext context, BlockPos blockpos, int maxDistanceFromCenter, int offset)
	{
		int distance = maxDistanceFromCenter + offset;
		int biomeY = QuartPos.fromBlock(context.chunkGenerator().getSeaLevel());

		for (int q = 0; q < 4; q++)
		{
			BlockPos newPos = blockpos.offset(q % 2 == 0 ? distance : -1 * distance,
					0,
					q / 2 == 0 ? distance : -1 * distance);

			if (!isValidBiomeAt(context, newPos.getX(), biomeY, newPos.getZ()))
				return false;
		}
		return true;
	}

	private static boolean arePiecesInsideValidBiome(GenerationContext context, PiecesContainer pieces)
	{
		for (StructurePiece piece : pieces.pieces())
			if (!hasValidBiomeCorners(context, piece.getBoundingBox()))
				return false;

		return true;
	}

	private static boolean hasValidBiomeCorners(GenerationContext context, BoundingBox boundingBox)
	{
		int biomeY = QuartPos.fromBlock(boundingBox.minY());

		return isValidBiomeAt(context, boundingBox.minX(), biomeY, boundingBox.minZ()) &&
				isValidBiomeAt(context, boundingBox.minX(), biomeY, boundingBox.maxZ()) &&
				isValidBiomeAt(context, boundingBox.maxX(), biomeY, boundingBox.minZ()) &&
				isValidBiomeAt(context, boundingBox.maxX(), biomeY, boundingBox.maxZ());
	}

	private static boolean isValidBiomeAt(GenerationContext context, int blockX, int biomeY, int blockZ)
	{
		Holder<Biome> biome = context.biomeSource().getNoiseBiome(
				QuartPos.fromBlock(blockX),
				biomeY,
				QuartPos.fromBlock(blockZ),
				context.randomState().sampler());
		return context.validBiome().test(biome);
	}

	/*@Override
	public void afterPlace(WorldGenLevel level,
						   StructureManager structureManager,
						   ChunkGenerator chunkGenerator,
						   RandomSource random,
						   BoundingBox boundingBox,
						   ChunkPos chunkPos,
						   PiecesContainer pieces)
	{
		for (StructurePiece piece : pieces.pieces())
		{
			if (!piece.getBoundingBox().intersects(boundingBox))
				continue;

			BoundingBox box = piece.getBoundingBox();
			BoundingBox inflated = new BoundingBox(box.minX() - 15, box.minY() - 5, box.minZ() - 15, box.maxX() + 15, box.maxY() + 5, box.maxZ() + 15);

			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

			for (int x = inflated.minX(); x <= inflated.maxX(); x++)
			{
				for (int z = inflated.minZ(); z <= inflated.maxZ(); z++)
				{
					pos.set(x, inflated.minY(), z);
					if (level.isAreaLoaded(pos, 1))
					{
						for (int y = inflated.minY(); y <= inflated.maxY(); y++)
						{
							pos.setY(y);
							if (level.getBlockState(pos).is(BlockTags.DIRT))
								level.setBlock(pos, BlockReg.NORPHED_DIRT_0.get().defaultBlockState(), 2);
						}
					}
				}
			}
		}
	}*/

	@Override
	public StructureType<?> type()
	{
		return StructureTypeReg.SWARM_VILLAGE_TYPE.get();
	}
}
