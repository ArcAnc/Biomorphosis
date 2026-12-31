/**
 * @author ArcAnc
 * Created at: 12.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.model;


import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.content.registration.FluidReg;
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.ModelProvider;
import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredHolder;

public class BioItemModelProvider extends ItemModelProvider
{
	public BioItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper)
	{
		super(output, Database.MOD_ID, existingFileHelper);
	}

	@Override
	protected void registerModels()
	{
		basicItem(ItemReg.CREATIVE_TAB_ICON.get());
		basicItem(ItemReg.FLESH_PIECE.get());
		basicItem(ItemReg.QUEENS_BRAIN.get());
		basicItem(ItemReg.ANTENNAS.get());
		basicItem(ItemReg.GUARD_ARMOR_PIECE.get());
		basicItem(ItemReg.INFESTOR_STING.get());
		basicItem(ItemReg.SWARMLING_HEAD.get());
		basicItem(ItemReg.ZIRIS_WING.get());
		basicItem(ItemReg.SQUAD_COMMANDER.get());
		basicItem(ItemReg.WRENCH.get()).
				texture("layer1", Database.rl("item/wrench_mode"));
		basicItem(ItemReg.RECEPTOR_FILTER.get());
		basicItem(ItemReg.BOOK.get());
		basicItem(ItemReg.FORGE_UPGRADE.get());
		createFluidCapsule();
		handheldItem(ItemReg.INJECTOR.get());
		basicItem(ItemReg.MEAT_MELON_SEEDS.get());
		handheldItem(ItemReg.FLESH_HOE.get());

		createBucket(FluidReg.BIOMASS);
		createBucket(FluidReg.ACID);
		createBucket(FluidReg.ADRENALINE);

		basicItem(ItemReg.LIFELESS_BOOTS.get());
		basicItem(ItemReg.LIFELESS_CHESTPLATE.get());
		basicItem(ItemReg.LIFELESS_HELMET.get());
		basicItem(ItemReg.LIFELESS_LEGGINGS.get());

		/*createMultiblockItemModel(BlockReg.MULTIBLOCK_CHAMBER.asItem());
		createMultiblockItemModel(BlockReg.MULTIBLOCK_CHRYSALIS.asItem());
		createMultiblockItemModel(BlockReg.MULTIBLOCK_TURRET.asItem());
		createMultiblockItemModel(BlockReg.MULTIBLOCK_MORPHER.asItem());*/

		spawnEggItem(EntityReg.MOB_QUEEN.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_KSIGG.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_LARVA.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_ZIRIS.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_INFESTOR.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_SWARMLING.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_QUEEN_GUARD.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_WORKER.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_MELON_MAW.getEggHolder().get());

		spawnEggItem(EntityReg.MOB_SEER.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_BASE_SOLDIER.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_BASE_SERGEANT.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_BASE_CAPTAIN.getEggHolder().get());
		spawnEggItem(EntityReg.MOB_BASE_BLACKSMITH.getEggHolder().get());
	}

	@Override
	public String getName()
	{
		return Database.MOD_NAME + " Item Models";
	}

	private void createBucket(FluidReg.FluidEntry entry)
	{
		withExistingParent(itemPrefix(entry.bucket()), Database.neoRl(itemPrefix("bucket_drip"))).
				customLoader(DynamicFluidContainerModelBuilder :: begin).
				fluid(entry.still().get()).
				applyFluidLuminosity(true).
				applyTint(true);
	}

	private void createFluidCapsule()
	{
		createFluidCapsule(ItemReg.CAPSULE_RESIDUE, "base_capsule_residue");
		createFluidCapsule(ItemReg.FLUID_CAPSULE, "base_capsule");
	}

	private void createFluidCapsule(DeferredHolder<Item, ? extends Item> item, String parent)
	{
		withExistingParent(itemPrefix(item), Database.rl(itemPrefix(parent))).
				customLoader(DynamicFluidContainerModelBuilder :: begin).
				fluid(Fluids.EMPTY).
				applyFluidLuminosity(true).
				applyTint(true);
	}

	private void createMultiblockItemModel(Item itemHolder)
	{
		//Shulker box used coz this is block model with right rotations, but still have parent builtin/entity
		ModelFile model = getExistingFile(mcLoc("template_shulker_box"));
		getBuilder(itemPrefix(itemHolder)).parent(model);
	}

	private String itemPrefix(Item itemHolder)
	{
		return itemPrefix(BuiltInRegistries.ITEM.getKey(itemHolder).getPath());
	}

	private String itemPrefix(DeferredHolder<Item, ? extends Item> itemHolder)
	{
		return itemPrefix(itemHolder.get());
	}

	private String itemPrefix(String name)
	{
		return ModelProvider.ITEM_FOLDER + "/" + name;
	}
}
