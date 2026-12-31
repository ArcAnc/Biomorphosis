/**
 * @author ArcAnc
 * Created at: 31.07.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.ability.EntityAbilityDefinition;
import com.arcanc.biomorphosis.content.ability.IAbility;
import com.arcanc.biomorphosis.content.registration.AbilityReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class BioEntityAbilityProvider extends BioRegistryData
{
	private final Map<ResourceLocation, EntityAbilityDefinition> definitions = new LinkedHashMap<>();

	@Override
	protected void addContent()
	{
		addDefinition(EntityReg.MOB_SEER.getEntityHolder().get(), false,
				AbilityReg.STAR_LANCE.getId(), AbilityReg.CONSTELLATION.getId(), AbilityReg.COLLAPSE.getId(),
				AbilityReg.FORETELLING.getId(), AbilityReg.ELUSIVE_STAR.getId());
		addDefinition(EntityReg.MOB_QUEEN.getEntityHolder().get(),
				AbilityReg.WAVE.getId());
		addDefinition(EntityReg.MOB_QUEEN_GUARD.getEntityHolder().get(),
				AbilityReg.HOOK.getId());
		addDefinition(EntityReg.MOB_INFESTOR.getEntityHolder().get(),
				AbilityReg.SPIKE_BARRAGE.getId());
	}

	private void addDefinition(EntityType<?> entityType, ResourceLocation... abilities)
	{
		addDefinition(entityType, true, abilities);
	}

	private void addDefinition(EntityType<?> entityType, boolean grantOnKill, ResourceLocation... abilities)
	{
		Set<ResourceKey<IAbility>> abilityKeys = Arrays.stream(abilities).
				map(abilityId -> ResourceKey.create(AbilityReg.ABILITY_KEY, abilityId)).
				collect(Collectors.toUnmodifiableSet());
		this.definitions.put(EntityType.getKey(entityType), new EntityAbilityDefinition(abilityKeys, grantOnKill));
	}

	@Override
	protected void registerContent(RegistrySetBuilder registrySetBuilder)
	{
		registrySetBuilder.add(AbilityReg.ENTITY_ABILITY_KEY, context ->
				this.definitions.forEach((id, definition) ->
						context.register(getResourceKey(AbilityReg.ENTITY_ABILITY_KEY, id), definition)));
	}
}
