/**
 * @author ArcAnc
 * Created at: 06.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

public record SwarmControlLimit(int baseLimit)
{
	public static final ResourceLocation DEFAULT_ID = Database.rl("default");
	public static final Codec<SwarmControlLimit> CODEC = Codec.intRange(0, 10000).fieldOf("base_limit").
			xmap(SwarmControlLimit :: new, SwarmControlLimit :: baseLimit).codec();

	public static int baseLimit(RegistryAccess registries)
	{
		return registries.registryOrThrow(Registration.SwarmControlReg.LIMIT_KEY).
				getOptional(DEFAULT_ID).map(SwarmControlLimit :: baseLimit).orElse(0);
	}
}
