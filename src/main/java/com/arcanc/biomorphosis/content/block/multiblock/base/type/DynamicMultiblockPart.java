/**
 * @author ArcAnc
 * Created at: 14.05.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock.base.type;

import com.arcanc.biomorphosis.content.block.block_entity.tick.ServerTickableBE;
import com.arcanc.biomorphosis.content.block.multiblock.base.BioMultiblockPart;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockPartBlock;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockState;
import com.arcanc.biomorphosis.content.block.multiblock.base.role.IMultiblockRoleBehavior;
import com.arcanc.biomorphosis.content.block.multiblock.definition.DynamicMultiblockDefinition;
import com.arcanc.biomorphosis.content.block.multiblock.definition.PartsMap;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public abstract class DynamicMultiblockPart extends BioMultiblockPart implements ServerTickableBE
{
	private Set<BlockPos> formedParts = Set.of();
	private int patternRefreshDelay;
	private boolean patternRefreshRequested = true;
	private boolean placementChecked;
	private VoxelShape voxelShape = Shapes.block();
	private @Nullable BlockState voxelShapeState;
	private @Nullable IMultiblockRoleBehavior voxelShapeRole;
	private Set<BlockPos> voxelShapeParts = Set.of();

	public DynamicMultiblockPart(BlockEntityType<?> type, BlockPos pos, BlockState blockState)
	{
		super(type, pos, blockState);
	}

	private void resolveDefinition(ServerLevel level)
	{
		if (this.definition != null)
			return;
		BlockState state = getBlockState();
		this.definition = level.registryAccess().lookup(Registration.MultiblockReg.DEFINITION_KEY).
				flatMap(registry -> registry.listElements().
						map(Holder.Reference :: value).
						filter(DynamicMultiblockDefinition.class :: isInstance).
						map(DynamicMultiblockDefinition.class :: cast).
						filter(definition -> definition.accepts(state)).
						min(Comparator.comparing(definition -> !isPatternAnchor(definition)))).
				orElse(null);
		if (this.definition != null)
			markDirty();
	}

	private boolean isPatternAnchor(DynamicMultiblockDefinition definition)
	{
		return definition.getPattern().filter(pattern -> getBlockState().is(pattern.anchor().getBlock())).isPresent();
	}

	public void onPlace(ServerLevel level, BlockPos pos, BlockState state)
	{
		resolveDefinition(level);
		if (!(this.definition instanceof DynamicMultiblockDefinition definition))
			return;
		if (definition.getMode() == DynamicMultiblockDefinition.Mode.PATTERN)
		{
			requestPatternRefresh();
			return;
		}
		if (isMultiblockPart())
			return;

		PartsMap map = definition.getConnectedStructure(level, pos, candidate ->
		{
			if (!(BlockHelper.getLoadedBlockEntity(level, candidate) instanceof DynamicMultiblockPart part))
				return false;
			part.resolveDefinition(level);
			return !(part.definition instanceof DynamicMultiblockDefinition other &&
					 other.getMode() == DynamicMultiblockDefinition.Mode.PATTERN &&
					 (part.isMultiblockPart() || part.isPatternAnchor(other)));
		});
		Set<BlockPos> members = map.getParts().keySet().stream().map(pos :: offset).collect(Collectors.toSet());
		if (members.contains(pos) && !formConnected(level, definition, members))
			applyConnected(level, definition, Set.of(pos));
	}

	private void requestPatternRefresh()
	{
		this.patternRefreshRequested = true;
	}

	void onNeighborChanged(ServerLevel level)
	{
		if (!(this.definition instanceof DynamicMultiblockDefinition definition) ||
			definition.getMode() != DynamicMultiblockDefinition.Mode.PATTERN)
			return;
		if (isPatternAnchor(definition))
			requestPatternRefresh();
		else
			requestPatternOwnerRefresh(level);
	}

	private void requestPatternOwnerRefresh(ServerLevel level)
	{
		getMasterPos().flatMap(masterPos ->
				BlockHelper.castTileEntity(BlockHelper.getLoadedBlockEntity(level, masterPos), DynamicMultiblockPart.class)).
				ifPresent(DynamicMultiblockPart :: requestPatternRefresh);
	}

	private boolean formConnected(ServerLevel level, DynamicMultiblockDefinition definition, Set<BlockPos> members)
	{
		Map<BlockPos, DynamicMultiblockPart> formerMasters = new HashMap<>();
		for (BlockPos pos : members)
			if (BlockHelper.getLoadedBlockEntity(level, pos) instanceof DynamicMultiblockPart part)
			{
				BlockPos masterPos = part.getMasterPos().orElse(null);
				if (masterPos == null || formerMasters.containsKey(masterPos))
					continue;
				if (!(BlockHelper.getLoadedBlockEntity(level, masterPos) instanceof DynamicMultiblockPart master) || !master.isMaster())
					return false;
				formerMasters.put(masterPos, master);
			}
		for (DynamicMultiblockPart master : formerMasters.values())
			if (!members.contains(master.getBlockPos()) || !members.containsAll(master.formedParts))
				return false;
		List<DynamicMultiblockPart> sources = List.copyOf(formerMasters.values());
		if (!canMergeConnectedData(sources))
			return false;

		applyConnected(level, definition, members);
		for (DynamicMultiblockPart formerMaster : sources)
			if (formerMaster != this)
				formerMaster.transferRequiredData(this);
		return true;
	}

	private void applyConnected(ServerLevel level, DynamicMultiblockDefinition definition, Set<BlockPos> members)
	{
		this.formedParts = Collections.unmodifiableSet(members);
		for (BlockPos pos : members)
			if (BlockHelper.getLoadedBlockEntity(level, pos) instanceof DynamicMultiblockPart part)
			{
				if (part != this)
					part.formedParts = Set.of();
				part.setDefinition(definition);
				part.markAsPartOfMultiblock(getBlockPos());
				level.invalidateCapabilities(pos);
			}
		updateCapabilities();
	}

	protected boolean canMergeConnectedData(List<DynamicMultiblockPart> sources)
	{
		return true;
	}

	@Override
	public void tickServer()
	{
		if (!(this.level instanceof ServerLevel level))
			return;
		if (!this.placementChecked)
		{
			// Vanilla calls the block's onPlace before installing its block entity.
			this.placementChecked = true;
			onPlace(level, getBlockPos(), getBlockState());
		}
		if (!(this.definition instanceof DynamicMultiblockDefinition definition) ||
			definition.getMode() != DynamicMultiblockDefinition.Mode.PATTERN)
			return;
		if (!this.patternRefreshRequested && ++this.patternRefreshDelay < 10)
			return;
		this.patternRefreshRequested = false;
		this.patternRefreshDelay = 0;

		if (isPatternAnchor(definition) && (isMaster() || !isMultiblockPart()))
			refreshPattern(level, definition);
		else
			validatePatternSlave(level);
	}

	private void refreshPattern(ServerLevel level, DynamicMultiblockDefinition definition)
	{
		for (BlockPos previousPos : this.formedParts)
			if (!BlockHelper.isBlockAvailable(level, previousPos) ||
				(level.getBlockState(previousPos).getBlock() instanceof DynamicMultiblockPartBlock<?> &&
				 BlockHelper.getLoadedBlockEntity(level, previousPos) == null))
				return;

		definition.getPatternParts(level, getBlockPos(), part -> canClaimPatternPart(level, part)).
				ifPresent(localParts ->
				{
					Set<BlockPos> current = new HashSet<>();
					for (BlockPos localPos : localParts)
					{
						BlockPos pos = getBlockPos().offset(localPos);
						if (BlockHelper.getLoadedBlockEntity(level, pos) instanceof DynamicMultiblockPart)
							current.add(pos);
					}
					applyPattern(level, definition, current, false);
				});
	}

	private boolean canClaimPatternPart(ServerLevel level, DynamicMultiblockPart part)
	{
		if (part == this)
			return true;
		if (part.isMultiblockPart())
			return part.getMasterPos().filter(getBlockPos() :: equals).isPresent();
		part.resolveDefinition(level);
		return !(part.definition instanceof DynamicMultiblockDefinition definition && part.isPatternAnchor(definition));
	}

	private void validatePatternSlave(ServerLevel level)
	{
		BlockPos masterPos = getMasterPos().orElse(null);
		if (masterPos != null)
		{
			if (!BlockHelper.isBlockAvailable(level, masterPos))
				return;
			if (BlockHelper.getLoadedBlockEntity(level, masterPos) instanceof DynamicMultiblockPart master)
			{
				if (master.definition == this.definition && master.hasPatternMember(getBlockPos()))
					return;
			}
			else if (level.getBlockState(masterPos).getBlock() instanceof DynamicMultiblockPartBlock<?>)
				return;
			this.roleBehavior = null;
			publishPatternState(level, MultiblockState.DISASSEMBLED);
		}
		else if (getBlockState().getValue(MultiblockPartBlock.STATE) != MultiblockState.DISASSEMBLED)
			publishPatternState(level, MultiblockState.DISASSEMBLED);
	}

	public final boolean hasPatternMember(BlockPos pos)
	{
		return this.definition instanceof DynamicMultiblockDefinition definition &&
				definition.getMode() == DynamicMultiblockDefinition.Mode.PATTERN &&
				isMaster() && this.formedParts.contains(pos);
	}

	private void applyPattern(ServerLevel level, DynamicMultiblockDefinition definition,
							  Set<BlockPos> current, boolean anchorRemoved)
	{
		Set<BlockPos> previous = this.formedParts;
		boolean changed = !previous.equals(current);
		List<DynamicMultiblockPart> detached = new ArrayList<>();
		List<DynamicMultiblockPart> attached = new ArrayList<>();

		for (BlockPos pos : previous)
			if (!pos.equals(getBlockPos()) && !current.contains(pos) &&
				BlockHelper.getLoadedBlockEntity(level, pos) instanceof DynamicMultiblockPart part &&
				part.getMasterPos().filter(getBlockPos() :: equals).isPresent())
			{
				part.roleBehavior = null;
				detached.add(part);
			}

		if (current.isEmpty())
		{
			this.roleBehavior = null;
			if (anchorRemoved)
				level.invalidateCapabilities(getBlockPos());
			else if (getBlockState().getValue(MultiblockPartBlock.STATE) != MultiblockState.DISASSEMBLED)
				detached.add(this);
		}

		for (BlockPos pos : current)
			if (BlockHelper.getLoadedBlockEntity(level, pos) instanceof DynamicMultiblockPart part &&
				(part.definition != definition || part.getMasterPos().filter(getBlockPos() :: equals).isEmpty() ||
				 part.getBlockState().getValue(MultiblockPartBlock.STATE) != MultiblockState.FORMED))
			{
				part.setDefinition(definition);
				if (part.getMasterPos().filter(getBlockPos() :: equals).isEmpty())
					part.roleBehavior = part.setRoleBehavior(getBlockPos());
				attached.add(part);
			}

		if (changed)
			this.formedParts = Collections.unmodifiableSet(current);
		for (DynamicMultiblockPart part : detached)
			part.publishPatternState(level, MultiblockState.DISASSEMBLED);
		for (DynamicMultiblockPart part : attached)
			part.publishPatternState(level, MultiblockState.FORMED);
		if (!changed && attached.isEmpty() && detached.isEmpty())
			return;
		if (!anchorRemoved)
		{
			if (isMaster())
				updateCapabilities();
			for (BlockPos pos : current)
				level.invalidateCapabilities(pos);
			markDirty();
		}
		if (changed)
			onStructureChanged(previous, this.formedParts);
	}

	private void publishPatternState(ServerLevel level, MultiblockState state)
	{
		BlockPos pos = getBlockPos();
		BlockState current = level.getBlockState(pos);
		if (current.getBlock() == getBlockState().getBlock())
		{
			// The same physical blocks remain in place, so no neighbour survival checks are needed.
			level.setBlock(pos, current.setValue(MultiblockPartBlock.STATE, state), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			markDirty();
		}
		level.invalidateCapabilities(pos);
	}

	/** Called on the anchor after the server applies a change, with immutable world-position snapshots. */
	protected void onStructureChanged(Set<BlockPos> previousParts, Set<BlockPos> currentParts)
	{
	}

	protected final Set<BlockPos> getFormedParts()
	{
		return this.formedParts;
	}

	@Override
	protected MultiblockState getMultiblockState()
	{
		return getBlockState().getValue(MultiblockPartBlock.STATE);
	}

	public final VoxelShape getVoxelShape(BlockState state)
	{
		if (this.voxelShapeState != state || this.voxelShapeRole != this.roleBehavior || this.voxelShapeParts != this.formedParts)
		{
			this.voxelShape = createVoxelShape(state, getMasterPos().map(getBlockPos() :: subtract));
			this.voxelShapeState = state;
			this.voxelShapeRole = this.roleBehavior;
			this.voxelShapeParts = this.formedParts;
		}
		return this.voxelShape;
	}

	/** Computes the cached shape from the block state, world-axis offset from the master and local membership data. */
	protected VoxelShape createVoxelShape(BlockState state, Optional<BlockPos> localPos)
	{
		return Shapes.block();
	}

	public void onRemove(ServerLevel level, BlockPos pos, BlockState state)
	{
		if (this.definition instanceof DynamicMultiblockDefinition definition &&
			definition.getMode() == DynamicMultiblockDefinition.Mode.PATTERN)
		{
			if (isPatternAnchor(definition) && isMaster())
				applyPattern(level, definition, Set.of(), true);
			else
				requestPatternOwnerRefresh(level);
			return;
		}

		if (!(this.definition instanceof DynamicMultiblockDefinition dynamicDefinition))
			return;

		BlockPos owner = getMasterPos().orElse(null);
		if (owner == null ||
			!(BlockHelper.getLoadedBlockEntity(level, owner) instanceof DynamicMultiblockPart source) || !source.isMaster())
			return;

		Set<BlockPos> rebuiltParts = new HashSet<>();
		List<DynamicMultiblockPart> newMasters = new ArrayList<>();
		List<BlockPos> starts = new ArrayList<>();
		if (source != this)
			starts.add(owner);
		for (Direction direction : Direction.values())
			starts.add(pos.relative(direction));
		starts.addAll(source.formedParts);

		for (BlockPos start : starts)
		{
			if (rebuiltParts.contains(start))
				continue;
			PartsMap map = dynamicDefinition.getConnectedStructure(level, start, candidate ->
					!candidate.equals(pos) && !rebuiltParts.contains(candidate) &&
					BlockHelper.getLoadedBlockEntity(level, candidate) instanceof DynamicMultiblockPart part &&
					part.getMasterPos().filter(owner :: equals).isPresent());
			if (map.getParts().isEmpty())
				continue;

			Set<BlockPos> component = map.getParts().keySet().stream().map(start :: offset).collect(Collectors.toSet());
			rebuiltParts.addAll(component);
			BlockPos newMasterPos = component.contains(owner) ? owner : start;
			if (BlockHelper.getLoadedBlockEntity(level, newMasterPos) instanceof DynamicMultiblockPart master)
			{
				master.applyConnected(level, dynamicDefinition, component);
				newMasters.add(master);
			}
		}

		if (!newMasters.isEmpty())
			source.distributeRequiredData(newMasters);
	}

	protected abstract void transferRequiredData(DynamicMultiblockPart target);

	protected void distributeRequiredData(List<DynamicMultiblockPart> targets)
	{
		if (!targets.contains(this))
			targets.stream().findFirst().ifPresent(this :: transferRequiredData);
	}

	@Override
	protected void tryFormMultiblock(Level level)
	{
	}

	@Override
	protected boolean isMultiblockStillValid()
	{
		return true;
	}

	@Override
	public void onDisassemble()
	{

	}

	protected abstract void updateCapabilities();

	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		this.roleBehavior = null;
		super.readCustomTag(tag, registries, descrPacket);
		Set<BlockPos> parts = new HashSet<>();
		for (long packedPos : tag.getLongArray("dynamic_parts"))
			parts.add(BlockPos.of(packedPos));
		this.formedParts = Collections.unmodifiableSet(parts);
	}

	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.writeCustomTag(tag, registries, descrPacket);
		if (isMaster() && !this.formedParts.isEmpty())
			tag.putLongArray("dynamic_parts", this.formedParts.stream().mapToLong(BlockPos :: asLong).toArray());
	}

}
