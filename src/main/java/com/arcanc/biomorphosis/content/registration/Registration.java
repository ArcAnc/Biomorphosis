/**
 * @author ArcAnc
 * Created at: 27.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectTypes;
import com.arcanc.biomorphosis.content.worldobject.attachment.AttachmentTypes;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegistryBuilder;

public final class Registration
{
	public static void init(final IEventBus bus)
	{
		GlobalLootModifiersReg.init(bus);
		WorldObjectTypes.register(bus);
		TransportProfileReg.init(bus);
		DataAttachmentsReg.init(bus);
		DataComponentsReg.init(bus);
		ArmorMaterialReg.init(bus);
		SwarmControlReg.init(bus);
		IngredientReg.init(bus);
		MultiblockReg.init(bus);
		BookDataReg.init(bus);
		RecipeReg.init(bus);
		EffectReg.init(bus);
		SoundReg.init(bus);
		BlockReg.init(bus);
		ItemReg.init(bus);
		AIReg.init(bus);
		FluidReg.init(bus);
		GenomeReg.init(bus);
		BETypeReg.init(bus);
		EntityReg.init(bus);
		FeatureReg.init(bus);
		AbilityReg.init(bus);
		MenuTypeReg.init(bus);
		ParticleReg.init(bus);
		TransportReg.init(bus);
		VesselTypeReg.init(bus);
		CreativeTabReg.init(bus);
		OrganicArmorReg.init(bus);
		StructureTypeReg.init(bus);
		PalladinOrderReg.init(bus);
		ReceptorTypes.register(bus);
		InteractionTypeReg.init(bus);
		AttachmentTypes.register(bus);
		StructurePieceTypeReg.init(bus);
		StructureProcessorReg.init(bus);
	}

	static <T> void makeRegistry(RegistryBuilder<T> registryBuilder, ResourceKey<? extends Registry<T>> key)
	{
		registryBuilder.defaultKey(key.location()).maxId(Integer.MAX_VALUE - 1).sync(true);
	}
}
