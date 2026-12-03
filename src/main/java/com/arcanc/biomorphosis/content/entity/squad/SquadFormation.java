/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.util.Database;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

public enum SquadFormation implements StringRepresentable
{
	LINE(Database.SquadControl.LINE),
	BLOCK(Database.SquadControl.BLOCK),
	COLUMN(Database.SquadControl.COLUMN);

	private static final StringRepresentable.EnumCodec<SquadFormation> CODEC = StringRepresentable.fromEnum(SquadFormation :: values);
	private final String translation;

	SquadFormation(String translation)
	{
		this.translation = translation;
	}

	public static SquadFormation read(String name)
	{
		return CODEC.byName(name, BLOCK);
	}

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}

	public Component label()
	{
		return Component.translatable(this.translation);
	}

	Vec3 offset(int index, int count, double spacing)
	{
		if (this == LINE)
			return new Vec3((index - (count - 1) * 0.5) * spacing, 0, 0);

		int columns = this == COLUMN ? 1 : (int) Math.ceil(Math.sqrt(count));
		int row = index / columns;
		int rowSize = Math.min(columns, count - row * columns);
		double side = (index % columns - (rowSize - 1) * 0.5) * spacing;
		double back = ((Math.ceilDiv(count, columns) - 1) * 0.5 - row) * spacing;
		return new Vec3(side, 0, back);
	}
}
