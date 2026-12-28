/**
 * @author ArcAnc
 * Created at: 18.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.block_entity;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.ControllerState;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class BioBallisticOrganBlockEntity extends BioBaseBlockEntity implements PAnimatable<BioBallisticOrganBlockEntity>
{
	public static final PRawAnimation LAUNCHER_IDLE = PRawAnimation.begin().thenLoop("animation.ballistic_sender.idle").build();
	public static final PRawAnimation RECEIVER_IDLE = PRawAnimation.begin().thenLoop("animation.ballistic_receiver.idle").build();
	public static final int CHARGE_TICKS = 24;
	public static final String ANIMATION_CONTROLLER = "ballistic";
	private static final int FIRE_TICKS = 6;
	private static final int CATCH_TICKS = 8;
	private static final int DIGEST_TICKS = 20;
	private static final int RECOVER_TICKS = 13;
	private static final PRawAnimation CHARGE = PRawAnimation.begin().thenHold("animation.ballistic_sender.charge").build();
	private static final PRawAnimation FIRE = PRawAnimation.begin().thenHold("animation.ballistic_sender.fire").build();
	private static final PRawAnimation RECOIL = PRawAnimation.begin().thenHold("animation.ballistic_sender.recover").build();
	private static final PRawAnimation CATCH = PRawAnimation.begin().thenHold("animation.ballistic_receiver.catch").build();
	private static final PRawAnimation DIGEST = PRawAnimation.begin().thenHold("animation.ballistic_receiver.digest").build();
	private static final PRawAnimation RECOVER = PRawAnimation.begin().thenHold("animation.ballistic_receiver.recover").build();
	private static final AnimationSample LAUNCHER_REST = new AnimationSample(LAUNCHER_IDLE, -1);
	private static final AnimationSample RECEIVER_REST = new AnimationSample(RECEIVER_IDLE, -1);
	private final PAnimationManager<BioBallisticOrganBlockEntity> manager = PLibHelper.createManager(this);
	private Optional<UUID> owner = Optional.empty();
	private Activity activity = Activity.IDLE;
	private long animationStart;
	private @Nullable Aim lastShotAim;
	private @Nullable Aim chargeStartAim;
	private @Nullable Aim chargeTargetAim;

	public BioBallisticOrganBlockEntity(BlockPos pos, BlockState state)
	{
		super(Registration.BETypeReg.BE_BALLISTIC_ORGAN.get(), pos, state);
	}

	public Optional<UUID> owner()
	{
		return this.owner;
	}

	public void setOwner(UUID owner)
	{
		this.owner = Optional.of(owner);
		setChanged();
	}

	public boolean isLauncher()
	{
		return getBlockState().getBlock() instanceof BioBallisticLauncherBlock;
	}

	public static void registerCapabilities(RegisterCapabilitiesEvent event)
	{
		BlockEntityType<BioBallisticOrganBlockEntity> type = Registration.BETypeReg.BE_BALLISTIC_ORGAN.get();
		event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, BioBallisticOrganBlockEntity :: getItemHandler);
		event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, BioBallisticOrganBlockEntity :: getFluidHandler);
	}

	private @Nullable IItemHandler getItemHandler(@Nullable Direction side)
	{
		return getLevel() instanceof ServerLevel level ? new ItemPort(BallisticNetwork.get(level), getBlockPos(), isLauncher()) : null;
	}

	private @Nullable IFluidHandler getFluidHandler(@Nullable Direction side)
	{
		return getLevel() instanceof ServerLevel level ? new FluidPort(BallisticNetwork.get(level), getBlockPos(), isLauncher()) : null;
	}

	public void aim(Vec3 velocity)
	{
		this.lastShotAim = Aim.fromVelocity(velocity);
		setChanged();
		if (this.level instanceof ServerLevel server)
			server.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	public void charge(Vec3 velocity)
	{
		this.chargeStartAim = this.activity == Activity.CHARGE ? this.chargeTargetAim : this.lastShotAim;
		this.chargeTargetAim = Aim.fromVelocity(velocity);
		setActivity(Activity.CHARGE);
	}

	public void fire(Vec3 velocity)
	{
		this.lastShotAim = Aim.fromVelocity(velocity);
		this.chargeStartAim = null;
		this.chargeTargetAim = null;
		setActivity(Activity.FIRE);
	}

	public void catchCapsule()
	{
		setActivity(Activity.CATCH);
	}

	public void stopCharging()
	{
		if (this.activity != Activity.CHARGE)
			return;
		this.chargeStartAim = null;
		this.chargeTargetAim = null;
		setActivity(Activity.IDLE);
	}

	public boolean recovering()
	{
		return this.activity == Activity.FIRE && animationAge(0) < FIRE_TICKS + RECOVER_TICKS;
	}

	private void setActivity(Activity activity)
	{
		if (!(getLevel() instanceof ServerLevel level))
			return;
		this.activity = activity;
		this.animationStart = level.getGameTime();
		if (activity == Activity.FIRE)
			setChanged();
		else
			level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	private float animationAge(float partialTick)
	{
		return getLevel() == null ? 0 : Math.max(0, getLevel().getGameTime() - this.animationStart + partialTick);
	}

	public @Nullable Aim aimStart()
	{
		return this.activity == Activity.CHARGE ? this.chargeStartAim : this.lastShotAim;
	}

	public @Nullable Aim aimTarget()
	{
		return this.chargeTargetAim;
	}

	public float aimProgress(float partialTick)
	{
		float weight = Mth.clamp(animationAge(partialTick) / (CHARGE_TICKS / 2f), 0, 1);
		return weight * weight * (3 - 2 * weight);
	}

	public AnimationSample animation(float partialTick)
	{
		float age = animationAge(partialTick);
		BioBallisticOrganBlockEntity.AnimationSample idle = isLauncher() ? LAUNCHER_REST : RECEIVER_REST;
		return switch (this.activity)
		{
			case CHARGE -> new AnimationSample(CHARGE, age);
			case FIRE ->
			{
				if (age < FIRE_TICKS)
					yield new AnimationSample(FIRE, age);
				float recoveryAge = age - FIRE_TICKS;
				yield recoveryAge < RECOVER_TICKS ? new AnimationSample(RECOIL, recoveryAge) : idle;
			}
			case CATCH ->
			{
				if (age < CATCH_TICKS)
					yield new AnimationSample(CATCH, age);
				float digestAge = age - CATCH_TICKS;
				if (digestAge < DIGEST_TICKS)
					yield new AnimationSample(DIGEST, digestAge);
				float recoveryAge = digestAge - DIGEST_TICKS;
				yield recoveryAge < RECOVER_TICKS ? new AnimationSample(RECOVER, recoveryAge) : idle;
			}
			case IDLE -> idle;
		};
	}

	@Override
	public PAnimationManager<BioBallisticOrganBlockEntity> getAnimationManager(AnimManagerKey key)
	{
		return this.manager;
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<BioBallisticOrganBlockEntity> registrar)
	{
		registrar.add(ANIMATION_CONTROLLER, () -> state ->
		{
			state.controller().play(animation(0).clip());
			return ControllerState.PLAY;
		});
	}

	@Override
	protected void firstTick()
	{
	}

	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		if (!descrPacket)
			this.owner = tag.hasUUID("owner") ? Optional.of(tag.getUUID("owner")) : Optional.empty();
		this.lastShotAim = Aim.read(tag, "last_shot_aim");
		if (!descrPacket)
			return;
		int activity = tag.getInt("activity");
		this.activity = activity >= 0 && activity < Activity.VALUES.length ? Activity.VALUES[activity] : Activity.IDLE;
		this.animationStart = tag.getLong("animation_start");
		this.chargeStartAim = Aim.read(tag, "charge_start_aim");
		this.chargeTargetAim = Aim.read(tag, "charge_target_aim");
	}

	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		if (!descrPacket)
			this.owner.ifPresent(id -> tag.putUUID("owner", id));
		if (this.lastShotAim != null)
			tag.put("last_shot_aim", this.lastShotAim.save());
		if (!descrPacket)
			return;
		tag.putInt("activity", this.activity.ordinal());
		tag.putLong("animation_start", this.animationStart);
		if (this.chargeStartAim != null)
			tag.put("charge_start_aim", this.chargeStartAim.save());
		if (this.chargeTargetAim != null)
			tag.put("charge_target_aim", this.chargeTargetAim.save());
	}

	public record Aim(float yaw, float pitch)
	{
		public static Aim fromVelocity(Vec3 velocity)
		{
			return new Aim((float)Math.atan2(-velocity.x, -velocity.z),
					(float)-Math.atan2(velocity.horizontalDistance(), velocity.y));
		}

		private static @Nullable Aim read(CompoundTag tag, String key)
		{
			if (!tag.contains(key, Tag.TAG_COMPOUND))
				return null;
			CompoundTag angles = tag.getCompound(key);
			float yaw = angles.getFloat("yaw");
			float pitch = angles.getFloat("pitch");
			return Float.isFinite(yaw) && Float.isFinite(pitch) ? new Aim(yaw, pitch) : null;
		}

		private CompoundTag save()
		{
			CompoundTag angles = new CompoundTag();
			angles.putFloat("yaw", this.yaw);
			angles.putFloat("pitch", this.pitch);
			return angles;
		}
	}

	public record AnimationSample(PRawAnimation clip, float tick)
	{
	}

	private enum Activity
	{
		IDLE, CHARGE, FIRE, CATCH;

		private static final Activity[] VALUES = values();
	}

	private record ItemPort(BallisticNetwork network, BlockPos pos, boolean launcher) implements IItemHandler
	{
		@Override
		public int getSlots()
		{
			return 1;
		}

		@Override
		public ItemStack getStackInSlot(int slot)
		{
			if (slot != 0 || !this.network.live(this.pos, this.launcher))
				return ItemStack.EMPTY;
			return this.network.organ(this.pos).items().filter(StackResources.Item.class :: isInstance).
					map(StackResources.Item.class :: cast).map(StackResources.Item :: stack).orElse(ItemStack.EMPTY);
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
		{
			if (!isItemValid(slot, stack) || !this.network.live(this.pos, this.launcher))
				return stack;
			int count = Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), getSlotLimit(slot)));
			StackResources.Item portion = new StackResources.Item(stack.copyWithCount(count));
			int inserted = this.network.insert(this.pos, portion, simulate, false);
			return stack.copyWithCount(stack.getCount() - inserted);
		}

		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate)
		{
			if (slot != 0 || amount <= 0 || this.launcher || !this.network.live(this.pos, false))
				return ItemStack.EMPTY;
			return this.network.extract(this.pos, false, amount, simulate).filter(StackResources.Item.class :: isInstance).
					map(StackResources.Item.class :: cast).map(StackResources.Item :: stack).orElse(ItemStack.EMPTY);
		}

		@Override
		public int getSlotLimit(int slot)
		{
			return slot == 0 ? BallisticNetwork.ITEM_LIMIT : 0;
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack)
		{
			return slot == 0 && this.launcher && !stack.isEmpty();
		}
	}

	private record FluidPort(BallisticNetwork network, BlockPos pos, boolean launcher) implements IFluidHandler
	{
		@Override
		public int getTanks()
		{
			return 1;
		}

		@Override
		public FluidStack getFluidInTank(int tank)
		{
			if (tank != 0 || !this.network.live(this.pos, this.launcher))
				return FluidStack.EMPTY;
			return this.network.organ(this.pos).fluid().filter(StackResources.Fluid.class :: isInstance).
					map(StackResources.Fluid.class :: cast).map(StackResources.Fluid :: stack).orElse(FluidStack.EMPTY);
		}

		@Override
		public int getTankCapacity(int tank)
		{
			return tank == 0 ? BallisticNetwork.FLUID_LIMIT : 0;
		}

		@Override
		public boolean isFluidValid(int tank, FluidStack stack)
		{
			return tank == 0 && this.launcher && !stack.isEmpty();
		}

		@Override
		public int fill(FluidStack stack, FluidAction action)
		{
			if (!isFluidValid(0, stack) || !this.network.live(this.pos, this.launcher))
				return 0;
			FluidStack fluid = stack.copyWithAmount(Math.min(stack.getAmount(), BallisticNetwork.FLUID_LIMIT));
			return this.network.insert(this.pos, new StackResources.Fluid(fluid), action.simulate(), false);
		}

		@Override
		public FluidStack drain(FluidStack stack, FluidAction action)
		{
			return FluidStack.isSameFluidSameComponents(stack, getFluidInTank(0)) ? drain(stack.getAmount(), action) : FluidStack.EMPTY;
		}

		@Override
		public FluidStack drain(int amount, FluidAction action)
		{
			if (amount <= 0 || this.launcher || !this.network.live(this.pos, false))
				return FluidStack.EMPTY;
			return this.network.extract(this.pos, true, amount, action.simulate()).
					filter(StackResources.Fluid.class :: isInstance).
					map(StackResources.Fluid.class :: cast).
					map(StackResources.Fluid :: stack).
					orElse(FluidStack.EMPTY);
		}
	}
}
