/**
 * @author ArcAnc
 * Created at: 27.12.2024
 * Copyright (c) 2024
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.event;

import com.arcanc.biomorphosis.content.ability.CommonAbilitiesHandler;
import com.arcanc.biomorphosis.content.block.block_entity.*;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamber;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChrysalis;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockFluidStorage;
import com.arcanc.biomorphosis.content.block.multiblock.MultiblockTurret;
import com.arcanc.biomorphosis.content.effect.InfestationHandler;
import com.arcanc.biomorphosis.content.entity.BioEntityType;
import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.entity.squad.SwarmArmy;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquadCommands;
import com.arcanc.biomorphosis.content.entity.squad.SwarmSquads;
import com.arcanc.biomorphosis.content.entity.trades.Trades;
import com.arcanc.biomorphosis.content.gui.container_menu.ChestMenu;
import com.arcanc.biomorphosis.content.gui.morpher.MorpherGuiServer;
import com.arcanc.biomorphosis.content.item.BioBucketItem;
import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.mutations.ChrysalisOccupant;
import com.arcanc.biomorphosis.content.mutations.GenomeHandler;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticCommands;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.ballistic.ShellProfile;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionExecutionPlan;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticEvents;
import com.arcanc.biomorphosis.content.transport.vessel.VesselProfiles;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.worldgen.biome.OverworldRegion;
import com.arcanc.biomorphosis.content.worldgen.biome.wastes.WastesSurfaceRuleData;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectEvents;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;

public class CommonEvents
{

    public static void registerCommonEvents(final IEventBus modEventBus)
    {
        modEventBus.addListener(NetworkEngine:: setupMessages);
        modEventBus.addListener(CommonEvents :: registerCapabilitiesEvent);
        modEventBus.addListener(CommonEvents :: registerEntityAttributes);
	    GenomeHandler.register(modEventBus);
	    InfestationHandler.register(modEventBus);
		CommonAbilitiesHandler.register(modEventBus);
		ChestMenu.registerEvents();
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> SquadOrders.clear(event.getServer()));
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CommonEvents :: validateSwarmSpawn);
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CommonEvents :: removeDeadSwarmMember);
		NeoForge.EVENT_BUS.addListener(CommonEvents :: preventChrysalisBlockBreak);
		NeoForge.EVENT_BUS.addListener(CommonEvents :: pauseChrysalisMutation);
		NeoForge.EVENT_BUS.addListener(CommonEvents :: resumeChrysalisMutation);
	    Trades.register(modEventBus);
	    BallisticNetwork.register(modEventBus);

		MorpherGuiServer.register(modEventBus);

		WorldObjectEvents.register(modEventBus);
		PeristalticEvents.register(modEventBus);

		registerCommands();
		
		CommonEvents.registerReloadListeners();
		
        modEventBus.addListener(CommonEvents :: commonSetupEvent);
   }

	private static void preventChrysalisBlockBreak(BlockEvent.BreakEvent event)
	{
		if (ChrysalisOccupant.isLocked(event.getPlayer()))
			event.setCanceled(true);
	}

	private static void pauseChrysalisMutation(PlayerEvent.PlayerLoggedOutEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
			MultiblockChrysalis.pauseOnLogout(player);
	}

	private static void resumeChrysalisMutation(PlayerEvent.PlayerLoggedInEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
			MultiblockChrysalis.resumeOnLogin(player);
	}
    
	private static void removeDeadSwarmMember(LivingDeathEvent event)
	{
		LivingEntity entity = event.getEntity();
		if (entity.level() instanceof ServerLevel level)
			SwarmOwnership.getStoredOwner(entity).ifPresent(owner ->
			{
				SwarmArmy.get(level).release(owner, entity.getUUID());
				SwarmSquads.removeFromExistingData(level, owner, entity.getUUID());
			});
	}

	private static void validateSwarmSpawn(EntityJoinLevelEvent event)
	{
		if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob))
			return;
		SwarmOwnership.getOwner(mob).ifPresent(owner ->
		{
			if (!SwarmArmy.get(level).canAcquire(owner, mob))
				event.setCanceled(true);
		});
	}

    private static void commonSetupEvent(FMLCommonSetupEvent event)
    {
        event.enqueueWork(() ->
        {
            Regions.register(new OverworldRegion(6));
            
            SurfaceRuleManager.addSurfaceRules(SurfaceRuleManager.RuleCategory.OVERWORLD, Database.MOD_ID, WastesSurfaceRuleData.makeRules());
        });
    }
    
    @SuppressWarnings("unchecked")
    private static void registerEntityAttributes(final EntityAttributeCreationEvent event)
    {
        Registration.EntityReg.ENTITY_TYPES.getEntries().stream().
                map(DeferredHolder::get).
                filter(entityType -> LivingEntity.class.isAssignableFrom(entityType.getBaseClass())).
                map(entityType -> (BioEntityType<LivingEntity>)entityType).
                forEach(bioEntityType ->
                        event.put(bioEntityType,
                            bioEntityType.getEntityAttributeProvider().
                                    provide().
                                    build()));
    }

    private static void registerCapabilitiesEvent(final RegisterCapabilitiesEvent event)
    {
        Registration.ItemReg.ITEMS.getEntries().stream().filter(item -> item.get() instanceof BioBucketItem).
                map(DeferredHolder :: get).
                forEach(item -> event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new FluidBucketWrapper(stack), item));

		BioBallisticOrganBlockEntity.registerCapabilities(event);

	    event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new FluidCapsuleItem.CapsuleFluidHandler(stack), Registration.ItemReg.FLUID_CAPSULE.get());

        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_FLUID_STORAGE.get(), BioFluidStorage :: getHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_MULTIBLOCK_FLUID_STORAGE.get(), MultiblockFluidStorage :: getHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_CRUSHER.get(), BioCrusher :: getFluidHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_CRUSHER.get(), BioCrusher :: getItemHandler);
	    event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_SQUEEZER.get(), BioSqueezer :: getFluidHandler);
	    event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_SQUEEZER.get(), BioSqueezer :: getItemHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_STOMACH.get(), BioStomach :: getFluidHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_STOMACH.get(), BioStomach :: getItemHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_CATCHER.get(), BioCatcher :: getFluidHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_FORGE.get(), BioForge :: getItemHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_FORGE.get(), BioForge :: getFluidHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_MULTIBLOCK_CHAMBER.get(), MultiblockChamber :: getItemHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Registration.BETypeReg.BE_CHEST.get(), BioChest :: getItemHandler);
		event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_MULTIBLOCK_TURRET.get(), MultiblockTurret :: getFluidHandler);
	    event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Registration.BETypeReg.BE_MULTIBLOCK_CHRYSALIS.get(), MultiblockChrysalis :: getFluidHandler);
    }

	private static void registerCommands()
	{
		NeoForge.EVENT_BUS.addListener(SwarmSquadCommands :: register);
		NeoForge.EVENT_BUS.addListener(BallisticCommands :: register);
		NeoForge.EVENT_BUS.addListener(PeristalticEvents :: commands);
		NeoForge.EVENT_BUS.addListener(WorldObjectEvents :: commands);
	}
	
	private static void registerReloadListeners()
	{
		NeoForge.EVENT_BUS.addListener(TransportDefinitions :: addReloadListener);
		NeoForge.EVENT_BUS.addListener(InteractionCatalog :: addReloadListener);
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, InteractionExecutionPlan :: positionDrop);
		NeoForge.EVENT_BUS.addListener(VesselProfiles :: addReloadListener);
		NeoForge.EVENT_BUS.addListener(VesselTool :: updatePreviews);
		NeoForge.EVENT_BUS.addListener(ShellProfile :: addReloadListener);
	}
}
