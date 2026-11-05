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
import com.arcanc.biomorphosis.content.ability.IAbility;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.AbilityHelper;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class AbilityHudOverlay
{
    private static final ResourceLocation SLOT_FRAME = Database.rl("textures/gui/ability_hud/slot.png");
    private static final ResourceLocation EMPTY = Database.rl("textures/gui/ability_hud/empty.png");
    private static final ResourceLocation LEFT_DECO = Database.rl("textures/gui/ability_hud/left_deco.png");
    private static final ResourceLocation RIGHT_DECO = Database.rl("textures/gui/ability_hud/right_deco.png");
    private static final int SLOT_SIZE = 18;
    private static final int SLOT_GAP = 1;
    private static final int PANEL_WIDTH = AbilityLoadout.SLOT_COUNT * SLOT_SIZE + (AbilityLoadout.SLOT_COUNT - 1) * SLOT_GAP;
    private static final int ICON_SIZE = 12;
    private static final int ICON_INSET = (SLOT_SIZE - ICON_SIZE) / 2;
    private static final int HUD_GAP = 5;
    private static final int VANILLA_ROW_HEIGHT = 10;
    private static final int MIN_STATUS_HEIGHT = 49;
    private static final long TRANSITION_MS = 125;
    private static final long[] cooldownSeconds = new long[AbilityLoadout.SLOT_COUNT];
    private static final String[] cooldownLabels = new String[AbilityLoadout.SLOT_COUNT];
    private static float origin;
    private static boolean active;
    private static long transitionStarted;

    private AbilityHudOverlay() {}

    public static void reset()
    {
        origin = 0;
        active = false;
        transitionStarted = 0;
    }

    public static float activity()
    {
        long now = Util.getMillis();
        float value = sample(now);
        boolean requested = AbilityHotkeysClient.isAbilityMode();
        if (requested != active)
        {
            origin = value;
            active = requested;
            transitionStarted = now;
        }
        return sample(now);
    }

    private static float sample(long now)
    {
        float progress = Mth.clamp((now - transitionStarted) / (float)TRANSITION_MS, 0, 1);
        return Mth.lerp(progress * progress * (3 - 2 * progress), origin, active ? 1 : 0);
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta)
    {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.player.isSpectator())
            return;
        AbilityLoadout loadout = AbilityHelper.getLoadout(minecraft.player);

        float activity = activity();
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        long gameTime = minecraft.level.getGameTime();
        AbilityCastClientHandler.ClientCast cast = AbilityCastClientHandler.getCast(minecraft.player).orElse(null);
        int x = panelX(graphics.guiWidth());
        int y = panelY(graphics.guiHeight(), minecraft.gui.leftHeight, minecraft.gui.rightHeight);

        int textClearance = minecraft.font.lineHeight + 3;
        if (minecraft.gameMode != null && !minecraft.gameMode.canHurtPlayer())
            textClearance += 14;
        int reservedHeight = graphics.guiHeight() - y + textClearance;
        minecraft.gui.leftHeight = Math.max(minecraft.gui.leftHeight, reservedHeight);
        minecraft.gui.rightHeight = Math.max(minecraft.gui.rightHeight, reservedHeight);

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        float decorationBrightness = 0.6F + activity * 0.4F;
        AbilityHudShader.texture(graphics, LEFT_DECO, -SLOT_SIZE + 2, 0, SLOT_SIZE, SLOT_SIZE,
                activity, decorationBrightness);
        AbilityHudShader.texture(graphics, RIGHT_DECO, PANEL_WIDTH, 0, SLOT_SIZE, SLOT_SIZE,
                activity, decorationBrightness);
        for (int slot = 0; slot < AbilityLoadout.SLOT_COUNT; slot++)
        {
            int slotX = slotX(slot);
            if (slot > 0)
            {
                graphics.fill(slotX - SLOT_GAP, 7, slotX, 11, color(0x222126, 0x33131E, activity));
                graphics.fill(slotX - SLOT_GAP, 8, slotX, 9, color(0x454247, 0x71303C, activity));
            }
            drawSlot(graphics, minecraft, loadout, slot, slotX, 0, activity, gameTime, partialTick, cast);
        }
        graphics.pose().popPose();
    }

    private static int slotX(int slot)
    {
        return slot * (SLOT_SIZE + SLOT_GAP);
    }

    private static int panelX(int guiWidth)
    {
        return Math.max(0, (guiWidth - PANEL_WIDTH) / 2);
    }

    private static int panelY(int guiHeight, int leftHeight, int rightHeight)
    {
        int statusHeight = Math.max(MIN_STATUS_HEIGHT, Math.max(leftHeight, rightHeight));
        int y = guiHeight - statusHeight + VANILLA_ROW_HEIGHT - HUD_GAP - SLOT_SIZE;
        return Mth.clamp(y, 0, Math.max(0, guiHeight - SLOT_SIZE));
    }

    private static void drawSlot(GuiGraphics graphics, Minecraft minecraft, AbilityLoadout loadout, int slot, int x, int y,
                                 float activity, long gameTime, float partialTick, AbilityCastClientHandler.ClientCast cast)
    {
        ResourceLocation id = loadout.slots().get(slot);
        IAbility ability = id == null ? null : AbilityHelper.getAbility(id).orElse(null);
        boolean casting = id != null && cast != null && id.equals(cast.abilityId());
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        float brightness = ability == null ? 0.35F : 0.6F + activity * 0.4F;
        if (casting)
        {
            float pulse = (Mth.sin((gameTime + partialTick) * 0.18F) + 1) * 0.5F;
            brightness = 1.1F + pulse * 0.12F;
        }
        AbilityHudShader.texture(graphics, SLOT_FRAME, 0, 0, SLOT_SIZE, SLOT_SIZE,
                ability == null ? 0 : activity, brightness);

        ResourceLocation icon = ability == null ? null : ability.getIcon().orElse(null);
        if (icon != null)
            AbilityHudShader.icon(graphics, icon, ICON_INSET, ICON_INSET, ICON_SIZE, activity);
        else
            AbilityHudShader.texture(graphics, EMPTY, ICON_INSET, ICON_INSET, ICON_SIZE, ICON_SIZE, 0, 0.18F);

        long remaining = id == null ? 0 : loadout.getRemainingCooldownTicks(id, gameTime);
        if (remaining > 0)
        {
            float ticks = Math.max(0, remaining - partialTick);
            float fraction = Mth.clamp(ticks / Math.max(1, ability == null ? remaining : ability.getCooldownTicks()), 0, 1);
            int covered = Mth.ceil(ICON_SIZE * fraction);
            graphics.fill(ICON_INSET, ICON_INSET, ICON_INSET + ICON_SIZE, ICON_INSET + ICON_SIZE, 0x7008060C);
            graphics.fill(ICON_INSET, ICON_INSET + ICON_SIZE - covered,
                    ICON_INSET + ICON_SIZE, ICON_INSET + ICON_SIZE, 0x9008060C);
            long seconds = (remaining + 19) / 20;
            if (cooldownSeconds[slot] != seconds)
            {
                cooldownSeconds[slot] = seconds;
                cooldownLabels[slot] = Long.toString(seconds);
            }
            String label = cooldownLabels[slot];
            float scale = Math.min(0.75F, ICON_SIZE / (float)Math.max(1, minecraft.font.width(label)));
            drawText(graphics, minecraft, label, SLOT_SIZE / 2, 8, scale, 0xFFFFEEE5);
        }
        if (casting)
        {
            int bottom = ICON_INSET + ICON_SIZE;
            graphics.fill(ICON_INSET, bottom - 1, ICON_INSET + ICON_SIZE, bottom + 1, 0xFF26111B);
            graphics.fill(ICON_INSET, bottom - 1, ICON_INSET + Math.round(ICON_SIZE * cast.progress(gameTime, partialTick)), bottom + 1,
                    color(0xE0E0E0, 0xFFD2AF, activity));
        }
        graphics.pose().popPose();
    }

    private static void drawText(GuiGraphics graphics, Minecraft minecraft, String text, int x, int y, float scale, int color)
    {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 1);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(minecraft.font, text, -minecraft.font.width(text) / 2, 0, color, true);
        graphics.pose().popPose();
    }

    private static int color(int grey, int active, float activity)
    {
        int red = Math.round(Mth.lerp(activity, grey >> 16 & 255, active >> 16 & 255));
        int green = Math.round(Mth.lerp(activity, grey >> 8 & 255, active >> 8 & 255));
        int blue = Math.round(Mth.lerp(activity, grey & 255, active & 255));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
