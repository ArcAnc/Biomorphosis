/**
 * @author ArcAnc
 * Created at: 09.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.tags;

import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.data.tags.base.BioEntityTags;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class BioEntityTagsProvider extends EntityTypeTagsProvider
{
	public BioEntityTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> provider, ExistingFileHelper existingFileHelper)
	{
		super(output, provider, Database.MOD_ID, existingFileHelper);
	}

	@Override
	protected void addTags(HolderLookup.Provider provider)
	{
		this.tag(BioEntityTags.SWARM).
				add(EntityReg.MOB_KSIGG.getEntityHolder().get()).
				add(EntityReg.MOB_INFESTOR.getEntityHolder().get()).
				add(EntityReg.MOB_LARVA.getEntityHolder().get()).
				add(EntityReg.MOB_SWARMLING.getEntityHolder().get()).
				add(EntityReg.MOB_ZIRIS.getEntityHolder().get()).
				add(EntityReg.MOB_QUEEN.getEntityHolder().get()).
				add(EntityReg.MOB_QUEEN_GUARD.getEntityHolder().get()).
				add(EntityReg.MOB_WORKER.getEntityHolder().get());

		this.tag(BioEntityTags.MELON_MAW).
				add(EntityReg.MOB_MELON_MAW.getEntityHolder().get());
	}
}
