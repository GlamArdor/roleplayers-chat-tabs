package com.glamardor.roleplayerschattabs.chat;

import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Which tab is open, which lamps are lit, and what each tab has to show.
 *
 * <p>The game's own message list stays exactly as it was and is what the general tab shows, so
 * anything else that reads or edits the chat keeps working. The in-character and out-of-character
 * tabs keep their own lists on top of it, newest first like the game's: the game only holds a
 * hundred lines, and on a busy server a minute of command output would otherwise empty the scene.
 *
 * <p>Switching tabs does not move a single line; it only changes which of these lists the game
 * rebuilds its visible lines from.
 */
public final class ChatTabs {

	private static final List<ChatHudLine> IC_LINES = new ArrayList<>();
	private static final List<ChatHudLine> OOC_LINES = new ArrayList<>();
	private static final Set<ChatTab> LIT = EnumSet.noneOf(ChatTab.class);

	/** Every line is looked at twice in a row – once to show, once to store – so the last answer is kept. */
	@Nullable
	private static ChatHudLine lastLine;
	private static Category lastCategory = Category.OTHER;

	private static ChatTab active = ChatTab.ALL;
	private static long litSince;

	private ChatTabs() {
	}

	public static void load() {
		TabsConfig config = TabsConfig.get();
		active = config.rememberTab ? config.activeTab : ChatTab.ALL;
	}

	public static boolean enabled() {
		return TabsConfig.get().enabled;
	}

	public static ChatTab active() {
		return enabled() ? active : ChatTab.ALL;
	}

	public static boolean isLit(ChatTab tab) {
		return LIT.contains(tab);
	}

	public static boolean anyLit() {
		return !LIT.isEmpty();
	}

	/** When the most recent lamp came on, so the pulse starts from bright rather than anywhere. */
	public static long litSince() {
		return litSince;
	}

	public static Category categoryOf(ChatHudLine line) {
		if (line != lastLine) {
			lastLine = line;
			lastCategory = Classifier.classify(line.content());
		}
		return lastCategory;
	}

	/** Whether a new line goes on screen right now. */
	public static boolean shows(ChatHudLine line) {
		return active().shows(categoryOf(line));
	}

	/** A new line has been added to the game's history: file it, and light the lamp if it went unseen. */
	public static void stored(ChatHudLine line) {
		Category category = categoryOf(line);
		switch (category) {
			case IC -> push(IC_LINES, line);
			case OOC -> push(OOC_LINES, line);
			default -> {
			}
		}
		if (!enabled()) {
			return;
		}
		ChatTab tab = active;
		if (tab.shows(category)) {
			return;
		}
		boolean lit = false;
		for (ChatTab other : ChatTab.values()) {
			if (other != ChatTab.ALL && other != tab && other.shows(category)) {
				lit |= light(other);
			}
		}
		// The general tab lights only for what has no tab of its own: a scene line seen from the
		// out-of-character tab already lights the scene's lamp, and two lamps for one line is noise.
		if (category == Category.OTHER && TabsConfig.get().lampForOther) {
			lit |= light(ChatTab.ALL);
		}
		if (lit) {
			litSince = System.currentTimeMillis();
		}
	}

	private static boolean light(ChatTab tab) {
		return LIT.add(tab);
	}

	private static void push(List<ChatHudLine> list, ChatHudLine line) {
		list.add(0, line);
		int limit = TabsConfig.get().historyLimit;
		while (list.size() > limit) {
			list.remove(list.size() - 1);
		}
	}

	/**
	 * @return the lines the open tab is rebuilt from, newest first, or null when that is simply the
	 * game's own list and the game can do it itself.
	 */
	@Nullable
	public static List<ChatHudLine> linesToShow() {
		return switch (active()) {
			case ALL -> null;
			case IC -> IC_LINES;
			case OOC -> OOC_LINES;
		};
	}

	public static void select(ChatTab tab) {
		active = tab;
		if (tab == ChatTab.ALL) {
			// Everything is in view there, so there is nothing left unseen anywhere.
			LIT.clear();
		} else {
			LIT.remove(tab);
		}
		TabsConfig config = TabsConfig.get();
		if (config.activeTab != tab) {
			config.activeTab = tab;
			TabsConfig.save();
		}
		MinecraftClient.getInstance().inGameHud.getChatHud().reset();
	}

	/** The game emptied its chat (a new server, or F3+D): the tabs follow. */
	public static void cleared() {
		IC_LINES.clear();
		OOC_LINES.clear();
		LIT.clear();
		lastLine = null;
	}

	/** After the rules or the switch changed: shows the open tab again the way it now is. */
	public static void refresh() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.inGameHud != null) {
			client.inGameHud.getChatHud().reset();
		}
	}
}
