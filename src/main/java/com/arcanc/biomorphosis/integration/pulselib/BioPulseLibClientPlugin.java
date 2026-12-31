/**
 * @author ArcAnc
 * Created at: 05.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.pulselib;

import com.arcanc.biomorphosis.content.ability.hook.client.HookClientHandler;
import com.arcanc.biomorphosis.content.ability.spike.client.SpikeBarrageClientHandler;
import com.arcanc.biomorphosis.content.ability.wave.client.WaveClientHandler;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BallisticOrganRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioCatcherRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioChestRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioCrusherRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioForgeRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioSqueezerRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.BioStomachRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.EggsDecoRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.LureCampfireRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.NorphSourceRenderer;
import com.arcanc.biomorphosis.content.block.block_entity.ber.TransmitterRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockChamberRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockChrysalisRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockMorpherRenderer;
import com.arcanc.biomorphosis.content.block.multiblock.renderer.MultiblockTurretRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.InfestorRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.srf.SeerRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.KsiggRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.LarvaRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.MelonMawRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.QueenGuardRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.QueenRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.SwarmlingRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.TurretProjectileRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.WorkerRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.ZirisProjectileRenderer;
import com.arcanc.biomorphosis.content.entity.renderer.ZirisRenderer;
import com.arcanc.biomorphosis.content.mutations.wings.client.WingsClient;
import com.arcanc.biomorphosis.content.organic_armor.OrganicArmorRenderHandler;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.arcanc.pulselib.api.plugin.IPulseClientPlugin;
import com.arcanc.pulselib.api.plugin.PulsePlugin;
import com.arcanc.pulselib.api.registration.PAttachmentRegistrar;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import com.arcanc.pulselib.api.registration.PPlayerAnimationRegistrar;
import net.minecraft.resources.ResourceLocation;

@PulsePlugin(PulsePlugin.Side.CLIENT)
public final class BioPulseLibClientPlugin implements IPulseClientPlugin
{
	public BioPulseLibClientPlugin()
	{
	}

	@Override
	public ResourceLocation getPluginId()
	{
		return Database.rl("client");
	}

	@Override
	public void registerModels(PModelRegistrar registrar)
	{
		RenderHelper.GenomeRenderer.registerTextures(registrar);
		BallisticOrganRenderer.registerTextures(registrar);
		TransmitterRenderer.registerTextures(registrar);
		BioCatcherRenderer.registerTextures(registrar);
		BioChestRenderer.registerTextures(registrar);
		BioCrusherRenderer.registerTextures(registrar);
		BioForgeRenderer.registerTextures(registrar);
		BioSqueezerRenderer.registerTextures(registrar);
		BioStomachRenderer.registerTextures(registrar);
		EggsDecoRenderer.registerTextures(registrar);
		LureCampfireRenderer.registerTextures(registrar);
		NorphSourceRenderer.registerTextures(registrar);
		MultiblockChamberRenderer.registerTextures(registrar);
		MultiblockChrysalisRenderer.registerTextures(registrar);
		MultiblockMorpherRenderer.registerTextures(registrar);
		MultiblockTurretRenderer.registerTextures(registrar);
		InfestorRenderer.registerTextures(registrar);
		SeerRenderer.registerTextures(registrar);
		KsiggRenderer.registerTextures(registrar);
		LarvaRenderer.registerTextures(registrar);
		QueenGuardRenderer.registerTextures(registrar);
		QueenRenderer.registerTextures(registrar);
		SwarmlingRenderer.registerTextures(registrar);
		TurretProjectileRenderer.registerTextures(registrar);
		ZirisProjectileRenderer.registerTextures(registrar);
		WorkerRenderer.registerTextures(registrar);
		ZirisRenderer.registerTextures(registrar);
		MelonMawRenderer.registerTextures(registrar);
		OrganicArmorRenderHandler.registerTextures(registrar);
		WingsClient.registerResources(registrar);
		HookClientHandler.registerResources(registrar);
		SpikeBarrageClientHandler.registerResources(registrar);
		WaveClientHandler.registerResources(registrar);
	}

	@Override
	public void registerAttachments(PAttachmentRegistrar registrar)
	{
		OrganicArmorRenderHandler.registerLifelessArmor(registrar);
		OrganicArmorRenderHandler.registerOrganicArmor(registrar);
	}

	@Override
	public void registerPlayerAnimations(PPlayerAnimationRegistrar registrar)
	{
		WingsClient.registerFlightAnimation(registrar);
		HookClientHandler.registerAnimation(registrar);
		SpikeBarrageClientHandler.registerAnimation(registrar);
		WaveClientHandler.registerAnimation(registrar);
	}
}
