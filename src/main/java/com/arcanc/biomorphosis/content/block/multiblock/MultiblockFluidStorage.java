/**
 * @author ArcAnc
 * Created at: 16.05.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock;

import com.arcanc.biomorphosis.content.block.BlockInterfaces;
import com.arcanc.biomorphosis.content.block.multiblock.base.type.DynamicMultiblockPart;
import com.arcanc.biomorphosis.content.fluid.FluidLevelAnimator;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.inventory.BasicSidedStorage;
import com.arcanc.biomorphosis.util.inventory.fluid.FluidSidedStorage;
import com.arcanc.biomorphosis.util.inventory.fluid.FluidStackHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class MultiblockFluidStorage extends DynamicMultiblockPart implements BlockInterfaces.IWrencheable
{
	private static final int CAPACITY_PER_PART = 10000;
	private final FluidSidedStorage handler;

	public MultiblockFluidStorage(BlockPos pos, BlockState blockState)
	{
		super(Registration.BETypeReg.BE_MULTIBLOCK_FLUID_STORAGE.get(), pos, blockState);

		this.handler = new FluidSidedStorage().
				addHolder(FluidStackHolder.newBuilder().
								setCallback(hold -> this.markDirty()).
								setValidator(stack -> true).
								setCapacity(CAPACITY_PER_PART).
								build(),
						BasicSidedStorage.FaceMode.ALL);
	}

	public static @Nullable FluidSidedStorage getHandler(MultiblockFluidStorage be, @Nullable Direction ctx)
	{
		Level level = be.getLevel();
		if (level == null)
			return null;
		if (be.isMaster())
			return be.handler;
		return be.getMasterPos().filter(pos -> BlockHelper.isBlockAvailable(level, pos)).
				flatMap(pos -> BlockHelper.castTileEntity(level, pos, MultiblockFluidStorage.class)).
				filter(MultiblockFluidStorage :: isMaster).
				map(master -> master.handler).
				orElse(null);
	}

	@Override
	protected boolean canMergeConnectedData(List<DynamicMultiblockPart> sources)
	{
		FluidStack fluid = this.handler.getFluidInTank(0);
		long amount = fluid.getAmount();
		for (DynamicMultiblockPart source : sources)
			if (source != this && source instanceof MultiblockFluidStorage storage)
			{
				FluidStack other = storage.handler.getFluidInTank(0);
				if (other.isEmpty())
					continue;
				if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, other))
					return false;
				fluid = other;
				amount += other.getAmount();
			}
		return amount <= Integer.MAX_VALUE;
	}

	@Override
	protected void transferRequiredData(DynamicMultiblockPart target)
	{
		if (target == this || !(target instanceof MultiblockFluidStorage storage))
			return;

		FluidStack fluid = this.handler.getFluidInTank(0);
		if (!fluid.isEmpty())
		{
			storage.fillPreservingOverflow(fluid);
			this.handler.drain(fluid, IFluidHandler.FluidAction.EXECUTE);
		}
	}

	@Override
	protected void distributeRequiredData(List<DynamicMultiblockPart> targets)
	{
		FluidStack fluid = this.handler.getFluidInTank(0);
		if (fluid.isEmpty())
			return;

		List<MultiblockFluidStorage> storages = targets.stream().
				filter(MultiblockFluidStorage.class :: isInstance).
				map(MultiblockFluidStorage.class :: cast).
				toList();
		int totalCapacity = storages.stream().mapToInt(storage -> storage.handler.getTankCapacity(0)).sum();
		if (totalCapacity == 0)
			return;

		this.handler.drain(fluid, IFluidHandler.FluidAction.EXECUTE);
		int remaining = fluid.getAmount();
		for (MultiblockFluidStorage storage : storages)
		{
			int share = (int)((long)fluid.getAmount() * storage.handler.getTankCapacity(0) / totalCapacity);
			remaining -= storage.handler.fill(fluid.copyWithAmount(share), IFluidHandler.FluidAction.EXECUTE);
		}
		for (MultiblockFluidStorage storage : storages)
		{
			if (remaining == 0)
				break;
			remaining -= storage.handler.fill(fluid.copyWithAmount(remaining), IFluidHandler.FluidAction.EXECUTE);
		}
		if (remaining > 0)
			storages.getFirst().fillPreservingOverflow(fluid.copyWithAmount(remaining));
	}

	private void fillPreservingOverflow(FluidStack fluid)
	{
		int capacity = this.handler.getTankCapacity(0);
		int required = this.handler.getFluidInTank(0).getAmount() + fluid.getAmount();
		if (required > capacity)
		{
			this.handler.setTankCapacity(0, required, true);
			this.handler.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
			this.handler.setTankCapacity(0, capacity, true);
		}
		else
			this.handler.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
	}

	@Override
	protected void updateCapabilities()
	{
		this.handler.setTankCapacity(0, CAPACITY_PER_PART * getFormedParts().size(), true);
	}

	@Override
	protected void firstTick()
	{
		if (this.level != null && this.level.isClientSide())
			FluidLevelAnimator.registerBlockEntity(this.level, getBlockPos());
	}

	@Override
	public void setRemoved()
	{
		if (this.level != null && this.level.isClientSide())
			FluidLevelAnimator.removeBlockEntity(this.level, getBlockPos());
		super.setRemoved();
	}

	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.readCustomTag(tag, registries, descrPacket);
		if (tag.contains(Database.Capabilities.Fluids.HANDLER))
			this.handler.deserializeNBT(registries, tag.getCompound(Database.Capabilities.Fluids.HANDLER));
	}

	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.writeCustomTag(tag, registries, descrPacket);
		if (this.isMaster() || !this.handler.getFluidInTank(0).isEmpty())
			tag.put(Database.Capabilities.Fluids.HANDLER, this.handler.serializeNBT(registries));
	}

	@Override
	public InteractionResult onUsed(ItemStack stack, UseOnContext ctx)
	{
		Player player = ctx.getPlayer();

		if (player != null)
		{
			if (player.isCrouching())
			{
				Level level = ctx.getLevel();
				if (level.isClientSide())
					return InteractionResult.SUCCESS;

				List<Vec3> positions = stack.has(Registration.DataComponentsReg.FLUID_TRANSMIT_DATA)
						? stack.get(Registration.DataComponentsReg.FLUID_TRANSMIT_DATA)
						: new ArrayList<>();
				if (positions == null)
					positions = new ArrayList<>();
				while (positions.size() <= 1)
					positions.add(Vec3.ZERO);

				if (positions.getFirst() == Vec3.ZERO)
					positions.set(0, getMasterPos().orElse(BlockPos.ZERO).getBottomCenter());
				else
					positions.set(1, getMasterPos().orElse(BlockPos.ZERO).getBottomCenter());
				stack.set(Registration.DataComponentsReg.FLUID_TRANSMIT_DATA, positions);
				return InteractionResult.SUCCESS;
			}
		}
		return InteractionResult.PASS;
	}
}
