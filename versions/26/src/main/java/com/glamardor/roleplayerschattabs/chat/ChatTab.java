package com.glamardor.roleplayerschattabs.chat;

/** The three tabs, left to right. */
public enum ChatTab {
	ALL(0xFFE8E8E8),
	IC(0xFFE0C070),
	OOC(0xFF8FB8E6);

	/** The tab's own colour: its name when chosen, and its lamp. */
	public final int accent;

	ChatTab(int accent) {
		this.accent = accent;
	}

	public boolean shows(Category category) {
		return switch (this) {
			case ALL -> true;
			case IC -> category == Category.IC;
			case OOC -> category == Category.OOC;
		};
	}

	public String translationKey() {
		return "roleplayerschattabs.tab." + name().toLowerCase(java.util.Locale.ROOT);
	}

	public ChatTab next() {
		ChatTab[] all = values();
		return all[(ordinal() + 1) % all.length];
	}
}
