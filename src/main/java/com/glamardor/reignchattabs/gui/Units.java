package com.glamardor.reignchattabs.gui;

import net.minecraft.text.Text;

/** Captions for slider values, shared by both settings screens. */
final class Units {

	private Units() {
	}

	static Text lines(int value) {
		return Text.translatable("reignchattabs.unit.lines", value);
	}
}
