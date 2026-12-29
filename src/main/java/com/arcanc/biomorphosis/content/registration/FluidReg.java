/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.block.BioLiquidBlock;
import com.arcanc.biomorphosis.content.fluid.BioBaseFluid;
import com.arcanc.biomorphosis.content.fluid.BioFluidType;
import com.arcanc.biomorphosis.content.fluid.client.FluidClientCallbacks;
import com.arcanc.biomorphosis.content.item.BioBucketItem;
import com.arcanc.biomorphosis.mixin.FluidTypeRarityAccessor;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.enumextensions.RarityExtension;
import com.google.common.collect.ImmutableList;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.apache.commons.lang3.mutable.Mutable;
import org.apache.commons.lang3.mutable.MutableObject;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

public class FluidReg
{
	public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Database.MOD_ID);
	public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Database.MOD_ID);

	public static final FluidEntry BIOMASS = FluidEntry.make("biomass",
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.biomassColor()
					: BioFluidType.ColorParams.constantColor(new Vector4f(112, 15, 37, 255)),
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
			props -> props.slopeFindDistance(2).
					levelDecreasePerBlock(2).
					explosionResistance(100),
			typeProps -> typeProps.
					lightLevel(0).
					density(3000).
					viscosity(6000).
					rarity(RarityExtension.BIO_COMMON.getValue()).
					canSwim(true).
					canExtinguish(true).
					canHydrate(false).
					fallDistanceModifier(0f));

	public static final FluidEntry ACID = FluidEntry.make("acid",
			BioFluidType.ColorParams.constantColor(new Vector4f(230, 255, 200, 255)),
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
			props -> props.slopeFindDistance(3).
					levelDecreasePerBlock(1).
					explosionResistance(100),
			typeProps -> typeProps.
					lightLevel(0).
					density(1500).
					viscosity(1500).
					rarity(RarityExtension.BIO_COMMON.getValue()).
					canHydrate(true).
					canExtinguish(true).
					canHydrate(false).
					fallDistanceModifier(0f));

	public static final FluidEntry ADRENALINE = FluidEntry.make("adrenaline",
			BioFluidType.ColorParams.constantColor(new Vector4f(173, 216, 230, 255)),
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.color() : null,
			FMLLoader.getDist().isClient() ? FluidClientCallbacks.options() : null,
			props -> props.slopeFindDistance(4).
					levelDecreasePerBlock(1).
					explosionResistance(100),
			typeProps -> typeProps.
					lightLevel(0).
					density(1000).
					viscosity(1000).
					rarity(RarityExtension.BIO_RARE.getValue()).
					canHydrate(true).
					canExtinguish(true).
					canHydrate(false).
					fallDistanceModifier(0f));

	public record FluidEntry(DeferredHolder<Fluid, BioBaseFluid> still,
							  DeferredHolder<Fluid, BioBaseFluid> flowing,
							  DeferredBlock<LiquidBlock> block,
							  DeferredItem<BucketItem> bucket,
							  DeferredHolder<FluidType, BioFluidType> type,
							  List<Property<?>> properties)
	{
		private static FluidEntry make(String name, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
		{
			return make(name, new BioFluidType.ColorParams(new Vector4f(0,0,0,0), new Vector4f(0,0,0,0), 1, (vector4f, vector4f2, integer) -> 0xffffffff), fogColor, fogOptions, props);
		}

		private static FluidEntry make(String name, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
		{
			return make(name, 0, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props);
		}

		private static FluidEntry make(String name, int burnTime, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
		{
			return make(name, burnTime, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props);
		}

		private static FluidEntry make(String name, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
		{
			return make(name, 0, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props);
		}

		private static FluidEntry make(
				String name, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props, Consumer<FluidType.Properties> buildAttributes
		)
		{
			return make(name, 0, Database.FluidInfo.getStillLoc(name), Database.FluidInfo.getFlowLoc(name), Database.FluidInfo.getOverlayLoc(name), colorParams, fogColor, fogOptions, props, buildAttributes);
		}

		private static FluidEntry make(String name, int burnTime, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions, Consumer<BaseFlowingFluid.Properties> props)
		{
			return make(name, burnTime, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props, null);
		}

		private static FluidEntry make(
				String name, int burnTime,
				ResourceLocation stillTex,
				ResourceLocation flowingTex,
				ResourceLocation overlayTex,
				BioFluidType.ColorParams colorParams,
				BioFluidType.FogGetter fogColor,
				BioFluidType.FogOptionsGetter fogOptions,
				@Nullable Consumer<BaseFlowingFluid.Properties> props,
				@Nullable Consumer<FluidType.Properties> buildAttributes
		)
		{
			return make(
					name, burnTime, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, BioBaseFluid.BioFluidSource :: new, BioBaseFluid.BioFluidFlowing :: new, props, buildAttributes,
					ImmutableList.of()
			);
		}

		private static FluidEntry make(
				String name,
				int burnTime,
				ResourceLocation stillTex,
				ResourceLocation flowingTex,
				ResourceLocation overlayTex,
				BioFluidType.ColorParams colorParams,
				BioFluidType.FogGetter fogColor,
				BioFluidType.FogOptionsGetter fogOptions,
				Function<BaseFlowingFluid.Properties, ? extends BioBaseFluid> makeStill,
				Function<BaseFlowingFluid.Properties, ? extends BioBaseFluid> makeFlowing,
				@Nullable Consumer<BaseFlowingFluid.Properties> props,
				@Nullable Consumer<FluidType.Properties> buildAttributes,
				List<Property<?>> properties)
		{
			FluidType.Properties builder = FluidType.Properties.create().
					sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).
					sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY).
					descriptionId(Database.rl("fluid_type" + "." + name).toLanguageKey());
			if (buildAttributes != null)
				buildAttributes.accept(builder);
			DeferredHolder<FluidType, BioFluidType> type = FLUID_TYPES.register(
					name, () -> makeTypeWithTextures(builder, stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions)
			);
			Mutable<FluidEntry> thisMutable = new MutableObject<>();
			BioBaseFluid.FluidPropsGetter fluidProps = BaseFlowingFluid.Properties :: new;
			DeferredHolder<Fluid, BioBaseFluid> still = FLUIDS.register(Database.FluidInfo.getStillLoc(name).getPath(), () -> BioBaseFluid.makeFluid(makeStill,
					fluidProps.get(
									thisMutable.getValue().type(),
									thisMutable.getValue().still(),
									thisMutable.getValue().flowing()).
							block(thisMutable.getValue().block()).
							bucket(thisMutable.getValue().bucket()),
					props));
			DeferredHolder<Fluid, BioBaseFluid> flowing = FLUIDS.register(Database.FluidInfo.getFlowLoc(name).getPath(), () -> BioBaseFluid.makeFluid(makeFlowing,
					fluidProps.get(
									thisMutable.getValue().type(),
									thisMutable.getValue().still(),
									thisMutable.getValue().flowing()).
							block(thisMutable.getValue().block()).
							bucket(thisMutable.getValue().bucket()),
					props));
			ResourceLocation blockId = Database.FluidInfo.getBlockLocation(name);
			DeferredBlock<LiquidBlock> block = BlockReg.BLOCKS.register(blockId.getPath(),
					() -> new BioLiquidBlock(thisMutable.getValue().still().get(), BlockReg.setId(blockId.getPath(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).
							noLootTable())));
			ResourceLocation bucketId = Database.FluidInfo.getBucketLocation(name);
			DeferredItem<BucketItem> bucket = ItemReg.ITEMS.register(bucketId.getPath(), () -> makeBucket(bucketId, still, builder, burnTime));
			FluidEntry entry = new FluidEntry(still, flowing, block, bucket, type, properties);
			thisMutable.setValue(entry);
			return entry;
		}

		private static BioFluidType makeTypeWithTextures(FluidType.Properties props, ResourceLocation stillTex, ResourceLocation flowingTex, ResourceLocation overlayTex, BioFluidType.ColorParams colorParams, BioFluidType.FogGetter fogColor, BioFluidType.FogOptionsGetter fogOptions)
		{
			return new BioFluidType(stillTex, flowingTex, overlayTex, colorParams, fogColor, fogOptions, props);
		}

		private static BucketItem makeBucket (ResourceLocation id, DeferredHolder<Fluid, BioBaseFluid> still, FluidType.Properties props, int burnTime)
		{
			return new BioBucketItem(still.get(), ItemReg.setId(id.getPath(), new Item.Properties().
					stacksTo(1).
					rarity(((FluidTypeRarityAccessor) (Object)props).getRarity()).
					craftRemainder(Items.BUCKET),
					false))
			{
				@Override
				public int getBurnTime(ItemStack itemStack,
									   @Nullable RecipeType<?> recipeType)
				{
					return burnTime;
				}
			};
		}
	}

	static void init (final IEventBus bus)
	{
		FLUIDS.register(bus);
		FLUID_TYPES.register(bus);
	}
}
