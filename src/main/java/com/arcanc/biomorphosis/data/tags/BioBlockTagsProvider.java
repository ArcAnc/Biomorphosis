/**
 * @author ArcAnc
 * Created at: 11.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.tags;

import com.arcanc.biomorphosis.content.registration.BlockReg;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class BioBlockTagsProvider extends BlockTagsProvider
{

	public BioBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper)
	{
		super(output, lookupProvider, Database.MOD_ID, existingFileHelper);
	}

	@Override
	protected void addTags(HolderLookup.Provider provider)
	{
		this.tag(BioBlockTags.BALLISTIC_FRAGILE).add(Blocks.GLASS, Blocks.GLASS_PANE);
		this.tag(BioBlockTags.NORPH).
				add(BlockReg.NORPH.get()).
				add(BlockReg.NORPH_OVERLAY.get()).
				add(BlockReg.NORPH_STAIRS.get()).
				add(BlockReg.FLUID_STORAGE.get()).
				add(BlockReg.FLUID_TRANSMITTER.get()).
				add(BlockReg.BALLISTIC_LAUNCHER.get()).
				add(BlockReg.BALLISTIC_RECEIVER.get()).
				add(BlockReg.CRUSHER.get()).
				add(BlockReg.SQUEEZER.get()).
				add(BlockReg.STOMACH.get()).
				add(BlockReg.CATCHER.get()).
				add(BlockReg.FORGE.get()).
				add(BlockReg.MULTIBLOCK_FLUID_STORAGE.get()).
				add(BlockReg.MULTIBLOCK_CHAMBER.get()).
				add(BlockReg.MULTIBLOCK_MORPHER.get()).
				add(BlockReg.MULTIBLOCK_TURRET.get()).
				add(BlockReg.MULTIBLOCK_CHRYSALIS.get()).
				add(BlockReg.PROP_0.get()).
				add(BlockReg.PROP_1.get()).
				add(BlockReg.PROP_2.get()).
				add(BlockReg.HIVE_DECO.get()).
				add(BlockReg.CHEST.get()).
				add(BlockReg.BIO_FARMLAND.get()).
				add(BlockReg.MEAT_MELON_STEM.get()).
				add(BlockReg.MEAT_MELON_BLOCK.get()).
				add(BlockReg.BIO_SHIT.get());

		this.tag(BioBlockTags.NORPH_SOURCE).
				add(BlockReg.NORPH_SOURCE.get());

		this.tag(BioBlockTags.NORPH_AVOID).
				add(Blocks.LAVA).
				add(BlockReg.MULTIBLOCK_CHAMBER.get()).
				add(BlockReg.MULTIBLOCK_FLUID_STORAGE.get()).
				add(BlockReg.MULTIBLOCK_TURRET.get()).
				add(BlockReg.MULTIBLOCK_CHRYSALIS.get());

		this.tag(BlockTags.CLIMBABLE).
				add(BlockReg.GLOW_MOSS.get()).
				add(BlockReg.MOSS.get());

		this.tag(BioBlockTags.NORPHED_STAIRS).
				add(BlockReg.NORPHED_DIRT_STAIR_0.get()).
				add(BlockReg.NORPHED_DIRT_STAIR_1.get());

		this.tag(BioBlockTags.NORPHED_BLOCKS).
				add(BlockReg.NORPHED_DIRT_0.get()).
				add(BlockReg.NORPHED_DIRT_1.get());

		this.tag(BioBlockTags.NEEDS_FLESH_TOOL).
				addOptionalTag(Tags.Blocks.NEEDS_WOOD_TOOL.location());

		this.tag(BioBlockTags.INCORRECT_FOR_FLESH_TOOL).
				addOptionalTag(BlockTags.INCORRECT_FOR_WOODEN_TOOL);
		this.tag(BlockTags.MINEABLE_WITH_PICKAXE).
				add(BlockReg.NORPHED_STONE.get());

		this.tag(BioBlockTags.WATERABLE_PLANTS).
				addTag(BlockTags.CROPS).
				addTag(BlockTags.SAPLINGS).
				add(Blocks.SUGAR_CANE, Blocks.SWEET_BERRY_BUSH, BlockReg.MEAT_MELON_STEM.get());
	}
}
