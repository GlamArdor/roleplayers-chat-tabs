package com.glamardor.roleplayerschattabs.render;

import com.glamardor.roleplayerschattabs.RoleplayersChatTabs;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.lang.reflect.Method;

/**
 * Writes a line of the game's own text, on any version in the range.
 *
 * <p>Reflection, for one narrow and unavoidable reason: {@code DrawContext.drawText} returned the
 * width it had drawn until 1.21.6 and returns nothing after it. Nothing else about the call
 * changed, but a return type is part of a method's signature in bytecode, so a jar compiled
 * against either side cannot call the other. Looking the method up by its arguments sidesteps it.
 *
 * <p>Found once and cached. If it cannot be found at all the tabs simply go without their names.
 */
public final class Labels {

	private static final Method DRAW_TEXT = findDrawText();

	private Labels() {
	}

	private static Method findDrawText() {
		for (Method method : DrawContext.class.getMethods()) {
			Class<?>[] parameters = method.getParameterTypes();
			if (parameters.length == 6
					&& parameters[0] == TextRenderer.class
					&& parameters[1] == Text.class
					&& parameters[2] == int.class
					&& parameters[3] == int.class
					&& parameters[4] == int.class
					&& parameters[5] == boolean.class) {
				method.setAccessible(true);
				return method;
			}
		}
		RoleplayersChatTabs.LOGGER.warn("no way to draw text on this version; the chat tabs will go without their names");
		return null;
	}

	public static void draw(DrawContext context, TextRenderer font, Text text, int x, int y,
			int color, boolean shadow) {
		if (DRAW_TEXT == null) {
			return;
		}
		try {
			DRAW_TEXT.invoke(context, font, text, x, y, color, shadow);
		} catch (Throwable error) {
			RoleplayersChatTabs.LOGGER.warn("could not draw a line of text", error);
		}
	}
}
