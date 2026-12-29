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
import com.arcanc.biomorphosis.content.transport.ballistic.ShellProfile;
import com.arcanc.biomorphosis.data.regSetBuilder.BioRegistryData;
import com.arcanc.biomorphosis.util.Database;

public final class BioBallisticProfilesProvider extends BioRegistryData
{
	private final Entries<ShellProfile> shells = entries(TransportProfileReg.SHELL);

	@Override
	protected void addContent()
	{
		this.shells.add(ShellProfile.STANDARD, new ShellProfile(8, 3, 0.45, false, 0.6, false));
		this.shells.add(Database.rl("permeable"), new ShellProfile(8, 3, 0.45, true, 0.6, false));
		this.shells.add(Database.rl("demolition"), new ShellProfile(8, 3, 0.45, true, 0.6, false));
		this.shells.add(Database.rl("phase"), new ShellProfile(8, 3, 0.45, false, 0.6, true));
	}
}
