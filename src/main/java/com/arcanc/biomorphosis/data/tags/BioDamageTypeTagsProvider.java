/**
 * @author ArcAnc
 * Created at: 21.12.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.tags;


import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.DamageTypeTagsProvider;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class BioDamageTypeTagsProvider extends DamageTypeTagsProvider
{
	public BioDamageTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper)
	{
		super(output, lookupProvider, Database.MOD_ID, existingFileHelper);
	}

	@Override
	protected void addTags(HolderLookup.Provider provider)
	{
		this.tag(Tags.DamageTypes.IS_PHYSICAL).
				add(DamageTypeReg.TURRET_DAMAGE);
		this.tag(Tags.DamageTypes.IS_ENVIRONMENT).
				add(DamageTypeReg.TURRET_DAMAGE);
		this.tag(DamageTypeTags.NO_KNOCKBACK).
				add(DamageTypeReg.COLLAPSE).
				add(DamageTypeReg.FORETELLING).
				add(DamageTypeReg.TURRET_DAMAGE);


		this.tag(DamageTypeTags.BYPASSES_ARMOR).
				add(DamageTypeReg.ACID).
				add(DamageTypeReg.IMPOSSIBLE_MUTATION).
				add(DamageTypeReg.INFESTATION);
		this.tag(DamageTypeTags.IS_PROJECTILE).
				add(DamageTypeReg.STAR_LANCE);
		this.tag(DamageTypeTags.BYPASSES_COOLDOWN).
				add(DamageTypeReg.FORETELLING).
				add(DamageTypeReg.STAR_LANCE).
				add(DamageTypeReg.ACID).
				add(DamageTypeReg.SPIKE_BARRAGE);
		this.tag(DamageTypeTags.BYPASSES_INVULNERABILITY).
				add(DamageTypeReg.IMPOSSIBLE_MUTATION);
		this.tag(DamageTypeTags.BYPASSES_RESISTANCE).
				add(DamageTypeReg.IMPOSSIBLE_MUTATION).
				add(DamageTypeReg.INFESTATION);
		this.tag(DamageTypeTags.NO_KNOCKBACK).
				add(DamageTypeReg.ACID).
				add(DamageTypeReg.IMPOSSIBLE_MUTATION).
				add(DamageTypeReg.INFESTATION).
				add(DamageTypeReg.SPIKE_BARRAGE);
	}
}
