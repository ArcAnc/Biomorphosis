/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** A registered receptor strategy. Submit work to the planner without accessing resource owners. */
public interface ReceptorMode
{
	String translationKey();

	int color();

	double shape();

	List<Field> fields();

	default int defaultAmount()
	{
		return ReceptorSettings.DEFAULT.amount();
	}

	default MapCodec<ReceptorSettings> settingsCodec()
	{
		return ReceptorSettings.CODEC;
	}

	void contribute(ReceptorObject object, Planner planner);

	interface Planner
	{
		void offer(ReceptorObject receptor);

		void request(ReceptorObject receptor);

		void restrict(ReceptorObject receptor, Passage passage);
	}

	@FunctionalInterface
	interface Passage
	{
		boolean allows(ServerLevel level, TransportResource resource, boolean forward);
	}

	enum Field
	{
		SOURCE(Database.GUI.Receptors.SOURCE),
		RECIPIENT(Database.GUI.Receptors.RECIPIENT),
		SAMPLE(Database.GUI.Receptors.SAMPLE_LABEL),
		AMOUNT(Database.GUI.Receptors.AMOUNT),
		INTERVAL(Database.GUI.Receptors.INTERVAL),
		PRIORITY(Database.GUI.Receptors.PRIORITY),
		RESERVE(Database.GUI.Receptors.RESERVE),
		TARGET_STOCK(Database.GUI.Receptors.TARGET_STOCK),
		EXTRACTION(Database.GUI.Receptors.EXTRACTION),
		DIRECTION(Database.GUI.Receptors.DIRECTION),
		DENY(Database.GUI.Receptors.DENY),
		SOURCES(Database.GUI.Receptors.SOURCES);

		private final String translationKey;

		Field(String translationKey)
		{
			this.translationKey = translationKey;
		}

		public String translationKey()
		{
			return this.translationKey;
		}
	}
}
