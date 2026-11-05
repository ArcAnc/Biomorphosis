/**
 * @author ArcAnc
 * Created at: 19.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.content.ability.AbilityLoadout;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SActivateAbility;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyMappingLookup;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class AbilityHotkeysClient
{
    private static final KeyMapping[] HOTKEYS = new KeyMapping[AbilityLoadout.SLOT_COUNT];
    private static final List<Integer> PRESSES = new ArrayList<>();
    private static final KeyMappingLookup LOOKUP = new KeyMappingLookup();
    private static LocalPlayer trackedPlayer;
    private static ClientLevel trackedLevel;

    static
    {
        int[] defaults = {GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3,
                GLFW.GLFW_KEY_4, GLFW.GLFW_KEY_E, GLFW.GLFW_KEY_T};
        for (int slot = 0; slot < HOTKEYS.length; slot++)
            HOTKEYS[slot] = new AbilityKeyMapping(slot, defaults[slot]);
    }

    private AbilityHotkeysClient() {}

    public static void init(IEventBus bus)
    {
        bus.addListener(AbilityHotkeysClient::registerKeys);
        NeoForge.EVENT_BUS.addListener(AbilityHotkeysClient::keyInput);
        NeoForge.EVENT_BUS.addListener(AbilityHotkeysClient::mouseInput);
        NeoForge.EVENT_BUS.addListener(AbilityHotkeysClient::clientTick);
        NeoForge.EVENT_BUS.addListener(AbilityHotkeysClient::loggingOut);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event)
    {
        for (KeyMapping mapping : HOTKEYS)
            event.register(mapping);
    }

    public static Component getKeyLabel(int slot)
    {
        return HOTKEYS[slot].getTranslatedKeyMessage();
    }

    public static boolean canUseAbilities(Minecraft minecraft)
    {
        return minecraft.player != null && minecraft.level != null && minecraft.screen == null &&
                minecraft.getOverlay() == null && minecraft.isWindowActive() &&
                !minecraft.player.isSpectator() && !minecraft.player.isDeadOrDying();
    }

    public static boolean isAbilityMode()
    {
        return canUseAbilities(Minecraft.getInstance()) && Screen.hasAltDown();
    }

    private static void keyInput(InputEvent.Key event)
    {
        if (event.getAction() == GLFW.GLFW_PRESS)
            recordPress(InputConstants.getKey(event.getKey(), event.getScanCode()));
    }

    private static void mouseInput(InputEvent.MouseButton.Post event)
    {
        if (event.getAction() == GLFW.GLFW_PRESS)
            recordPress(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
    }

    private static void recordPress(InputConstants.Key input)
    {
        if (!canUseAbilities(Minecraft.getInstance()))
            return;
        List<KeyMapping> dispatched = LOOKUP.getAll(input);
        for (int slot = 0; slot < HOTKEYS.length; slot++)
            if (HOTKEYS[slot].getKey().equals(input) && dispatched.contains(HOTKEYS[slot]))
            {
                PRESSES.add(slot);
                break;
            }
    }

    private static void clientTick(ClientTickEvent.Post event)
    {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != trackedPlayer || minecraft.level != trackedLevel)
        {
            AbilityHudOverlay.reset();
            AbilityCastClientHandler.clear();
            trackedPlayer = minecraft.player;
            trackedLevel = minecraft.level;
        }

        boolean[] clicked = new boolean[HOTKEYS.length];
        for (int slot = 0; slot < HOTKEYS.length; slot++)
            while (HOTKEYS[slot].consumeClick())
                clicked[slot] = true;

        if (canUseAbilities(minecraft))
        {
            AbilityLoadout loadout = AbilityHelper.getLoadout(minecraft.player);
            for (int slot : PRESSES)
                if (clicked[slot] && loadout.getSlot(slot).isPresent())
                    NetworkEngine.sendToServer(new C2SActivateAbility(slot));
        }
        PRESSES.clear();
    }

    private static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event)
    {
        PRESSES.clear();
        trackedPlayer = null;
        trackedLevel = null;
        for (KeyMapping mapping : HOTKEYS)
            while (mapping.consumeClick()) {}
        AbilityHudOverlay.reset();
        AbilityCastClientHandler.clear();
        HotbarInactiveOverlay.release();
    }
}
