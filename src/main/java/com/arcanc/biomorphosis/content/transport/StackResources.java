/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.Optional;

public final class StackResources
{
	private StackResources()
	{
	}

	public static final class Item implements TransportResource
	{
		static final int MAX_COUNT = 99;
		public static final MapCodec<Item> CODEC = ItemStack.STRICT_CODEC.xmap(Item :: new, Item :: stack).fieldOf("stack");
		public static final StreamCodec<RegistryFriendlyByteBuf, Item> STREAM_CODEC = ItemStack.STREAM_CODEC.map(Item :: new, Item :: stack);
		private final ItemStack stack;

		public Item(ItemStack stack)
		{
			if (stack.isEmpty() || stack.getCount() > Math.min(MAX_COUNT, stack.getMaxStackSize()))
				throw new IllegalArgumentException("Invalid transported item count " + stack.getCount());
			this.stack = stack.copy();
		}

		public boolean canPerformAction(ItemAbility ability)
		{
			return this.stack.canPerformAction(ability);
		}

		@Override
		public Component displayName()
		{
			return this.stack.getHoverName();
		}

		public ItemStack stack()
		{
			return this.stack.copy();
		}

		@Override
		public TransportResourceType<Item> type()
		{
			return TransportReg.ITEM.get();
		}

		@Override
		public ResourceLocation variant()
		{
			return BuiltInRegistries.ITEM.getKey(this.stack.getItem());
		}

		@Override
		public int amount()
		{
			return this.stack.getCount();
		}

		@Override
		public int maxAmount()
		{
			return Math.min(MAX_COUNT, this.stack.getMaxStackSize());
		}

		@Override
		public Item withAmount(int amount)
		{
			return new Item(this.stack.copyWithCount(amount));
		}

		@Override
		public boolean sameVariant(TransportResource other)
		{
			return other instanceof Item item && ItemStack.isSameItemSameComponents(this.stack, item.stack);
		}

		@Override
		public boolean isInTag(ResourceLocation tag)
		{
			return this.stack.is(TagKey.create(Registries.ITEM, tag));
		}

		@Override
		public DataComponentMap components()
		{
			return stack().getComponents();
		}

		@Override
		public Optional<TransportResource> withComponents(DataComponentPatch patch)
		{
			ItemStack copy = stack();
			try
			{
				copy.applyComponentsAndValidate(patch);
				return Optional.of(new Item(copy));
			}
			catch (IllegalArgumentException exception)
			{
				return Optional.empty();
			}
		}

		@Override
		public boolean canRelease()
		{
			return true;
		}

		@Override
		public int release(ServerLevel level, TransportLocation location)
		{
			if (!location.isAvailable(level))
				return 0;
			Vec3 position = location.position();
			ItemEntity entity = new ItemEntity(level, position.x, position.y, position.z, stack());
			entity.setDefaultPickUpDelay();
			return level.addFreshEntity(entity) ? amount() : 0;
		}
	}

	public static final class Fluid implements TransportResource
	{
		private static final Codec<FluidStack> STACK_CODEC = FluidStack.CODEC.validate(stack ->
				stack.isEmpty() ? DataResult.error(() -> "Empty transported fluid") : DataResult.success(stack));
		public static final MapCodec<Fluid> CODEC = STACK_CODEC.xmap(Fluid :: new, Fluid :: stack).fieldOf("stack");
		public static final StreamCodec<RegistryFriendlyByteBuf, Fluid> STREAM_CODEC = FluidStack.STREAM_CODEC.map(Fluid :: new, Fluid :: stack);
		private final FluidStack stack;

		public Fluid(FluidStack stack)
		{
			if (stack.isEmpty())
				throw new IllegalArgumentException("Empty transported fluid");
			this.stack = stack.copy();
		}

		@Override
		public Component displayName()
		{
			return this.stack.getHoverName();
		}

		public FluidStack stack()
		{
			return this.stack.copy();
		}

		@Override
		public TransportResourceType<Fluid> type()
		{
			return TransportReg.FLUID.get();
		}

		@Override
		public ResourceLocation variant()
		{
			return BuiltInRegistries.FLUID.getKey(this.stack.getFluid());
		}

		@Override
		public int amount()
		{
			return this.stack.getAmount();
		}

		@Override
		public int maxAmount()
		{
			return Integer.MAX_VALUE;
		}

		@Override
		public Fluid withAmount(int amount)
		{
			return new Fluid(this.stack.copyWithAmount(amount));
		}

		@Override
		public boolean sameVariant(TransportResource other)
		{
			return other instanceof Fluid fluid && FluidStack.isSameFluidSameComponents(this.stack, fluid.stack);
		}

		@Override
		public boolean isInTag(ResourceLocation tag)
		{
			return this.stack.is(TagKey.create(Registries.FLUID, tag));
		}

		@Override
		public DataComponentMap components()
		{
			return stack().getComponents();
		}

		@Override
		public Optional<TransportResource> withComponents(DataComponentPatch patch)
		{
			FluidStack copy = stack();
			try
			{
				copy.applyComponents(patch);
				return Optional.of(new Fluid(copy));
			}
			catch (IllegalArgumentException exception)
			{
				return Optional.empty();
			}
		}

		@Override
		public boolean canRelease()
		{
			return amount() >= FluidType.BUCKET_VOLUME && this.stack.getComponents().isEmpty() &&
					this.stack.getFluid().defaultFluidState().isSource();
		}

		@Override
		public boolean canReleaseAt(ServerLevel level, TransportLocation location)
		{
			if (!TransportResource.super.canReleaseAt(level, location))
				return false;
			BlockPos pos = BlockPos.containing(location.position());
			FluidStack bucket = this.stack.copyWithAmount(FluidType.BUCKET_VOLUME);
			return level.isEmptyBlock(pos) && bucket.getFluidType().canBePlacedInLevel(level, pos, bucket) &&
					!bucket.getFluidType().isVaporizedOnPlacement(level, pos, bucket);
		}

		@Override
		public int release(ServerLevel level, TransportLocation location)
		{
			if (!canReleaseAt(level, location))
				return 0;
			BlockPos pos = BlockPos.containing(location.position());
			FluidStack bucket = this.stack.copyWithAmount(FluidType.BUCKET_VOLUME);
			FluidTank source = new FluidTank(FluidType.BUCKET_VOLUME);
			source.setFluid(bucket);
			FluidUtil.tryPlaceFluid(null, level, InteractionHand.MAIN_HAND, pos, source, bucket.copy());
			return FluidType.BUCKET_VOLUME - source.getFluidAmount();
		}
	}
}
