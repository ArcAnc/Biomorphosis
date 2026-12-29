/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.entity.squad.SwarmControlLimit;
import com.arcanc.biomorphosis.content.entity.squad.SwarmUnit;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.content.registration.SwarmControlReg;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BioSwarmControlProvider extends BioRegistryData
{
	private final Map<ResourceLocation, SwarmUnit> units = new LinkedHashMap<>();

	@Override
	protected void addContent()
	{
		addUnit(EntityReg.MOB_SWARMLING, 1);
		addUnit(EntityReg.MOB_ZIRIS, 2);
		addUnit(EntityReg.MOB_INFESTOR, 2);
		addUnit(EntityReg.MOB_QUEEN_GUARD, 3);
	}

	private void addUnit(EntityReg.EntityEntry<?> type, int cost)
	{
		this.units.put(type.getEntityHolder().getId(), new SwarmUnit(cost));
	}

	@Override
	protected void registerContent(RegistrySetBuilder registrySetBuilder)
	{
		registrySetBuilder.
				add(SwarmControlReg.UNIT_KEY, context -> this.units.forEach((id, unit) ->
						context.register(getResourceKey(SwarmControlReg.UNIT_KEY, id), unit))).
				add(SwarmControlReg.LIMIT_KEY, context ->
						context.register(getResourceKey(SwarmControlReg.LIMIT_KEY, SwarmControlLimit.DEFAULT_ID),
								new SwarmControlLimit(30)));
	}
}
