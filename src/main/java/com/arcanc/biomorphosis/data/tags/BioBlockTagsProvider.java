/**
 * @author ArcAnc
 * Created at: 11.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.tags;

import com.arcanc.biomorphosis.content.registration.Registration;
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
        this.tag(BioBlockTags.NORPH).
		        add(Registration.BlockReg.NORPH.get()).
                add(Registration.BlockReg.NORPH_OVERLAY.get()).
                add(Registration.BlockReg.NORPH_STAIRS.get()).
                add(Registration.BlockReg.FLUID_STORAGE.get()).
                add(Registration.BlockReg.FLUID_TRANSMITTER.get()).
		        add(Registration.BlockReg.BALLISTIC_LAUNCHER.get()).
		        add(Registration.BlockReg.BALLISTIC_RECEIVER.get()).
                add(Registration.BlockReg.CRUSHER.get()).
		        add(Registration.BlockReg.SQUEEZER.get()).
                add(Registration.BlockReg.STOMACH.get()).
                add(Registration.BlockReg.CATCHER.get()).
                add(Registration.BlockReg.FORGE.get()).
                add(Registration.BlockReg.MULTIBLOCK_FLUID_STORAGE.get()).
                add(Registration.BlockReg.MULTIBLOCK_CHAMBER.get()).
                add(Registration.BlockReg.MULTIBLOCK_MORPHER.get()).
		        add(Registration.BlockReg.MULTIBLOCK_TURRET.get()).
		        add(Registration.BlockReg.MULTIBLOCK_CHRYSALIS.get()).
                add(Registration.BlockReg.PROP_0.get()).
                add(Registration.BlockReg.PROP_1.get()).
                add(Registration.BlockReg.PROP_2.get()).
                add(Registration.BlockReg.HIVE_DECO.get()).
                add(Registration.BlockReg.CHEST.get()).
                add(Registration.BlockReg.BIO_FARMLAND.get()).
                add(Registration.BlockReg.MEAT_MELON_STEM.get()).
                add(Registration.BlockReg.MEAT_MELON_BLOCK.get()).
                add(Registration.BlockReg.BIO_SHIT.get());
        
		this.tag(BioBlockTags.NORPH_SOURCE).
				add(Registration.BlockReg.NORPH_SOURCE.get());
  
		this.tag(BioBlockTags.NORPH_AVOID).
                add(Blocks.LAVA).
                add(Registration.BlockReg.MULTIBLOCK_CHAMBER.get()).
                add(Registration.BlockReg.MULTIBLOCK_FLUID_STORAGE.get()).
                add(Registration.BlockReg.MULTIBLOCK_TURRET.get()).
                add(Registration.BlockReg.MULTIBLOCK_CHRYSALIS.get());
        
		this.tag(BlockTags.CLIMBABLE).
                add(Registration.BlockReg.GLOW_MOSS.get()).
                add(Registration.BlockReg.MOSS.get());
		
		this.tag(BioBlockTags.NORPHED_STAIRS).
				add(Registration.BlockReg.NORPHED_DIRT_STAIR_0.get()).
				add(Registration.BlockReg.NORPHED_DIRT_STAIR_1.get());
		
		this.tag(BioBlockTags.NORPHED_BLOCKS).
				add(Registration.BlockReg.NORPHED_DIRT_0.get()).
				add(Registration.BlockReg.NORPHED_DIRT_1.get());
		
		this.tag(BioBlockTags.NEEDS_FLESH_TOOL).
				addOptionalTag(Tags.Blocks.NEEDS_WOOD_TOOL.location());
		
		this.tag(BioBlockTags.INCORRECT_FOR_FLESH_TOOL).
				addOptionalTag(BlockTags.INCORRECT_FOR_WOODEN_TOOL);
		this.tag(BlockTags.MINEABLE_WITH_PICKAXE).
				add(Registration.BlockReg.NORPHED_STONE.get());

		this.tag(BioBlockTags.WATERABLE_PLANTS).
				addTag(BlockTags.CROPS).
				addTag(BlockTags.SAPLINGS).
				add(Blocks.SUGAR_CANE, Blocks.SWEET_BERRY_BUSH, Registration.BlockReg.MEAT_MELON_STEM.get());
    }
}
