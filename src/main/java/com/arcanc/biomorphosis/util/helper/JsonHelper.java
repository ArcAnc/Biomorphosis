/**
 * @author ArcAnc
 * Created at: 01.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.helper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class JsonHelper
{
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private JsonHelper()
	{
	}

	public static JsonObject readObject(Path file) throws IOException
	{
		return GsonHelper.convertToJsonObject(JsonParser.parseString(Files.readString(file)), file.getFileName().toString());
	}

	public static void writeNewObject(Path file, JsonObject object) throws IOException
	{
		@Nullable Path directory = file.getParent();
		if (directory != null)
			Files.createDirectories(directory);
		Files.writeString(file, GSON.toJson(object) + System.lineSeparator(), StandardOpenOption.CREATE_NEW);
	}

	public static int readInteger(JsonObject object, String key, int fallback, int min, int max)
	{
		@Nullable JsonElement value = object.get(key);
		if (value == null)
			return fallback;
		if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber())
		{
			try
			{
				int amount = value.getAsBigDecimal().intValueExact();
				if (amount >= min && amount <= max)
					return amount;
			}
			catch (ArithmeticException | NumberFormatException ignored)
			{
				// Fractions and values outside the integer range are invalid.
			}
		}
		throw new JsonParseException("Expected an integer between " + min + " and " + max + " for " + key);
	}
}
