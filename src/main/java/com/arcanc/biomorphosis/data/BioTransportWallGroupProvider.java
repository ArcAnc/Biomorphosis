/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data;

import com.arcanc.biomorphosis.content.registration.TransportProfileReg;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import com.arcanc.biomorphosis.util.Database;

import java.util.Arrays;

public final class BioTransportWallGroupProvider extends BioRegistryData
{
	private final Entries<InteractionCatalog.WallGroup> groups = entries(TransportProfileReg.WALL_GROUP);

	@Override
	protected void addContent()
	{
		group("blocks", "farm/brush", "farm/honey", "farm/torch", "farm/wax",
				"tissue/spread");
		group("containers", "farm/bottle", "farm/bucket", "farm/empty", "farm/sponge",
				"farm/fish");
		group("entities", "animal/acid", "animal/adrenaline", "animal/cure", "animal/defend",
				"animal/dose", "animal/douse", "animal/dye", "animal/equip",
				"animal/feed", "animal/immune", "animal/lava", "animal/milk",
				"animal/milk_cure", "animal/name", "animal/shear", "animal/stew",
				"tissue/express_speed");
		group("environment", "thermal/cactus", "thermal/campfire", "thermal/corrode", "thermal/extinguish",
				"thermal/freeze", "thermal/melt", "thermal/obsidian", "thermal/oxidize",
				"thermal/thaw");
		group("farming", "water_plants", "farm/fertilize", "farm/harvest", "farm/hydrate",
				"farm/sapling", "farm/sow");
		group("fluids", "tissue/collect_fluid");
		group("hazards", "thermal/trigger", "thermal/prime", "thermal/ignite", "thermal/lightning",
				"thermal/flammable");
		group("heat", "thermal/smelt", "thermal/campfire_heat", "thermal/furnace", "thermal/magma",
				"thermal/dry");
		group("items", "tissue/absorb");
		group("logging", "fell_tree");
		group("mining", "farm/mine", "farm/dig", "farm/shear_block");
		group("signals", "signal/note", "signal/plate", "signal/pulse", "signal/rod",
				"signal/sculk", "signal/solar");
		group("tools", "item_ability");
	}

	private void group(String name, String... reactions)
	{
		this.groups.add(Database.rl(name), new InteractionCatalog.WallGroup(Arrays.stream(reactions).map(Database :: rl).toList()));
	}
}
