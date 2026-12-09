package com.glamardor.roleplayerschattabs.gui;

import com.glamardor.roleplayerschattabs.chat.Classifier;
import com.glamardor.roleplayerschattabs.config.ConfigScreenMarker;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Cloth Config version of the settings screen.
 *
 * <p>Only ever reached by way of {@link ConfigScreenFactory}, which checks that Cloth is installed
 * first: naming these classes anywhere that runs unconditionally would break the mod for everybody
 * who does not have it.
 */
final class ClothConfigScreens {

	/** Widgets to read back into the config every tick, so the chat follows the edits. */
	private static final List<Runnable> LIVE = new ArrayList<>();

	private ClothConfigScreens() {
	}

	static Screen build(@Nullable Screen parent) {
		TabsConfig config = TabsConfig.get();
		TabsConfig defaults = new TabsConfig();
		LIVE.clear();

		ConfigBuilder builder = ConfigBuilder.create()
				.setParentScreen(parent)
				.setTitle(Component.translatable("roleplayerschattabs.config.title"))
				.setSavingRunnable(() -> {
					LivePreview.markSaved();
					TabsConfig.save();
				});

		// The world stays in view behind the settings, the same in every one of these mods.
		builder.setTransparentBackground(true);
		// One long list with the categories down the side, rather than tabs. Tabbed, the search box
		// only looks inside the tab you are standing in, so finding a setting means knowing which
		// tab it lives in first – which is exactly what a search is for.
		builder.setGlobalized(true);
		builder.setGlobalizedExpanded(true);

		ConfigEntryBuilder entries = builder.entryBuilder();

		ConfigCategory general = category(builder, "general");
		general.addEntry(toggle(entries, "enabled", config.enabled, defaults.enabled,
				value -> config.enabled = value));
		general.addEntry(text(entries, "ooc_prefix", config.oocPrefix, defaults.oocPrefix,
				value -> config.oocPrefix = value, value -> null));
		general.addEntry(toggle(entries, "private_to_ooc", config.privateToOoc, defaults.privateToOoc,
				value -> config.privateToOoc = value));
		general.addEntry(toggle(entries, "remember_tab", config.rememberTab, defaults.rememberTab,
				value -> config.rememberTab = value));
		general.addEntry(slider(entries, "history_limit", config.historyLimit, defaults.historyLimit,
				TabsConfig.MIN_HISTORY, TabsConfig.MAX_HISTORY, value -> config.historyLimit = value,
				Units::lines));

		ConfigCategory lamps = category(builder, "lamps");
		lamps.addEntry(toggle(entries, "lamp_for_other", config.lampForOther, defaults.lampForOther,
				value -> config.lampForOther = value));
		lamps.addEntry(toggle(entries, "lamp_pulse", config.lampPulse, defaults.lampPulse,
				value -> config.lampPulse = value));
		lamps.addEntry(toggle(entries, "hud_lamps", config.hudLamps, defaults.hudLamps,
				value -> config.hudLamps = value));

		ConfigCategory rules = category(builder, "rules");
		rules.addEntry(text(entries, "private_pattern", config.privatePattern, defaults.privatePattern,
				value -> config.privatePattern = value, Classifier::problem));
		rules.addEntry(text(entries, "ooc_pattern", config.oocPattern, defaults.oocPattern,
				value -> config.oocPattern = value, Classifier::problem));
		rules.addEntry(text(entries, "ic_pattern", config.icPattern, defaults.icPattern,
				value -> config.icPattern = value, Classifier::problem));

		Screen built = ConfigScreenMarker.mark(builder.build());
		LivePreview.start(built, LIVE);
		return built;
	}

	// ── helpers ─────────────────────────────────────────────────────────────

	private static ConfigCategory category(ConfigBuilder builder, String name) {
		return builder.getOrCreateCategory(Component.translatable("roleplayerschattabs.category." + name));
	}

	private static Component option(String key) {
		return Component.translatable("roleplayerschattabs.option." + key);
	}

	private static Component tooltip(String key) {
		return Component.translatable("roleplayerschattabs.option." + key + ".tooltip");
	}

	private static me.shedaniel.clothconfig2.gui.entries.BooleanListEntry toggle(
			ConfigEntryBuilder entries, String key, boolean current, boolean fallback,
			Consumer<Boolean> setter) {
		var entry = entries.startBooleanToggle(option(key), current)
				.setDefaultValue(fallback)
				.setTooltip(tooltip(key))
				.setSaveConsumer(setter)
				.build();
		LIVE.add(() -> setter.accept(entry.getValue()));
		return entry;
	}

	/**
	 * A line of text. With a checker, a value it objects to is shown in red, kept from being saved,
	 * and not previewed either: a half-typed rule would otherwise empty a tab on every keystroke.
	 */
	private static me.shedaniel.clothconfig2.gui.entries.StringListEntry text(
			ConfigEntryBuilder entries, String key, String current, String fallback,
			Consumer<String> setter, Function<String, Component> problem) {
		var entry = entries.startStrField(option(key), current)
				.setDefaultValue(fallback)
				.setTooltip(tooltip(key))
				.setErrorSupplier(value -> Optional.ofNullable(problem.apply(value)))
				.setSaveConsumer(setter)
				.build();
		LIVE.add(() -> {
			String value = entry.getValue();
			if (problem.apply(value) == null) {
				setter.accept(value);
			}
		});
		return entry;
	}

	/** Cloth's sliders are whole numbers only, which is why every number here is one. */
	private static me.shedaniel.clothconfig2.gui.entries.IntegerSliderEntry slider(
			ConfigEntryBuilder entries, String key, int current, int fallback, int min, int max,
			Consumer<Integer> setter, Function<Integer, Component> display) {
		var entry = entries.startIntSlider(option(key), clamp(current, min, max), min, max)
				.setDefaultValue(fallback)
				.setTextGetter(display::apply)
				.setTooltip(tooltip(key))
				.setSaveConsumer(setter)
				.build();
		LIVE.add(() -> setter.accept(entry.getValue()));
		return entry;
	}

	private static int clamp(int value, int min, int max) {
		return value < min ? min : Math.min(value, max);
	}
}
