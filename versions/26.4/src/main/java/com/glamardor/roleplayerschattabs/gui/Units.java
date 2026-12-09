package com.glamardor.roleplayerschattabs.gui;

import net.minecraft.network.chat.Component;

/** Captions for slider values, shared by both settings screens. */
final class Units {

	private Units() {
	}

	static Component lines(int value) {
		return Component.translatable("roleplayerschattabs.unit.lines", value);
	}
}
