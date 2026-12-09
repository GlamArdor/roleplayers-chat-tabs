package com.glamardor.roleplayerschattabs.config;

import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Plain settings holder, kept as JSON in the game's config directory.
 *
 * <p>Free of Cloth Config and Mod Menu types on purpose: both are optional, and the mod has to run
 * with neither installed. Every value is a whole number, a switch or a line of text, because
 * Cloth's sliders are whole numbers only.
 */
public class TabsConfig {

	// ── General ──────────────────────────────────────────────────────────────

	/** Master switch. Off, the chat is the game's own again: one list, no tabs, nothing added. */
	public boolean enabled = true;

	/**
	 * What the server takes as the mark of out-of-character talk. Put in front of everything said
	 * from the out-of-character tab, and in the general tab while its switch is on. The server
	 * closes the brackets by itself.
	 */
	public String oocPrefix = "((";

	/** Private messages from /tell and the like go to the out-of-character tab: they are not the story. */
	public boolean privateToOoc = true;

	/** Opens the chat on the tab it was left on, including after a restart. */
	public boolean rememberTab = true;

	/**
	 * How many lines each of the in-character and out-of-character tabs keeps. Separate from the
	 * game's own hundred, so a burst of command output does not push the scene out of its tab.
	 */
	public int historyLimit = 500;

	// ── Lamps ────────────────────────────────────────────────────────────────

	/**
	 * Lights the general tab's lamp for lines that no other tab has – command output, plugin
	 * notices. Off, only the in-character and out-of-character lamps ever light.
	 */
	public boolean lampForOther = true;

	/** A lit lamp breathes rather than just sitting there. */
	public boolean lampPulse = true;

	/** Shows the lit lamps above the hotbar line while the chat is closed. */
	public boolean hudLamps = true;

	// ── Rules ────────────────────────────────────────────────────────────────

	/**
	 * Private messages. Checked first. Leaves anything starting with a character number alone: a
	 * whisper said in character looks much the same and belongs to the scene.
	 */
	public String privatePattern = DEFAULT_PRIVATE;

	/** Out-of-character lines. Checked second, so a character's (( )) never lands in the scene. */
	public String oocPattern = DEFAULT_OOC;

	/** In-character lines. Checked last: anything the two above did not take, that looks like the scene. */
	public String icPattern = DEFAULT_IC;

	// ── Remembered between sessions ──────────────────────────────────────────

	/** Where the chat was left. */
	public ChatTab activeTab = ChatTab.ALL;

	/** The general tab's (( switch. */
	public boolean generalOoc = false;

	// ── Bookkeeping ──────────────────────────────────────────────────────────

	/**
	 * Deliberately starts at zero rather than at the current version: Gson runs the field
	 * initialisers and then overwrites only what the file actually contains, so a default of
	 * "current" would mark every old file as already migrated.
	 */
	public int configVersion = 0;

	private static final int CURRENT_VERSION = 1;

	/** {@code Кто шепчет вам: …}, {@code Вы прошептали Кому: …} and the game's own English wording. */
	public static final String DEFAULT_PRIVATE =
			"^(?!\\[(?:\\d+|<none>)\\] )(?:.{1,48}? шепчет вам: |Вы прошептали .{1,48}?: |.{1,48}? whispers to you: |You whisper to .{1,48}?: )";

	/** {@code [3] Имя: ((…))}, and the plain {@code <Ник> …} of worlds without a roleplay chat. */
	public static final String DEFAULT_OOC = "^\\[(?:\\d+|<none>)\\] [^:]{1,64}: ?\\(\\(|^<[^>]{1,40}> ";

	/**
	 * Everything said or done by a character carries its number in square brackets up front
	 * ({@code <none>} for a character without one); a description of the scene ends in
	 * {@code (([3] Имя))} instead.
	 */
	public static final String DEFAULT_IC =
			"^\\[(?:\\d+|<none>)\\] |\\(\\(\\[(?:\\d+|<none>)\\] [^()]{1,64}\\)\\)\\s*$";

	public static final int MIN_HISTORY = 100;
	public static final int MAX_HISTORY = 2000;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH =
			FabricLoader.getInstance().getConfigDir().resolve("roleplayers_chat_tabs.json");
	private static final Path OLD_PATH =
			FabricLoader.getInstance().getConfigDir().resolve("reign_chat_tabs.json");

	private static TabsConfig instance;

	public static TabsConfig get() {
		if (instance == null) {
			load();
		}
		return instance;
	}

	public static void load() {
		TabsConfig loaded = null;
		try {
			// 1.0.0 was called Reign Chat Tabs and kept its settings under that name.
			Path source = Files.exists(PATH) || !Files.exists(OLD_PATH) ? PATH : OLD_PATH;
			if (Files.exists(source)) {
				try (Reader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
					JsonElement tree = JsonParser.parseReader(reader);
					if (tree != null && tree.isJsonObject()) {
						migrate(tree.getAsJsonObject());
						loaded = GSON.fromJson(tree, TabsConfig.class);
					}
				}
			}
		} catch (Exception ignored) {
			loaded = null;
		}
		instance = loaded != null ? loaded : new TabsConfig();
		instance.sanitize();
		save();
	}

	public static void save() {
		if (instance == null) {
			instance = new TabsConfig();
		}
		instance.sanitize();
		try {
			Files.createDirectories(PATH.getParent());
			// UTF-8 spelled out: the rules are Russian, and the platform default on Windows is not.
			try (Writer writer = Files.newBufferedWriter(PATH, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, writer);
			}
		} catch (Exception ignored) {
		}
	}

	/** Nothing to move yet; here so the first change has a place to go. */
	private static void migrate(JsonObject json) {
	}

	/** Fills in anything a hand-edited or older file left null or out of range. */
	private void sanitize() {
		configVersion = CURRENT_VERSION;
		if (oocPrefix == null) {
			oocPrefix = "((";
		}
		if (privatePattern == null) {
			privatePattern = DEFAULT_PRIVATE;
		}
		if (oocPattern == null) {
			oocPattern = DEFAULT_OOC;
		}
		if (icPattern == null) {
			icPattern = DEFAULT_IC;
		}
		if (activeTab == null) {
			activeTab = ChatTab.ALL;
		}
		historyLimit = clamp(historyLimit, MIN_HISTORY, MAX_HISTORY);
	}

	private static int clamp(int value, int min, int max) {
		return value < min ? min : Math.min(value, max);
	}

	/** Puts every setting back to its default, in place. Which tab is open is not a setting and stays. */
	public void resetToDefaults() {
		ChatTab tab = activeTab;
		boolean ooc = generalOoc;
		copyInto(new TabsConfig(), this);
		activeTab = tab;
		generalOoc = ooc;
		save();
	}

	/** Copies every public field across. */
	public static void copyInto(TabsConfig from, TabsConfig to) {
		for (Field field : TabsConfig.class.getFields()) {
			if (Modifier.isStatic(field.getModifiers())) {
				continue;
			}
			try {
				field.set(to, field.get(from));
			} catch (IllegalAccessException ignored) {
			}
		}
	}

	/** @return a detached copy, for previewing edits that can still be discarded. */
	public TabsConfig copy() {
		TabsConfig copy = new TabsConfig();
		copyInto(this, copy);
		return copy;
	}
}
