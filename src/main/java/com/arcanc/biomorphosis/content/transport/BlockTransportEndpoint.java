/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.content.block.block_entity.BioSidedAccessBlockEntity;
import com.arcanc.biomorphosis.util.helper.FluidHelper;
import com.arcanc.biomorphosis.util.inventory.BasicSidedStorage.FaceMode;
import com.arcanc.biomorphosis.util.inventory.fluid.FluidSidedStorage;
import com.arcanc.biomorphosis.util.inventory.item.ItemStackSidedStorage;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

public record BlockTransportEndpoint(GlobalPos block, Direction side, BlockAdapter<?> adapter) implements TransportEndpoint
{
	public static BlockTransportEndpoint items(GlobalPos block, Direction side)
	{
		return new BlockTransportEndpoint(block, side, TransportRegistries.BLOCK_ITEM.get());
	}

	public static BlockTransportEndpoint fluids(GlobalPos block, Direction side)
	{
		return new BlockTransportEndpoint(block, side, TransportRegistries.BLOCK_FLUID.get());
	}

	/** Compares the physical attachment face regardless of the storage adapter. */
	public boolean sameFace(BlockTransportEndpoint other)
	{
		return this.block.equals(other.block) && this.side == other.side;
	}

	@Override
	public TransportLocation connection()
	{
		Vec3 position = Vec3.atCenterOf(this.block.pos()).add(Vec3.atLowerCornerOf(this.side.getNormal()).scale(0.5));
		return new TransportLocation(this.block.dimension(), position);
	}

	@Override
	public Set<TransportResourceType<?>> resourceTypes()
	{
		return Set.of(this.adapter.resourceType.get());
	}

	private <H> Optional<Access<H>> access(ServerLevel level, BlockAdapter<H> adapter)
	{
		if (!new TransportLocation(this.block.dimension(), Vec3.atCenterOf(this.block.pos())).isAvailable(level))
			return Optional.empty();
		var blockEntity = level.getBlockEntity(this.block.pos());
		FaceMode mode = blockEntity instanceof BioSidedAccessBlockEntity sided ?
				sided.getFaceModeForDirection(this.side) : FaceMode.ALL;
		if (mode == FaceMode.INTERNAL || mode == FaceMode.BLOCKED)
			return Optional.empty();
		return adapter.handler(level, this).
				map(handler -> new Access<>(handler, mode == FaceMode.ALL || mode == FaceMode.INPUT,
						mode == FaceMode.ALL || mode == FaceMode.OUTPUT));
	}

	@Override
	public boolean available(ServerLevel level)
	{
		return access(level, this.adapter).isPresent();
	}

	@Override
	public Optional<TransportResource> extract(ServerLevel level, ResourcePredicate predicate, int limit, Action action)
	{
		if (limit <= 0)
			return Optional.empty();
		return this.adapter.extract(level, this, predicate, limit, action);
	}

	@Override
	public Optional<TransportResource> insert(ServerLevel level, TransportResource resource, Action action)
	{
		if (resource.type() != this.adapter.resourceType.get())
			return Optional.of(resource);
		return this.adapter.insert(level, this, resource, action);
	}

	/** Distinct extractable variants in output order, respecting the same side and batch limit as extraction. */
	public List<TransportResource> variants(ServerLevel level, ResourcePredicate predicate, int limit)
	{
		return limit <= 0 ? List.of() : variants(level, this.adapter, predicate, limit);
	}

	private <H> List<TransportResource> variants(ServerLevel level, BlockAdapter<H> adapter, ResourcePredicate predicate, int limit)
	{
		return access(level, adapter).filter(Access :: output).
				map(access -> adapter.variants(access.handler(), predicate, limit)).orElse(List.of());
	}

	/** Counts visible stock on the selected side, including insert-only receivers. */
	public int stock(ServerLevel level, ResourcePredicate predicate, int limit, boolean input)
	{
		return limit <= 0 ? 0 : this.adapter.stock(level, this, predicate, limit, input);
	}

	public int capacity(ServerLevel level, TransportResource resource, int limit)
	{
		if (limit <= 0 || resource.type() != this.adapter.resourceType.get())
			return 0;
		return this.adapter.capacity(level, this, resource, limit);
	}

	private record Access<H>(H handler, boolean input, boolean output)
	{
	}

	public abstract static class BlockAdapter<H> implements TransportEndpoint.Adapter
	{
		private final Supplier<? extends TransportResourceType<?>> resourceType;
		private final MapCodec<BlockTransportEndpoint> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
				GlobalPos.CODEC.fieldOf("block").forGetter(BlockTransportEndpoint :: block),
				Direction.CODEC.fieldOf("side").forGetter(BlockTransportEndpoint :: side)).
				apply(instance, (block, side) -> new BlockTransportEndpoint(block, side, this)));

		protected BlockAdapter(Supplier<? extends TransportResourceType<?>> resourceType)
		{
			this.resourceType = resourceType;
		}

		@Override
		public MapCodec<BlockTransportEndpoint> codec()
		{
			return this.codec;
		}

		protected abstract Optional<H> handler(ServerLevel level, BlockTransportEndpoint endpoint);

		protected abstract Optional<TransportResource> extract(H handler, ResourcePredicate predicate, int limit, Action action);

		protected List<TransportResource> variants(H handler, ResourcePredicate predicate, int limit)
		{
			return extract(handler, predicate, limit, Action.SIMULATE).stream().toList();
		}

		protected static Predicate<TransportResource> collectVariants(ResourcePredicate predicate, List<TransportResource> variants)
		{
			var groups = new HashMap<ResourceLocation, List<TransportResource>>();
			return candidate ->
			{
				if (!predicate.test(candidate))
					return false;
				var group = groups.computeIfAbsent(candidate.variant(), ignored -> new ArrayList<>());
				if (group.stream().noneMatch(candidate :: sameVariant))
				{
					group.add(candidate);
					variants.add(candidate);
				}
				// Keep scanning after each simulated extraction.
				return false;
			};
		}

		protected abstract Optional<TransportResource> insert(H handler, TransportResource resource, Action action);

		protected int stock(H handler, ResourcePredicate predicate, int limit, FaceMode mode)
		{
			return extract(handler, predicate, limit, Action.SIMULATE).map(TransportResource :: amount).orElse(0);
		}

		protected int capacity(H handler, TransportResource resource, int limit)
		{
			int count = Math.min(limit, resource.maxAmount());
			return count - insert(handler, resource.withAmount(count), Action.SIMULATE).map(TransportResource :: amount).orElse(0);
		}

		private int capacity(ServerLevel level, BlockTransportEndpoint endpoint, TransportResource resource, int limit)
		{
			return endpoint.access(level, this).filter(Access :: input).
					map(access -> capacity(access.handler(), resource, limit)).orElse(0);
		}

		private int stock(ServerLevel level, BlockTransportEndpoint endpoint, ResourcePredicate predicate, int limit, boolean input)
		{
			return endpoint.access(level, this).filter(access -> input ? access.input() : access.output()).
					map(access -> stock(access.handler(), predicate, limit, input ? FaceMode.INPUT : FaceMode.OUTPUT)).
					orElse(0);
		}

		private Optional<TransportResource> extract(ServerLevel level, BlockTransportEndpoint endpoint,
													 ResourcePredicate predicate, int limit, Action action)
		{
			return endpoint.access(level, this).filter(Access :: output).
					flatMap(access -> extract(access.handler(), predicate, limit, action));
		}

		private Optional<TransportResource> insert(ServerLevel level, BlockTransportEndpoint endpoint, TransportResource resource, Action action)
		{
			var access = endpoint.access(level, this).filter(Access :: input);
			return access.isPresent() ? insert(access.get().handler(), resource, action) : Optional.of(resource);
		}
	}

	static final class Items extends BlockAdapter<IItemHandler>
	{
		Items()
		{
			super(TransportRegistries.ITEM);
		}

		@Override
		protected Optional<IItemHandler> handler(ServerLevel level, BlockTransportEndpoint endpoint)
		{
			return Optional.ofNullable(level.getCapability(Capabilities.ItemHandler.BLOCK, endpoint.block.pos(), endpoint.side));
		}

		@Override
		protected Optional<TransportResource> extract(IItemHandler handler, ResourcePredicate predicate, int limit, Action action)
		{
			return find(handler, predicate, limit, action);
		}

		@Override
		protected List<TransportResource> variants(IItemHandler handler, ResourcePredicate predicate, int limit)
		{
			var variants = new ArrayList<TransportResource>();
			find(handler, collectVariants(predicate, variants), limit, Action.SIMULATE);
			return variants;
		}

		private static Optional<TransportResource> find(IItemHandler handler, Predicate<TransportResource> predicate, int limit, Action action)
		{
			int count = Math.min(limit, StackResources.Item.MAX_COUNT);
			if (handler instanceof ItemStackSidedStorage sided)
			{
				for (var holder : sided.getHoldersForAccess(FaceMode.OUTPUT))
				{
					ItemStack simulated = holder.extractItem(count, true);
					if (matches(simulated, predicate))
						return asResource(action.simulates() ? simulated : holder.extractItem(simulated.getCount(), false));
				}
			}
			else
			{
				for (int slot = 0; slot < handler.getSlots(); slot++)
				{
					ItemStack simulated = handler.extractItem(slot, count, true);
					if (matches(simulated, predicate))
						return asResource(action.simulates() ? simulated : handler.extractItem(slot, simulated.getCount(), false));
				}
			}
			return Optional.empty();
		}

		private static boolean matches(ItemStack stack, Predicate<TransportResource> predicate)
		{
			return !stack.isEmpty() && predicate.test(new StackResources.Item(stack));
		}

		private static Optional<TransportResource> asResource(ItemStack stack)
		{
			return stack.isEmpty() ? Optional.empty() : Optional.of(new StackResources.Item(stack));
		}

		@Override
		protected Optional<TransportResource> insert(IItemHandler handler, TransportResource resource, Action action)
		{
			return asResource(insertStack(handler, ((StackResources.Item) resource).stack(), action));
		}

		@Override
		protected int capacity(IItemHandler handler, TransportResource resource, int limit)
		{
			ItemStack stack = ((StackResources.Item)resource).stack().copyWithCount(limit);
			return limit - insertStack(handler, stack, Action.SIMULATE).getCount();
		}

		private ItemStack insertStack(IItemHandler handler, ItemStack remaining, Action action)
		{
			if (handler instanceof ItemStackSidedStorage sided)
				return sided.insert(FaceMode.INPUT, remaining, action.simulates());
			for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++)
				remaining = handler.insertItem(slot, remaining, action.simulates());
			return remaining;
		}

		@Override
		protected int stock(IItemHandler handler, ResourcePredicate predicate, int limit, FaceMode mode)
		{
			int count = 0;
			for (int slot = 0; slot < handler.getSlots() && count < limit; slot++)
			{
				ItemStack stack = handler instanceof ItemStackSidedStorage sided ? sided.getValueAtId(mode, slot) : handler.getStackInSlot(slot);
				if (matches(stack.copyWithCount(Math.min(stack.getCount(), StackResources.Item.MAX_COUNT)), predicate))
					count += Math.min(stack.getCount(), limit - count);
			}
			return count;
		}
	}

	static final class Fluids extends BlockAdapter<IFluidHandler>
	{
		Fluids()
		{
			super(TransportRegistries.FLUID);
		}

		@Override
		protected Optional<IFluidHandler> handler(ServerLevel level, BlockTransportEndpoint endpoint)
		{
			return FluidHelper.getFluidHandler(level, endpoint.block.pos(), endpoint.side);
		}

		@Override
		protected Optional<TransportResource> extract(IFluidHandler handler, ResourcePredicate predicate, int limit, Action action)
		{
			return find(handler, predicate, limit, action);
		}

		@Override
		protected List<TransportResource> variants(IFluidHandler handler, ResourcePredicate predicate, int limit)
		{
			var variants = new ArrayList<TransportResource>();
			find(handler, collectVariants(predicate, variants), limit, Action.SIMULATE);
			return variants;
		}

		private static Optional<TransportResource> find(IFluidHandler handler, Predicate<TransportResource> predicate, int limit, Action action)
		{
			if (handler instanceof FluidSidedStorage sided)
			{
				for (var tank : sided.getHoldersForAccess(FaceMode.OUTPUT))
				{
					var resource = extractVariant(handler, tank.getFluid(), predicate, limit, action);
					if (resource.isPresent())
						return resource;
				}
			}
			else
			{
				for (int tank = 0; tank < handler.getTanks(); tank++)
				{
					var resource = extractVariant(handler, handler.getFluidInTank(tank), predicate, limit, action);
					if (resource.isPresent())
						return resource;
				}
			}
			return Optional.empty();
		}

		private static Optional<TransportResource> extractVariant(IFluidHandler handler, FluidStack candidate,
																   Predicate<TransportResource> predicate, int limit, Action action)
		{
			if (candidate.isEmpty())
				return Optional.empty();
			FluidStack requested = candidate.copyWithAmount(limit);
			FluidStack simulated = drain(handler, requested, Action.SIMULATE);
			if (simulated.isEmpty() || !predicate.test(new StackResources.Fluid(simulated)))
				return Optional.empty();
			FluidStack drained = action.simulates() ? simulated : drain(handler, simulated.copy(), Action.EXECUTE);
			return drained.isEmpty() ? Optional.empty() : Optional.of(new StackResources.Fluid(drained));
		}

		private static FluidStack drain(IFluidHandler handler, FluidStack stack, Action action)
		{
			return handler instanceof FluidSidedStorage sided ? sided.extract(FaceMode.OUTPUT, stack, action.simulates()) :
					handler.drain(stack, action.simulates() ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
		}

		@Override
		protected Optional<TransportResource> insert(IFluidHandler handler, TransportResource resource, Action action)
		{
			FluidStack stack = ((StackResources.Fluid) resource).stack();
			int inserted = handler instanceof FluidSidedStorage sided ?
					sided.insert(FaceMode.INPUT, stack, action.simulates()).getAmount() :
					handler.fill(stack, action.simulates() ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
			return resource.reducedBy(inserted);
		}

		@Override
		protected int stock(IFluidHandler handler, ResourcePredicate predicate, int limit, FaceMode mode)
		{
			int count = 0;
			for (int tank = 0; tank < handler.getTanks() && count < limit; tank++)
			{
				FluidStack stack = handler instanceof FluidSidedStorage sided ? sided.getValueAtId(mode, tank) : handler.getFluidInTank(tank);
				if (!stack.isEmpty() && predicate.test(new StackResources.Fluid(stack)))
					count += Math.min(stack.getAmount(), limit - count);
			}
			return count;
		}
	}
}
