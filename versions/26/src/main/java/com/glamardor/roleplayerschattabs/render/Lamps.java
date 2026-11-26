package com.glamardor.roleplayerschattabs.render;

import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The little lamp on a tab: dark when there is nothing new, lit in the tab's colour when there is. */
public final class Lamps {

	/** How wide a lamp is, halo included, so the tabs can leave room for it. */
	public static final int SIZE = 5;

	private static final int OFF = 0xFF3C3C3C;
	private static final long PULSE_MILLIS = 1400L;

	private Lamps() {
	}

	/** Draws a lamp with its top-left corner at x, y. */
	public static void draw(GuiGraphicsExtractor context, int x, int y, int accent, boolean lit) {
		if (!lit) {
			context.fill(x + 1, y + 1, x + 4, y + 4, OFF);
			return;
		}
		float glow = glow();
		int rgb = accent & 0xFFFFFF;
		// The halo: a plus shape one pixel out from the core, fading with the pulse.
		int halo = ((int) (0x30 + 0x70 * glow) << 24) | rgb;
		context.fill(x + 1, y, x + 4, y + 1, halo);
		context.fill(x + 1, y + 4, x + 4, y + 5, halo);
		context.fill(x, y + 1, x + 1, y + 4, halo);
		context.fill(x + 4, y + 1, x + 5, y + 4, halo);
		context.fill(x + 1, y + 1, x + 4, y + 4, 0xFF000000 | scale(rgb, 0.7f + 0.3f * glow));
		// A white-hot centre, the way a bulb looks when it is on.
		context.fill(x + 2, y + 2, x + 3, y + 3, 0xFF000000 | mix(rgb, 0xFFFFFF, 0.35f + 0.4f * glow));
	}

	/** 1 at the brightest, 0 at the dimmest; always 1 when the pulse is turned off. */
	private static float glow() {
		if (!TabsConfig.get().lampPulse) {
			return 1f;
		}
		long since = System.currentTimeMillis() - ChatTabs.litSince();
		double phase = (since % PULSE_MILLIS) / (double) PULSE_MILLIS;
		return (float) (0.5 + 0.5 * Math.cos(phase * Math.PI * 2));
	}

	private static int scale(int rgb, float factor) {
		int r = (int) (((rgb >> 16) & 0xFF) * factor);
		int g = (int) (((rgb >> 8) & 0xFF) * factor);
		int b = (int) ((rgb & 0xFF) * factor);
		return (r << 16) | (g << 8) | b;
	}

	private static int mix(int from, int to, float amount) {
		int r = (int) (((from >> 16) & 0xFF) * (1 - amount) + ((to >> 16) & 0xFF) * amount);
		int g = (int) (((from >> 8) & 0xFF) * (1 - amount) + ((to >> 8) & 0xFF) * amount);
		int b = (int) ((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
		return (r << 16) | (g << 8) | b;
	}
}
