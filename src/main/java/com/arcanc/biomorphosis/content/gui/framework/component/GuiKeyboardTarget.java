/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

/** Keyboard input is routed to the pointer-selected element by the document's screen host. */
public interface GuiKeyboardTarget
{
	void focusChanged(boolean focused);

	boolean keyPressed(int key, int scanCode, int modifiers);

	boolean charTyped(char character, int modifiers);
}
