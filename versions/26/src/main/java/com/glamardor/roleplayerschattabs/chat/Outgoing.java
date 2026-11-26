package com.glamardor.roleplayerschattabs.chat;

import com.glamardor.roleplayerschattabs.config.TabsConfig;

/** What happens to a typed line on its way out. */
public final class Outgoing {

	/** The most a chat message may be. Longer, and the server does not refuse it – it disconnects you. */
	public static final int MAX_LENGTH = 256;

	private Outgoing() {
	}

	/** Whether what is typed right now will go out with the (( in front. */
	public static boolean marking() {
		if (!ChatTabs.enabled() || TabsConfig.get().oocPrefix.isEmpty()) {
			return false;
		}
		return switch (ChatTabs.active()) {
			case OOC -> true;
			case ALL -> TabsConfig.get().generalOoc;
			case IC -> false;
		};
	}

	/** How long the input line may be, so that the mark still fits. */
	public static int inputLimit() {
		return marking() ? MAX_LENGTH - TabsConfig.get().oocPrefix.length() : MAX_LENGTH;
	}

	public static String mark(String message) {
		if (!marking()) {
			return message;
		}
		String prefix = TabsConfig.get().oocPrefix;
		// Somebody who typed the brackets themselves out of habit gets them once, not twice.
		if (message.startsWith(prefix)) {
			return message;
		}
		String marked = prefix + message;
		return marked.length() > MAX_LENGTH ? marked.substring(0, MAX_LENGTH) : marked;
	}
}
