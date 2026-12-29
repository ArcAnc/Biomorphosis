/**
 * @author ArcAnc
 * Created at: 29.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** One simulated offer, one actual debit, and an independently limited return. */
@EventBusSubscriber(modid = Database.MOD_ID)
public final class TransferFixture implements AutoCloseable
{
	public enum Change
	{
		SHORT, VARIANT, COMPONENTS, DISAPPEAR
	}

	private static final Map<GlobalPos, TransferFixture> ACTIVE = new HashMap<>();
	private final GlobalPos block;
	private final Change change;
	private final boolean liquid;
	private final ItemsHandler items = new ItemsHandler();
	private final FluidsHandler fluids = new FluidsHandler();
	private boolean available = true;
	private boolean extracted;
	private Optional<Runnable> onInsert = Optional.empty();
	private int accepted;
	private int limit;

	public static List<CompoundTag> damaged(CompoundTag valid, String key)
	{
		CompoundTag unknown = valid.copy();
		unknown.putInt("format", 99);
		CompoundTag duplicate = valid.copy();
		duplicate.getList(key, Tag.TAG_COMPOUND).add(valid.getList(key, Tag.TAG_COMPOUND).getCompound(0).copy());
		CompoundTag malformed = valid.copy();
		malformed.getList(key, Tag.TAG_COMPOUND).add(new CompoundTag());
		return List.of(unknown, duplicate, malformed);
	}

	@SubscribeEvent
	public static void register(RegisterCapabilitiesEvent event)
	{
		event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) ->
		{
			TransferFixture fixture = ACTIVE.get(GlobalPos.of(level.dimension(), pos));
			return fixture != null && fixture.available && !fixture.liquid ? fixture.items : null;
		}, Blocks.LAPIS_BLOCK);
		event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) ->
		{
			TransferFixture fixture = ACTIVE.get(GlobalPos.of(level.dimension(), pos));
			return fixture != null && fixture.available && fixture.liquid ? fixture.fluids : null;
		}, Blocks.LAPIS_BLOCK);
	}

	public TransferFixture(ServerLevel level, BlockPos pos, boolean liquid, Change change, int limit)
	{
		this.block = GlobalPos.of(level.dimension(), pos);
		this.liquid = liquid;
		this.change = change;
		this.limit = limit;
		level.setBlockAndUpdate(pos, Blocks.LAPIS_BLOCK.defaultBlockState());
		ACTIVE.put(this.block, this);
	}

	@Override
	public void close()
	{
		ACTIVE.remove(this.block, this);
	}

	public BlockTransportEndpoint endpoint(Direction side)
	{
		return this.liquid ? BlockTransportEndpoint.fluids(this.block, side) : BlockTransportEndpoint.items(this.block, side);
	}

	public void checkRecovery(GameTestHelper test, TransportCargo cargo, BlockTransportEndpoint source,
							  BiPredicate<UUID, TransportEndpoint> recover, Function<UUID, Optional<TransportCargo>> lookup)
	{
		this.limit = 0;
		test.assertTrue(!recover.test(cargo.id(), source) && lookup.apply(cargo.id()).orElseThrow() == cargo,
				"Refused recovery changed the ledger");
		this.limit = 1;
		this.onInsert = Optional.of(() -> test.assertTrue(!recover.test(cargo.id(), source), "Handler recovered the same cargo twice"));
		test.assertTrue(recover.test(cargo.id(), source), "Partial recovery failed");
		TransportCargo rest = lookup.apply(cargo.id()).orElseThrow();
		test.assertTrue(rest.origin().equals(cargo.origin()) && rest.resource().sameVariant(cargo.resource()) &&
				rest.resource().amount() == cargo.resource().amount() - 1 && rest.resource().amount() + balance() == 8,
				"Wrong partial recovery balance");
		this.limit = 8;
		test.assertTrue(recover.test(cargo.id(), source) && !recover.test(cargo.id(), source) &&
				balance() == 8, "Repeated recovery or missing remainder");
	}

	public int balance()
	{
		return 8 - (this.extracted ? actual().amount() : 0) + this.accepted;
	}

	public TransportResource actual()
	{
		int quantity = this.change == Change.SHORT ? 3 : 8;
		if (this.liquid)
		{
			FluidStack stack = new FluidStack(this.change == Change.VARIANT ? Fluids.LAVA : Fluids.WATER, quantity);
			if (this.change == Change.COMPONENTS)
				stack.set(DataComponents.CUSTOM_NAME, Component.literal("Changed"));
			return new StackResources.Fluid(stack);
		}
		ItemStack stack = new ItemStack(this.change == Change.VARIANT ? Items.EMERALD : Items.DIAMOND, quantity);
		if (this.change == Change.COMPONENTS)
			stack.set(DataComponents.CUSTOM_NAME, Component.literal("Changed"));
		return new StackResources.Item(stack);
	}

	private int accept(TransportResource resource, boolean simulate)
	{
		if (simulate)
			return resource.amount();
		if (!actual().sameVariant(resource))
			throw new AssertionError("Returned a different resource");
		Optional<Runnable> callback = this.onInsert;
		this.onInsert = Optional.empty();
		callback.ifPresent(Runnable :: run);
		int count = Math.min(resource.amount(), this.limit);
		this.accepted += count;
		return count;
	}

	private final class ItemsHandler extends ItemStackHandler
	{
		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate)
		{
			if (extracted || !available || amount <= 0)
				return ItemStack.EMPTY;
			if (simulate)
			{
				available = change != Change.DISAPPEAR;
				return new ItemStack(Items.DIAMOND, Math.min(amount, 8));
			}
			extracted = true;
			return ((StackResources.Item)actual()).stack();
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
		{
			return stack.copyWithCount(stack.getCount() - accept(new StackResources.Item(stack), simulate));
		}
	}

	private final class FluidsHandler extends FluidTank
	{
		private FluidsHandler()
		{
			super(1000);
		}

		@Override
		public FluidStack getFluidInTank(int tank)
		{
			return extracted ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, 8);
		}

		@Override
		public FluidStack drain(FluidStack request, FluidAction action)
		{
			if (extracted || !available || request.isEmpty())
				return FluidStack.EMPTY;
			if (action.simulate())
			{
				available = change != Change.DISAPPEAR;
				return new FluidStack(Fluids.WATER, Math.min(request.getAmount(), 8));
			}
			extracted = true;
			return ((StackResources.Fluid)actual()).stack();
		}

		@Override
		public int fill(FluidStack stack, FluidAction action)
		{
			return accept(new StackResources.Fluid(stack), action.simulate());
		}
	}
}
