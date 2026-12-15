/**
 * @author ArcAnc
 * Created at: 01.02.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.component.icon;

import com.google.common.primitives.Ints;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public interface Icon
{
    void render(GuiGraphics graphics, int xPos, int yPos, int width, int height);

	default ItemStack tooltipStack()
	{
		return ItemStack.EMPTY;
	}

    class IconParser
    {
		public static ParsedTitle parseTitle(Component title, Optional<Component> iconSource)
		{
			String localizedTitle = title.getString();
			List<Object> titleParts = parse(localizedTitle);
			StringBuilder label = new StringBuilder();
			for (Object part : titleParts)
				if (part instanceof String text)
					label.append(text);

			String localizedIcon = iconSource.map(Component :: getString).orElse("");
			List<Object> iconParts = localizedIcon.equals(localizedTitle) ? titleParts : parse(localizedIcon);
			for (Object part : iconParts)
				if (part instanceof Icon icon)
					return new ParsedTitle(label.toString().trim(), icon);
			return new ParsedTitle(label.toString().trim(), null);
		}

		public record ParsedTitle(String title, @Nullable Icon icon)
		{
		}

        public static List<Object> parse(String text)
        {
            List<Object> result = new ArrayList<>();
            int start = 0;
            Pattern pattern = Pattern.compile("</(item|block|image);(.*?)/>");
            Matcher matcher = pattern.matcher(text);

            while (matcher.find())
            {
                if (matcher.start() > start)
                    result.add(text.substring(start, matcher.start()));

                String type = matcher.group(1);
                String data = matcher.group(2);
                switch (type)
                {
                    case "item":
                        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(data)).orElseThrow();
                        result.add(new ItemIcon(item));
                        break;
                    case "block":
                        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(data)).orElseThrow();
                        result.add(new BlockIcon(block));
                        break;
                    case "image":
                        String[] parts = data.split(";");
                        if (parts.length != 3)
                            throw new IllegalArgumentException("Invalid image format: " + data);
                        int width = Optional.ofNullable(parts[0]).map(Ints :: tryParse).orElse(16);
                        int height = Optional.ofNullable(parts[1]).map(Ints :: tryParse).orElse(16);
                        ResourceLocation image = ResourceLocation.parse(parts[2]);
                        result.add(new ImageIcon(image, width, height));
                        break;
                    default:
                        throw new IllegalArgumentException("Invalid icon type: " + type);
                }
                start = matcher.end();
            }
            if (start < text.length())
                result.add(text.substring(start));

            return result;
        }
    }
}
