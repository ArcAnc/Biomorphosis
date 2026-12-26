/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Set;

/** Controls external reactions only. Groups survive switching to open or closed. */
public record VesselWall(Mode mode, Set<ResourceLocation> groups)
{
	public static final int MAX_GROUPS = 128;
	public static final VesselWall OPEN = new VesselWall(Mode.OPEN, Set.of());
	public static final VesselWall CLOSED = new VesselWall(Mode.CLOSED, Set.of());
	public static final Codec<VesselWall> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			StringRepresentable.fromEnum(Mode :: values).fieldOf("mode").forGetter(VesselWall :: mode),
			ResourceLocation.CODEC.sizeLimitedListOf(MAX_GROUPS).<Set<ResourceLocation>>xmap(Set :: copyOf, groups -> groups.stream().sorted().toList()).
					fieldOf("groups").forGetter(VesselWall :: groups)).
			apply(instance, VesselWall :: new));

	public VesselWall
	{
		groups = Set.copyOf(groups);
		if (groups.size() > MAX_GROUPS)
			throw new IllegalArgumentException("Too many vessel wall groups");
	}

	public boolean external()
	{
		return this.mode == Mode.OPEN || this.mode == Mode.SELECTIVE && !this.groups.isEmpty();
	}

	public boolean permits(ResourceLocation group)
	{
		return this.mode == Mode.OPEN || this.mode == Mode.SELECTIVE && this.groups.contains(group);
	}

	public enum Mode implements StringRepresentable
	{
		OPEN, CLOSED, SELECTIVE;

		public String translationKey()
		{
			return Database.GUI.WorldObjects.WALL + "." + getSerializedName();
		}

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
