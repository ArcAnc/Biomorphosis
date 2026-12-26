/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.mojang.serialization.Codec;

public record ReceptorConfiguration(ReceptorMode mode, ReceptorSettings settings)
{
	public ReceptorConfiguration
	{
		if (settings.direction() != ReceptorSettings.Direction.BOTH && !mode.fields().contains(ReceptorMode.Field.DIRECTION))
			settings = new ReceptorSettings(settings.source(), settings.recipient(), settings.predicate(), settings.samples(),
					settings.rules(), settings.amount(), settings.interval(), settings.priority(), settings.stock(),
					ReceptorSettings.Direction.BOTH, settings.deny(), settings.sources());
	}

	public static final Codec<ReceptorConfiguration> CODEC = Codec.lazyInitialized(() ->
			ReceptorTypes.MODES.byNameCodec().dispatch(ReceptorConfiguration :: mode,
					mode -> mode.settingsCodec().xmap(settings -> new ReceptorConfiguration(mode, settings), ReceptorConfiguration :: settings)));
}
