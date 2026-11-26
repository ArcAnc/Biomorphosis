/**
 * @author ArcAnc
 * Created at: 07.05.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock.definition;

import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockPartBlock;
import com.arcanc.biomorphosis.content.block.multiblock.base.type.DynamicMultiblockPart;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class DynamicMultiblockDefinition implements IMultiblockDefinition
{
	public static final MapCodec<DynamicMultiblockDefinition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("id").forGetter(DynamicMultiblockDefinition :: getId),
			Mode.CODEC.optionalFieldOf("mode", Mode.CONNECTED).forGetter(DynamicMultiblockDefinition :: getMode),
			ScanBehavior.CODEC.optionalFieldOf("behavior", ScanBehavior.BFS).forGetter(DynamicMultiblockDefinition :: getBehavior),
			BlockPos.CODEC.optionalFieldOf("max_size").forGetter(definition -> Optional.ofNullable(definition.maxSize)),
			BlockState.CODEC.optionalFieldOf("allowed_block_type").forGetter(definition -> Optional.ofNullable(definition.allowedBlockType)),
			GrowthPattern.CODEC.optionalFieldOf("pattern").forGetter(definition -> Optional.ofNullable(definition.pattern))).
			apply(instance, DynamicMultiblockDefinition :: new));

	private final ResourceLocation id;
	private final Mode mode;
	private final ScanBehavior behavior;
	private final @Nullable BlockPos maxSize;
	private final @Nullable BlockState allowedBlockType;
	private final @Nullable GrowthPattern pattern;

	public DynamicMultiblockDefinition(ResourceLocation id, ScanBehavior behavior, BlockPos maxSize, BlockState allowedBlockType)
	{
		this(id, Mode.CONNECTED, behavior, Optional.ofNullable(maxSize), Optional.ofNullable(allowedBlockType), Optional.empty());
	}

	public DynamicMultiblockDefinition(ResourceLocation id, BlockPos maxSize, GrowthPattern pattern)
	{
		this(id, Mode.PATTERN, ScanBehavior.BFS, Optional.ofNullable(maxSize), Optional.empty(), Optional.ofNullable(pattern));
	}

	private DynamicMultiblockDefinition(ResourceLocation id,
										Mode mode,
										ScanBehavior behavior,
										Optional<BlockPos> maxSize,
										Optional<BlockState> allowedBlockType,
										Optional<GrowthPattern> pattern)
	{
		this.id = id;
		this.mode = mode;
		this.behavior = behavior;
		this.maxSize = maxSize.orElse(null);
		this.allowedBlockType = allowedBlockType.orElse(null);
		this.pattern = pattern.orElse(null);

		if (this.maxSize == null)
			throw new IllegalArgumentException("Dynamic multiblocks require max_size");
		if (mode == Mode.CONNECTED && this.allowedBlockType == null)
			throw new IllegalArgumentException("Connected dynamic multiblocks require allowed_block_type");
		if (mode == Mode.PATTERN && this.pattern == null)
			throw new IllegalArgumentException("Pattern dynamic multiblocks require a pattern");
	}

	@Override
	public ResourceLocation getId()
	{
		return this.id;
	}

	public Mode getMode()
	{
		return this.mode;
	}

	public ScanBehavior getBehavior()
	{
		return this.behavior;
	}

	public @Nullable BlockState getAllowedBlockType()
	{
		return this.allowedBlockType;
	}

	public Optional<GrowthPattern> getPattern()
	{
		return Optional.ofNullable(this.pattern);
	}

	/** Returns whether this definition can be selected for a placed block. */
	public boolean accepts(BlockState state)
	{
		return switch (this.mode)
		{
			case CONNECTED -> state.is(this.allowedBlockType.getBlock());
			case PATTERN -> this.pattern.accepts(state);
		};
	}

	@Override
	public PartsMap getStructure(BlockGetter level, BlockPos origin)
	{
		return switch (this.mode)
		{
			case CONNECTED -> this.behavior.getStructure(level, origin, this);
			case PATTERN -> getGrowingStructure(level, origin);
		};
	}

	public PartsMap getConnectedStructure(BlockGetter level, BlockPos origin, Predicate<BlockPos> canVisit)
	{
		return this.behavior.getStructure(level, origin, this, canVisit);
	}

	public Optional<BlockPos> findPatternOrigin(BlockGetter level, BlockPos placedPos)
	{
		if (this.mode != Mode.PATTERN)
			return Optional.empty();

		return possiblePatternOrigins(level, placedPos).stream().
				max(Comparator.<BlockPos>comparingInt(origin -> getPatternParts(level, origin, null).map(Set :: size).orElse(0)).
						thenComparingLong(BlockPos :: asLong));
	}

	private Set<BlockPos> possiblePatternOrigins(BlockGetter level, BlockPos placedPos)
	{
		Set<BlockPos> origins = new HashSet<>();
		addPatternOrigin(level, placedPos, origins);
		for (BlockPos offset : this.pattern.optionalParts().keySet())
			addPatternOrigin(level, placedPos.subtract(offset), origins);

		if (!this.pattern.rules().isEmpty())
			return origins;

		for (BlockPos offset : this.pattern.base().keySet())
			addPatternOrigin(level, placedPos.subtract(offset), origins);
		for (GrowthPattern.Branch branch : this.pattern.branches())
			for (Map.Entry<BlockPos, GrowthPattern.Requirement> cell : branch.cells().entrySet())
				if (BlockHelper.isBlockAvailable(level, placedPos) && cell.getValue().matches(level, placedPos))
					for (int index = 0; index < maxPatternTiles(); index++)
						addPatternOrigin(level, placedPos.subtract(branch.start().offset(cell.getKey()).
								offset(branch.step().multiply(index))), origins);
		return origins;
	}

	private void addPatternOrigin(BlockGetter level, BlockPos pos, Set<BlockPos> origins)
	{
		if (BlockHelper.isBlockAvailable(level, pos) && level.getBlockState(pos).is(this.pattern.anchor().getBlock()))
			origins.add(pos);
	}

	private PartsMap getGrowingStructure(BlockGetter level, BlockPos origin)
	{
		Map<BlockPos, PartsMap.MultiblockPart> parts = new HashMap<>();
		getPatternParts(level, origin, null).ifPresent(positions ->
				positions.forEach(localPos -> addPart(level, origin.offset(localPos), localPos, parts)));
		return new PartsMap(parts, this.pattern.anchor());
	}
	
	public Optional<Set<BlockPos>> getPatternParts(BlockGetter level, BlockPos origin,
												   @Nullable Predicate<DynamicMultiblockPart> canClaim)
	{
		if (this.pattern == null)
			return Optional.of(Set.of());
		if (!BlockHelper.isBlockAvailable(level, origin))
			return Optional.empty();
		if (!level.getBlockState(origin).is(this.pattern.anchor().getBlock()))
			return Optional.of(Set.of());

		PatternScan scan = new PatternScan(level, origin, canClaim);
		Optional<Set<BlockPos>> mandatory = this.pattern.rules().isEmpty() ?
				getBranchParts(scan) : getRuleParts(scan);
		if (mandatory.isEmpty() || mandatory.get().isEmpty() || this.pattern.optionalParts().isEmpty())
			return mandatory;

		Set<BlockPos> parts = mandatory.get();
		Set<BlockPos> visited = new HashSet<>();
		Queue<BlockPos> pending = new ArrayDeque<>();
		visited.add(BlockPos.ZERO);
		pending.add(BlockPos.ZERO);
		while (!pending.isEmpty())
		{
			BlockPos current = pending.remove();
			for (Direction direction : Direction.values())
			{
				BlockPos next = current.relative(direction);
				if (!withinBounds(next, BlockPos.ZERO, this.maxSize) || !visited.add(next))
					continue;
				if (parts.contains(next))
					pending.add(next);
				else
				{
					GrowthPattern.Requirement requirement = this.pattern.optionalParts().get(next);
					if (requirement == null || !scan.matches(next, requirement))
						continue;
					if (scan.unavailable)
						return Optional.empty();
					parts.add(next);
					pending.add(next);
				}
			}
		}
		return mandatory;
	}

	private Optional<Set<BlockPos>> getBranchParts(PatternScan scan)
	{
		if (!this.pattern.base().entrySet().stream().allMatch(cell ->
				withinBounds(cell.getKey(), BlockPos.ZERO, this.maxSize) && scan.matches(cell.getKey(), cell.getValue())))
			return Optional.of(Set.of());
		if (scan.unavailable)
			return Optional.empty();

		Set<BlockPos> parts = new HashSet<>(this.pattern.base().keySet());
		parts.add(BlockPos.ZERO);
		for (GrowthPattern.Branch branch : this.pattern.branches())
			for (int index = 0; index < maxPatternTiles(); index++)
			{
				BlockPos tileOrigin = branch.start().offset(branch.step().multiply(index));
				scan.unavailable = false;
				if (!branch.cells().entrySet().stream().allMatch(cell ->
				{
					BlockPos localPos = tileOrigin.offset(cell.getKey());
					return withinBounds(localPos, BlockPos.ZERO, this.maxSize) && scan.matches(localPos, cell.getValue());
				}))
					break;
				if (scan.unavailable)
					return Optional.empty();
				for (BlockPos cell : branch.cells().keySet())
					parts.add(tileOrigin.offset(cell));
			}
		scan.unavailable = false;
		return Optional.of(parts);
	}

	private Optional<Set<BlockPos>> getRuleParts(PatternScan scan)
	{
		int maxRadius = Math.min(this.maxSize.getX(), this.maxSize.getZ());
		for (int radius = maxRadius; radius >= this.pattern.minRadius(); radius--)
		{
			Set<BlockPos> parts = new HashSet<>();
			parts.add(BlockPos.ZERO);
			scan.unavailable = false;
			PatternContext context = new PatternContext(scan.origin, radius);
			boolean matches = true;
			for (int x = -radius; x <= radius && matches; x++)
				for (int y = -this.maxSize.getY(); y <= this.maxSize.getY() && matches; y++)
					for (int z = -radius; z <= radius; z++)
					{
						BlockPos localPos = new BlockPos(x, y, z);
						if (localPos.equals(BlockPos.ZERO))
							continue;
						GrowthPattern.Requirement requirement = this.pattern.rules().stream().
								filter(rule -> rule.condition().test(context, localPos)).
								map(PatternRule :: requirement).
								findFirst().orElse(null);
						if (requirement == null)
							continue;
						if (!scan.matches(localPos, requirement))
						{
							matches = false;
							break;
						}
						parts.add(localPos);
					}
			if (matches)
				return scan.unavailable ? Optional.empty() : Optional.of(parts);
		}
		return Optional.of(Set.of());
	}

	private static final class PatternScan
	{
		private final BlockGetter level;
		private final BlockPos origin;
		private final @Nullable Predicate<DynamicMultiblockPart> canClaim;
		private boolean unavailable;

		private PatternScan(BlockGetter level, BlockPos origin, @Nullable Predicate<DynamicMultiblockPart> canClaim)
		{
			this.level = level;
			this.origin = origin;
			this.canClaim = canClaim;
		}

		// Unknown cells remain candidates until a definite mismatch rules out the tile or radius.
		private boolean matches(BlockPos localPos, GrowthPattern.Requirement requirement)
		{
			BlockPos pos = this.origin.offset(localPos);
			if (!BlockHelper.isBlockAvailable(this.level, pos))
			{
				this.unavailable = true;
				return true;
			}
			if (!requirement.matches(this.level, pos))
				return false;
			if (this.canClaim == null || !(this.level.getBlockState(pos).getBlock() instanceof MultiblockPartBlock<?> block) ||
				block.getMultiblockType() != MultiblockType.DYNAMIC)
				return true;
			BlockEntity entity = this.level instanceof ServerLevel server ?
					BlockHelper.getLoadedBlockEntity(server, pos) : this.level.getBlockEntity(pos);
			if (entity instanceof DynamicMultiblockPart part)
				return this.canClaim.test(part);
			this.unavailable = true;
			return true;
		}
	}

	private int maxPatternTiles()
	{
		return Math.max(this.maxSize.getX(), Math.max(this.maxSize.getY(), this.maxSize.getZ())) + 1;
	}

	private static void addPart(BlockGetter level,
								BlockPos realPos,
								BlockPos localPos,
								Map<BlockPos, PartsMap.MultiblockPart> parts)
	{
		BlockState state = level.getBlockState(realPos);
		VoxelShape shape = state.getShape(level, realPos);
		parts.put(localPos, new PartsMap.MultiblockPart(shape, IngredientWithSize.of(state.getBlock())));
	}

	@Override
	public MultiblockType type()
	{
		return MultiblockType.DYNAMIC;
	}

	@Override
	public BlockPos size()
	{
		return this.maxSize;
	}

	public enum Mode implements StringRepresentable
	{
		CONNECTED("connected"),
		PATTERN("pattern");

		public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode :: values);
		private final String name;

		Mode(String name)
		{
			this.name = name;
		}

		@Override
		public String getSerializedName()
		{
			return this.name;
		}
	}

	public enum ScanBehavior implements StringRepresentable
	{
		DFS("dfs", ScanBehavior :: dfs),
		BFS("bfs", ScanBehavior :: bfs);

		public static final Codec<ScanBehavior> CODEC = StringRepresentable.fromEnum(ScanBehavior :: values);
		private final String name;
		private final BehaviorExecutor executor;

		ScanBehavior(String name, BehaviorExecutor executor)
		{
			this.name = name;
			this.executor = executor;
		}

		private static Map<BlockPos, PartsMap.MultiblockPart> dfs(BlockGetter level,
																   Map<BlockPos, PartsMap.MultiblockPart> visited,
																   BlockPos currentPos,
																   BlockPos origin,
																   DynamicMultiblockDefinition definition,
																   Predicate<BlockPos> canVisit)
		{
			if (visited.containsKey(currentPos) || !withinBounds(currentPos, origin, definition.maxSize) ||
				!isValidBlock(currentPos, level, definition.allowedBlockType) || !canVisit.test(currentPos))
				return visited;
			addPart(level, currentPos, currentPos, visited);
			for (Direction dir : Direction.values())
				dfs(level, visited, currentPos.relative(dir), origin, definition, canVisit);
			return visited;
		}

		private static Map<BlockPos, PartsMap.MultiblockPart> bfs(BlockGetter level,
																   Map<BlockPos, PartsMap.MultiblockPart> visited,
																   BlockPos startPos,
																   BlockPos origin,
																   DynamicMultiblockDefinition definition,
																   Predicate<BlockPos> canVisit)
		{
			Queue<BlockPos> queue = new ArrayDeque<>();
			queue.add(startPos);
			while (!queue.isEmpty())
			{
				BlockPos current = queue.poll();
				if (visited.containsKey(current) || !withinBounds(current, origin, definition.maxSize) ||
					!isValidBlock(current, level, definition.allowedBlockType) || !canVisit.test(current))
					continue;
				addPart(level, current, current, visited);
				for (Direction dir : Direction.values())
					if (!visited.containsKey(current.relative(dir)))
						queue.add(current.relative(dir));
			}
			return visited;
		}

		private static boolean isValidBlock(BlockPos pos, BlockGetter level, BlockState allowedBlockType)
		{
			Block block = allowedBlockType.getBlock();
			return BlockHelper.isBlockAvailable(level, pos) && level.getBlockState(pos).is(block);
		}

		public PartsMap getStructure(BlockGetter level, BlockPos origin, DynamicMultiblockDefinition definition)
		{
			return getStructure(level, origin, definition, pos -> true);
		}

		private PartsMap getStructure(BlockGetter level, BlockPos origin, DynamicMultiblockDefinition definition, Predicate<BlockPos> canVisit)
		{
			Map<BlockPos, PartsMap.MultiblockPart> globalMap = this.executor.findStructure(level, new HashMap<>(),
					origin, origin, definition, canVisit);
			return new PartsMap(globalMap.entrySet().stream().collect(Collectors.toMap(
					entry -> entry.getKey().subtract(origin), Map.Entry :: getValue)), definition.allowedBlockType);
		}

		@Override
		public String getSerializedName()
		{
			return this.name;
		}
	}

	private static boolean withinBounds(BlockPos pos, BlockPos origin, BlockPos maxSize)
	{
		return Math.abs(pos.getX() - origin.getX()) <= maxSize.getX() &&
				Math.abs(pos.getY() - origin.getY()) <= maxSize.getY() &&
				Math.abs(pos.getZ() - origin.getZ()) <= maxSize.getZ();
	}

	@FunctionalInterface
	private interface BehaviorExecutor
	{
		Map<BlockPos, PartsMap.MultiblockPart> findStructure(BlockGetter level,
															  Map<BlockPos, PartsMap.MultiblockPart> visited,
															  BlockPos currentPos,
															  BlockPos origin,
															  DynamicMultiblockDefinition definition,
															  Predicate<BlockPos> canVisit);
	}
}
