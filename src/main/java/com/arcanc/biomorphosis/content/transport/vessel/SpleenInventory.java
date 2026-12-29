/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.transport.CargoRecovery;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public record SpleenInventory(ServerLevel level, TrophicNodeObject node) implements IItemHandler, IFluidHandler
{
	private static final int RANGE = 48;

	public boolean accessible(Player player)
	{
		return player.getUUID().equals(this.node.owner()) || player.hasPermissions(2);
	}

	public boolean valid()
	{
		return this.node.induction().isPresent() && WorldObjectManager.get(this.level).find(this.node.id()).
				filter(snapshot -> snapshot.object() == this.node).isPresent();
	}

	private static boolean belongs(WorldObjectManager objects, UUID id, TransportCargo cargo)
	{
		return objects.find(id).filter(snapshot -> snapshot.object() instanceof TrophicNodeObject node &&
				node.induction().isPresent() && cargo.origin().owner().filter(node.owner() :: equals).isPresent()).isPresent();
	}

	/** A physical slot is shared by the two transport ledgers. */
	public static boolean canStore(ServerLevel level, UUID node, int slot, TransportCargo cargo)
	{
		return belongs(WorldObjectManager.get(level), node, cargo) &&
				PeristalticNetwork.get(level).spleens().available(node, slot, cargo.id()) &&
				BallisticNetwork.get(level).spleens().available(node, slot, cargo.id());
	}

	/** The node and the transport ledger can come from different saves after a crash. */
	public static void reconcile(ServerLevel level, CargoRecovery storage, Consumer<UUID> release)
	{
		if (storage.size() == 0)
			return;
		WorldObjectManager objects = WorldObjectManager.get(level);
		if (objects.writable())
			for (CargoRecovery.Entry entry : storage.save())
				if (!belongs(objects, entry.node(), entry.cargo()))
					release.accept(entry.node());
	}

	public void collect(boolean ballisticFirst)
	{
		if (!valid() || !this.level.hasChunkAt(this.node.attachment().block()))
			return;
		for (int slot = 0; slot < CargoRecovery.SLOTS; slot++)
			if (storage(slot) == null)
			{
				if (!collect(this.level, slot, ballisticFirst))
					collect(this.level, slot, !ballisticFirst);
				return;
			}
	}

	private boolean collect(ServerLevel server, int slot, boolean ballistic)
	{
		PeristalticNetwork vessels = PeristalticNetwork.get(server);
		BallisticNetwork flights = BallisticNetwork.get(server);
		CargoRecovery storage = ballistic ? flights.spleens() : vessels.spleens();
		for (TransportCargo cargo : storage.candidates(server.getGameTime(), this.node.owner(), ballistic ? flights :: held : vessels :: heldCargo))
		{
			if (!this.node.owner().equals(cargo.origin().owner().orElse(null)) ||
					!(cargo.resource() instanceof StackResources.Item || cargo.resource() instanceof StackResources.Fluid))
				continue;
			if (!near(server, cargo.position()) && !near(server, cargo.origin().position()) &&
					(ballistic || !vessels.connectedToSource(this.node.id(), cargo)))
				continue;
			if (ballistic ? flights.storeInSpleen(this.node.id(), slot, cargo) : vessels.storeInSpleen(this.node.id(), slot, cargo))
				return true;
		}
		return false;
	}

	private boolean near(ServerLevel server, TransportLocation location)
	{
		return location.dimension().equals(server.dimension()) &&
				location.position().distanceToSqr(this.node.center()) <= RANGE * RANGE;
	}

	private @Nullable CargoRecovery storage(int slot)
	{
		if (!valid() || slot < 0 || slot >= CargoRecovery.SLOTS)
			return null;
		CargoRecovery vessels = PeristalticNetwork.get(this.level).spleens();
		if (vessels.get(this.node.id(), slot) != null)
			return vessels;
		CargoRecovery flights = BallisticNetwork.get(this.level).spleens();
		return flights.get(this.node.id(), slot) == null ? null : flights;
	}

	public @Nullable TransportResource resource(int slot)
	{
		CargoRecovery storage = storage(slot);
		TransportCargo cargo = storage == null ? null : storage.get(this.node.id(), slot);
		return cargo != null && this.node.owner().equals(cargo.origin().owner().orElse(null)) ? cargo.resource() : null;
	}

	private Optional<TransportResource> take(int slot, int amount, boolean simulate)
	{
		CargoRecovery storage = storage(slot);
		if (storage == null)
			return Optional.empty();
		return storage.extract(this.node.id(), slot, this.node.owner(), amount, simulate);
	}

	public int occupied()
	{
		int count = 0;
		for (int slot = 0; slot < CargoRecovery.SLOTS; slot++)
			if (resource(slot) != null)
				count++;
		return count;
	}

	public boolean withdrawFluid(int slot, FluidStack requested)
	{
		FluidStack stored = getFluidInTank(slot);
		return !requested.isEmpty() && requested.getAmount() <= stored.getAmount() &&
				FluidStack.isSameFluidSameComponents(stored, requested) && take(slot, requested.getAmount(), false).isPresent();
	}

	@Override
	public int getSlots()
	{
		return CargoRecovery.SLOTS;
	}

	@Override
	public ItemStack getStackInSlot(int slot)
	{
		return resource(slot) instanceof StackResources.Item item ? item.stack() : ItemStack.EMPTY;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
	{
		return stack;
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate)
	{
		if (!(resource(slot) instanceof StackResources.Item))
			return ItemStack.EMPTY;
		return take(slot, amount, simulate).map(value -> ((StackResources.Item)value).stack()).orElse(ItemStack.EMPTY);
	}

	@Override
	public int getSlotLimit(int slot)
	{
		return 99;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack)
	{
		return false;
	}

	@Override
	public int getTanks()
	{
		return CargoRecovery.SLOTS;
	}

	@Override
	public FluidStack getFluidInTank(int tank)
	{
		return resource(tank) instanceof StackResources.Fluid fluid ? fluid.stack() : FluidStack.EMPTY;
	}

	@Override
	public int getTankCapacity(int tank)
	{
		return resource(tank) instanceof StackResources.Fluid fluid ? fluid.amount() : 0;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack)
	{
		return false;
	}

	@Override
	public int fill(FluidStack stack, FluidAction action)
	{
		return 0;
	}

	@Override
	public FluidStack drain(FluidStack requested, FluidAction action)
	{
		if (requested.isEmpty())
			return FluidStack.EMPTY;
		int drained = 0;
		for (int slot = 0; slot < getTanks() && drained < requested.getAmount(); slot++)
			if (FluidStack.isSameFluidSameComponents(requested, getFluidInTank(slot)))
				drained += take(slot, requested.getAmount() - drained, action.simulate()).map(TransportResource :: amount).orElse(0);
		return requested.copyWithAmount(drained);
	}

	@Override
	public FluidStack drain(int amount, FluidAction action)
	{
		if (amount > 0)
			for (int slot = 0; slot < getTanks(); slot++)
			{
				FluidStack stack = getFluidInTank(slot);
				if (!stack.isEmpty())
					return drain(stack.copyWithAmount(amount), action);
			}
		return FluidStack.EMPTY;
	}
}
