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
import com.arcanc.biomorphosis.content.registration.ItemReg;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.data.tags.base.BioItemTags;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class BioItemTagsProvider extends ItemTagsProvider
{
	public BioItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, BlockTagsProvider blockTagsProvider, ExistingFileHelper existingFileHelper)
	{
		super(output, lookupProvider, blockTagsProvider.contentsGetter(), Database.MOD_ID, existingFileHelper);
	}

	@Override
	protected void addTags(HolderLookup.Provider provider)
	{
		this.tag(BioItemTags.NORPH).
				add(BlockReg.NORPH.get().asItem()).
				add(BlockReg.NORPH_OVERLAY.get().asItem()).
				add(BlockReg.NORPH_STAIRS.get().asItem()).
				add(BlockReg.FLUID_STORAGE.get().asItem()).
				add(BlockReg.FLUID_TRANSMITTER.get().asItem()).
				add(BlockReg.CRUSHER.get().asItem()).
				add(BlockReg.SQUEEZER.get().asItem()).
				add(BlockReg.STOMACH.get().asItem()).
				add(BlockReg.CATCHER.get().asItem()).
				add(BlockReg.FORGE.get().asItem()).
				add(BlockReg.MULTIBLOCK_FLUID_STORAGE.get().asItem()).
				add(BlockReg.MULTIBLOCK_CHAMBER.get().asItem()).
				add(BlockReg.MULTIBLOCK_MORPHER.get().asItem()).
				add(BlockReg.MULTIBLOCK_TURRET.get().asItem()).
				add(BlockReg.MULTIBLOCK_CHRYSALIS.get().asItem()).
				add(BlockReg.PROP_0.get().asItem()).
				add(BlockReg.PROP_1.get().asItem()).
				add(BlockReg.PROP_2.get().asItem()).
				add(BlockReg.HIVE_DECO.get().asItem()).
				add(BlockReg.CHEST.get().asItem()).
				add(BlockReg.MEAT_MELON_BLOCK.get().asItem()).
				add(BlockReg.BIO_SHIT.get().asItem());
		copy(BioBlockTags.NORPHED_STAIRS, BioItemTags.NORPHED_STAIRS);
		//copy(BioBlockTags.NORPH_AVOID, BioItemTags.NORPH_AVOID);
		/*this.tag(BioItemTags.NORPH_AVOID).
				add(BlockReg.MULTIBLOCK_CHAMBER.asItem()).
				add(BlockReg.MULTIBLOCK_FLUID_STORAGE.asItem()).
				add(BlockReg.MULTIBLOCK_TURRET.asItem()).
				add(BlockReg.MULTIBLOCK_CHRYSALIS.asItem());*/
		copy(BioBlockTags.NORPH_SOURCE, BioItemTags.NORPH_SOURCE);
		copy(BioBlockTags.NORPHED_BLOCKS, BioItemTags.NORPHED_BLOCKS);
		tag(BioItemTags.WRENCH).add(ItemReg.WRENCH.get());
		tag(BioItemTags.KSIGG_FOOD).add(ItemReg.FLESH_PIECE.get());

		tag(ItemTags.HOES).add(ItemReg.FLESH_HOE.get());
	}
}
