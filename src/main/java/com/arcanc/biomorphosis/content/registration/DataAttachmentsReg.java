/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.ability.AbilityCastingState;
import com.arcanc.biomorphosis.content.ability.AbilityLoadout;
import com.arcanc.biomorphosis.content.ability.MobAbilityCaster;
import com.arcanc.biomorphosis.content.ability.astral.ConstellationState;
import com.arcanc.biomorphosis.content.effect.AcidEffect;
import com.arcanc.biomorphosis.content.mutations.GenomeInstance;
import com.arcanc.biomorphosis.content.mutations.PausedMutation;
import com.arcanc.biomorphosis.content.mutations.UnlockedGenome;
import com.arcanc.biomorphosis.content.mutations.wings.WingsFlightData;
import com.arcanc.biomorphosis.content.mutations.wings.WingsFlightInput;
import com.arcanc.biomorphosis.content.organic_armor.OrganicArmorState;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.util.Database;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class DataAttachmentsReg
{
	public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Database.MOD_ID);

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<VesselTool.Draft>> VESSEL_DRAFT =
			TYPES.register(Database.DataAttachments.VESSEL_DRAFT, () -> AttachmentType.builder(VesselTool.Draft :: new).build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<AcidEffect.AcidStacks>> ACID_STACKS = TYPES.register(
			Database.DataAttachments.ACID_STACKS,
			() -> AttachmentType.builder(() -> AcidEffect.AcidStacks.EMPTY).
					serialize(AcidEffect.AcidStacks.CODEC).
					sync(AcidEffect.AcidStacks.STREAM_CODEC).
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<UUID>> SWARM_OWNER = TYPES.register(
			"swarm_owner",
			() -> AttachmentType.builder(() -> Util.NIL_UUID).
					serialize(UUIDUtil.CODEC).
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<ConstellationState>> CONSTELLATION = TYPES.register(
			"constellation",
			() -> AttachmentType.builder(() -> ConstellationState.EMPTY).
					sync(ConstellationState.STREAM_CODEC).
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<MobAbilityCaster>> MOB_ABILITY_CASTS = TYPES.register(
			"mob_ability_casts",
			() -> AttachmentType.builder(MobAbilityCaster :: new).serialize(MobAbilityCaster.CODEC).build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<GenomeInstance>> GENOME = TYPES.register(
			Database.DataAttachments.GENOME,
			() -> AttachmentType.builder(GenomeInstance :: empty).
					serialize(GenomeInstance.CODEC).
					copyOnDeath().
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<PausedMutation>>> PAUSED_MUTATION = TYPES.register(
			"paused_mutation",
			() -> AttachmentType.<Optional<PausedMutation>>builder(Optional :: empty).
					serialize(PausedMutation.ATTACHMENT_CODEC).
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<UnlockedGenome>> UNLOCKED_GENOME = TYPES.register(
			Database.DataAttachments.UNLOCKED_GENOME,
			() -> AttachmentType.builder(UnlockedGenome :: empty).
					serialize(UnlockedGenome.CODEC).
					copyOnDeath().
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<OrganicArmorState>> ORGANIC_ARMOR = TYPES.register(
			Database.DataAttachments.ORGANIC_ARMOR,
			() -> AttachmentType.builder(OrganicArmorState :: empty).
					serialize(OrganicArmorState.CODEC).
					copyOnDeath().
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<WingsFlightData>> WINGS_FLIGHT = TYPES.register(
			Database.DataAttachments.WINGS_FLIGHT,
			() -> AttachmentType.builder(WingsFlightData :: empty).
					serialize(WingsFlightData.CODEC).
					sync(WingsFlightData.STREAM_CODEC).
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<WingsFlightInput>> WINGS_FLIGHT_INPUT = TYPES.register(
			Database.DataAttachments.WINGS_FLIGHT_INPUT,
			() -> AttachmentType.builder(() -> WingsFlightInput.EMPTY).build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityLoadout>> ABILITY_LOADOUT = TYPES.register(
			Database.DataAttachments.ABILITY_LOADOUT,
			() -> AttachmentType.builder(AbilityLoadout :: empty).
					serialize(AbilityLoadout.CODEC).
					sync(AbilityLoadout.STREAM_CODEC).
					copyOnDeath().
					build());

	public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityCastingState>> ABILITY_CASTING = TYPES.register(
			Database.DataAttachments.ABILITY_CASTING,
			() -> AttachmentType.builder(AbilityCastingState :: empty).
					serialize(AbilityCastingState.CODEC).
					build());

	static void init (final IEventBus bus)
	{
		TYPES.register(bus);
	}
}
