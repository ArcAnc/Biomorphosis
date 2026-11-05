/**
 * @author ArcAnc
 * Created at: 19.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.ability.client;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

final class AbilityKeyMapping extends KeyMapping
{
    AbilityKeyMapping(int slot, int defaultKey)
    {
        super(Database.HotKeys.abilitySlot(slot), KeyConflictContext.IN_GAME, KeyModifier.ALT,
                InputConstants.Type.KEYSYM, defaultKey, Database.HotKeys.CATEGORY);
    }

    @Override
    public void setKeyModifierAndCode(KeyModifier modifier, InputConstants.Key key)
    {
        if (!KeyModifier.isKeyCodeModifier(key))
            super.setKeyModifierAndCode(KeyModifier.ALT, key);
    }
}
