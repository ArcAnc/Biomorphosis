/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class GuiTextField extends GuiWidgetElement implements GuiKeyboardTarget
{
	private final EditBox editor;
	private boolean applyingValue;

	public GuiTextField(Font font, int width, int height, Component hint, Consumer<String> changed)
	{
		this(new EditBox(font, width, height, hint), hint, changed);
	}

	private GuiTextField(EditBox editor, Component hint, Consumer<String> changed)
	{
		super(editor, true, editor :: isFocused);
		this.editor = editor;
		editor.setHint(hint);
		editor.setMaxLength(128);
		editor.setResponder(value ->
		{
			invalidate();
			if (!this.applyingValue)
				changed.accept(value);
		});
	}

	public void resize(int width, int height)
	{
		this.editor.setSize(width, height);
		this.width.set(width);
		this.height.set(height);
	}

	public void style(int color, boolean bordered)
	{
		this.editor.setTextColor(color);
		this.editor.setBordered(bordered);
		invalidate();
	}

	public void value(String value)
	{
		if (this.editor.getValue().equals(value))
			return;
		this.applyingValue = true;
		try
		{
			this.editor.setValue(value);
		}
		finally
		{
			this.applyingValue = false;
		}
	}

	@Override
	public void focusChanged(boolean focused)
	{
		this.editor.setFocused(focused);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		return this.editor.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char character, int modifiers)
	{
		return this.editor.charTyped(character, modifiers);
	}
}
