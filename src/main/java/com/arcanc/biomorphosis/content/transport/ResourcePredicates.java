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
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;

public final class ResourcePredicates
{
	private static final int MAX_CHILDREN = 16;
	private static final Codec<List<ResourcePredicate>> CHILDREN = ResourcePredicate.CODEC.listOf(0, MAX_CHILDREN).
			validate(children -> children.isEmpty() ? DataResult.error(() -> "Expected at least one child predicate") : DataResult.success(children));

	private ResourcePredicates()
	{
	}

	public enum Any implements ResourcePredicate
	{
		INSTANCE;

		public static final MapCodec<Any> CODEC = MapCodec.unit(INSTANCE);

		@Override
		public Type<Any> type()
		{
			return TransportReg.ANY.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return true;
		}
	}

	public record ResourceType(TransportResourceType<?> resourceType) implements ResourcePredicate
	{
		public static final MapCodec<ResourceType> CODEC = Codec.lazyInitialized(TransportReg.RESOURCES :: byNameCodec).
				xmap(ResourceType :: new, ResourceType :: resourceType).fieldOf("resource_type");

		@Override
		public Type<ResourceType> type()
		{
			return TransportReg.RESOURCE_TYPE.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return this.resourceType == resource.type();
		}
	}

	public record ItemMatch(Holder<Item> item) implements ResourcePredicate
	{
		public static final MapCodec<ItemMatch> CODEC = ItemStack.ITEM_NON_AIR_CODEC.xmap(ItemMatch :: new, ItemMatch :: item).fieldOf("item");

		@Override
		public Type<ItemMatch> type()
		{
			return TransportReg.ITEM_MATCH.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return resource.type() == TransportReg.ITEM.get() && this.item.is(resource.variant());
		}
	}

	public record FluidMatch(Holder<Fluid> fluid) implements ResourcePredicate
	{
		public static final MapCodec<FluidMatch> CODEC = FluidStack.FLUID_NON_EMPTY_CODEC.xmap(FluidMatch :: new, FluidMatch :: fluid).fieldOf("fluid");

		@Override
		public Type<FluidMatch> type()
		{
			return TransportReg.FLUID_MATCH.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return resource.type() == TransportReg.FLUID.get() && this.fluid.is(resource.variant());
		}
	}

	public record Tag(ResourceLocation tag) implements ResourcePredicate
	{
		public static final MapCodec<Tag> CODEC = ResourceLocation.CODEC.xmap(Tag :: new, Tag :: tag).fieldOf("tag");

		@Override
		public Type<Tag> type()
		{
			return TransportReg.TAG.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return resource.isInTag(this.tag);
		}
	}

	public record Amount(int min, int max) implements ResourcePredicate
	{
		public static final MapCodec<Amount> CODEC = RecordCodecBuilder.<Amount>mapCodec(instance -> instance.group(
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("min", 1).forGetter(Amount :: min),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("max", Integer.MAX_VALUE).forGetter(Amount :: max)).
				apply(instance, Amount :: new)).validate(value -> value.min <= value.max ?
				DataResult.success(value) : DataResult.error(() -> "min must not exceed max"));

		@Override
		public Type<Amount> type()
		{
			return TransportReg.AMOUNT.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return resource.amount() >= this.min && resource.amount() <= this.max;
		}
	}

	public record Components(DataComponentPredicate components) implements ResourcePredicate
	{
		public static final MapCodec<Components> CODEC = DataComponentPredicate.CODEC.validate(predicate ->
				predicate.asPatch().size() <= 32 ? DataResult.success(predicate) :
						DataResult.error(() -> "More than 32 expected data components")).
				xmap(Components :: new, Components :: components).fieldOf("components");

		@Override
		public Type<Components> type()
		{
			return TransportReg.COMPONENTS.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return this.components.test(resource.components());
		}
	}

	public record Sample(TransportResource sample) implements ResourcePredicate
	{
		public static final MapCodec<Sample> CODEC = TransportResource.CODEC.xmap(Sample :: new, Sample :: sample).fieldOf("sample");

		@Override
		public Type<Sample> type()
		{
			return TransportReg.SAMPLE.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return this.sample.type() == resource.type() && this.sample.sameVariant(resource);
		}
	}

	public record AllOf(List<ResourcePredicate> predicates) implements ResourcePredicate
	{
		public static final MapCodec<AllOf> CODEC = CHILDREN.xmap(AllOf :: new, AllOf :: predicates).fieldOf("predicates");

		public AllOf
		{
			predicates = checked(predicates);
		}

		@Override
		public Type<AllOf> type()
		{
			return TransportReg.ALL_OF.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return this.predicates.stream().allMatch(predicate -> predicate.test(resource));
		}
	}

	public record AnyOf(List<ResourcePredicate> predicates) implements ResourcePredicate
	{
		public static final MapCodec<AnyOf> CODEC = CHILDREN.xmap(AnyOf :: new, AnyOf :: predicates).fieldOf("predicates");

		public AnyOf
		{
			predicates = checked(predicates);
		}

		@Override
		public Type<AnyOf> type()
		{
			return TransportReg.ANY_OF.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return this.predicates.stream().anyMatch(predicate -> predicate.test(resource));
		}
	}

	public record Not(ResourcePredicate predicate) implements ResourcePredicate
	{
		public static final MapCodec<Not> CODEC = ResourcePredicate.CODEC.xmap(Not :: new, Not :: predicate).fieldOf("predicate");

		@Override
		public Type<Not> type()
		{
			return TransportReg.NOT.get();
		}

		@Override
		public boolean test(TransportResource resource)
		{
			return !this.predicate.test(resource);
		}
	}

	private static @Unmodifiable List<ResourcePredicate> checked(List<ResourcePredicate> predicates)
	{
		if (predicates.isEmpty() || predicates.size() > MAX_CHILDREN)
			throw new IllegalArgumentException("Expected 1 to " + MAX_CHILDREN + " child predicates");
		return List.copyOf(predicates);
	}
}
