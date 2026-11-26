package com.glamardor.roleplayerschattabs.gui;

import com.glamardor.roleplayerschattabs.chat.Classifier;
import com.glamardor.roleplayerschattabs.config.ConfigScreenMarker;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The settings screen used when Cloth Config is not installed.
 *
 * <p>Same shape as the Cloth one on purpose: one long list with the section names in it, a search
 * box that looks through all of them at once, nothing hidden behind tabs, and no save button –
 * every widget writes straight into the live config as it is changed, so the chat behind it
 * follows along.
 *
 * <p>Nothing is drawn behind it either: the world stays in view.
 */
public class FallbackConfigScreen extends Screen {

	private static final int ROW_WIDTH = 310;

	@Nullable
	private final Screen parent;
	private final TabsConfig config = TabsConfig.get();
	private String filter = "";
	private OptionList list;
	private EditBox search;

	public FallbackConfigScreen(@Nullable Screen parent) {
		super(Component.translatable("roleplayerschattabs.config.title"));
		this.parent = parent;
		ConfigScreenMarker.mark(this);
	}

	/** Leaves the world visible. */
	@Override
	public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
	}

	@Override
	protected void init() {
		search = new EditBox(this.font, this.width / 2 - 100, 20, 200, 18,
				Component.translatable("roleplayerschattabs.config.search"));
		search.setHint(Component.translatable("roleplayerschattabs.config.search")
				.copy().withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(filter);
		search.setResponder(value -> {
			if (!value.equals(filter)) {
				filter = value;
				rebuildList();
			}
		});
		addRenderableWidget(search);

		list = new OptionList(this.minecraft, this.width, this.height - 96, 44, 25);
		buildOptions();
		addRenderableWidget(list);

		Button reset = Button.builder(Component.translatable("roleplayerschattabs.config.reset"), button -> {
			config.resetToDefaults();
			rebuildWidgets();
		}).bounds(this.width / 2 - 100, this.height - 54, 200, 20).build();
		reset.setTooltip(Tooltip.create(Component.translatable("roleplayerschattabs.config.reset.tooltip")));
		addRenderableWidget(reset);

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(this.width / 2 - 100, this.height - 28, 200, 20)
				.build());
	}

	/** Rebuilds only the list, so typing in the search box does not steal the caret from itself. */
	private void rebuildList() {
		removeWidget(list);
		list = new OptionList(this.minecraft, this.width, this.height - 96, 44, 25);
		buildOptions();
		addRenderableWidget(list);
		setFocused(search);
	}

	private void buildOptions() {
		Section general = new Section("general");
		general.add(toggle("enabled", () -> config.enabled, value -> config.enabled = value));
		general.add(text("ooc_prefix", config.oocPrefix, value -> config.oocPrefix = value, value -> null));
		general.add(toggle("private_to_ooc", () -> config.privateToOoc, value -> config.privateToOoc = value));
		general.add(toggle("remember_tab", () -> config.rememberTab, value -> config.rememberTab = value));
		general.add(slider("history_limit", config.historyLimit, TabsConfig.MIN_HISTORY, TabsConfig.MAX_HISTORY,
				value -> config.historyLimit = value, Units::lines));
		general.flush();

		Section lamps = new Section("lamps");
		lamps.add(toggle("lamp_for_other", () -> config.lampForOther, value -> config.lampForOther = value));
		lamps.add(toggle("lamp_pulse", () -> config.lampPulse, value -> config.lampPulse = value));
		lamps.add(toggle("hud_lamps", () -> config.hudLamps, value -> config.hudLamps = value));
		lamps.flush();

		Section rules = new Section("rules");
		rules.add(text("private_pattern", config.privatePattern, value -> config.privatePattern = value,
				Classifier::problem));
		rules.add(text("ooc_pattern", config.oocPattern, value -> config.oocPattern = value,
				Classifier::problem));
		rules.add(text("ic_pattern", config.icPattern, value -> config.icPattern = value,
				Classifier::problem));
		rules.flush();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		super.extractRenderState(context, mouseX, mouseY, delta);
		context.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		if (!ConfigScreenFactory.isClothPresent()) {
			context.centeredText(this.font, Component.translatable("roleplayerschattabs.config.no_cloth"),
					this.width / 2, this.height - 66, 0xFF9A9A9A);
		}
	}

	@Override
	public void onClose() {
		TabsConfig.save();
		this.minecraft.gui.setScreen(parent);
	}

	// ── Building blocks ──────────────────────────────────────────────────────

	/**
	 * One section of the list, held back until it is known whether the search left anything in it –
	 * a heading over nothing is worse than no heading.
	 */
	private final class Section {
		private final String name;
		private final List<Option> kept = new ArrayList<>();

		private Section(String name) {
			this.name = name;
		}

		void add(Option option) {
			if (matches(option.key())) {
				kept.add(option);
			}
		}

		void flush() {
			if (kept.isEmpty()) {
				return;
			}
			list.addHeader(Component.translatable("roleplayerschattabs.category." + name));
			for (Option option : kept) {
				list.addWidget(option.widget(), option.label());
			}
		}
	}

	/**
	 * A widget together with the key it was built from, which is what the search looks at. The label
	 * is for widgets that do not carry their own name, like a text field; it goes to the left of them.
	 */
	private record Option(String key, AbstractWidget widget, @Nullable Component label) {
		Option(String key, AbstractWidget widget) {
			this(key, widget, null);
		}
	}

	private boolean matches(String key) {
		if (filter.isBlank()) {
			return true;
		}
		String needle = filter.toLowerCase(Locale.ROOT).trim();
		String label = Component.translatable("roleplayerschattabs.option." + key).getString().toLowerCase(Locale.ROOT);
		String tooltip = Component.translatable("roleplayerschattabs.option." + key + ".tooltip")
				.getString().toLowerCase(Locale.ROOT);
		return label.contains(needle) || tooltip.contains(needle) || key.contains(needle);
	}

	private Option toggle(String key, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		return cycle(key, () -> getter.get() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF,
				() -> setter.accept(!getter.get()));
	}

	private Option cycle(String key, Supplier<Component> value, Runnable onClick) {
		Button button = Button.builder(label(key, value.get()), widget -> {
			onClick.run();
			widget.setMessage(label(key, value.get()));
		}).bounds(0, 0, ROW_WIDTH, 20).build();
		button.setTooltip(Tooltip.create(Component.translatable("roleplayerschattabs.option." + key + ".tooltip")));
		return new Option(key, button);
	}

	private Option slider(String key, int current, int min, int max, Consumer<Integer> setter,
			Function<Integer, Component> display) {
		return new Option(key, new OptionSlider(key, current, min, max, setter, display));
	}

	/**
	 * A line of text. With a checker, a value it objects to turns red, says why in its tooltip, and is
	 * not written into the config until it is fixed: a half-typed rule would otherwise empty a tab on
	 * every keystroke.
	 */
	private Option text(String key, String current, Consumer<String> setter, Function<String, Component> problem) {
		Tooltip plain = Tooltip.create(Component.translatable("roleplayerschattabs.option." + key + ".tooltip"));
		EditBox field = new EditBox(this.font, 0, 0, ROW_WIDTH, 18,
				Component.translatable("roleplayerschattabs.option." + key));
		field.setMaxLength(1024);
		field.setValue(current);
		field.setTooltip(plain);
		field.setResponder(value -> {
			Component error = problem.apply(value);
			field.setTextColor(error == null ? 0xFFE0E0E0 : 0xFFFF6060);
			field.setTooltip(error == null ? plain : Tooltip.create(error));
			if (error == null) {
				setter.accept(value);
			}
		});
		return new Option(key, field, Component.translatable("roleplayerschattabs.option." + key));
	}

	private static Component label(String key, Component value) {
		return Component.translatable("roleplayerschattabs.option." + key).copy().append(": ").append(value);
	}

	/** Slider over a whole-number range that writes straight back into the config object. */
	private static class OptionSlider extends AbstractSliderButton {
		private final String key;
		private final int min;
		private final int max;
		private final Consumer<Integer> setter;
		private final Function<Integer, Component> display;

		OptionSlider(String key, int current, int min, int max, Consumer<Integer> setter,
				Function<Integer, Component> display) {
			super(0, 0, ROW_WIDTH, 20, Component.empty(),
					Mth.clamp((current - min) / (double) (max - min), 0.0, 1.0));
			this.key = key;
			this.min = min;
			this.max = max;
			this.setter = setter;
			this.display = display;
			setTooltip(Tooltip.create(Component.translatable("roleplayerschattabs.option." + key + ".tooltip")));
			updateMessage();
		}

		private int currentValue() {
			return (int) Math.round(min + (max - min) * this.value);
		}

		@Override
		protected void updateMessage() {
			setMessage(label(key, display.apply(currentValue())));
		}

		@Override
		protected void applyValue() {
			setter.accept(currentValue());
		}
	}

	/** The list itself. Each row keeps its own position; it is handed only the mouse when drawn. */
	private static class OptionList extends ContainerObjectSelectionList<OptionList.Entry> {
		OptionList(Minecraft client, int width, int height, int y, int itemHeight) {
			super(client, width, height, y, itemHeight);
		}

		void addWidget(AbstractWidget widget, @Nullable Component label) {
			addEntry(new WidgetEntry(widget, label));
		}

		void addHeader(Component text) {
			addEntry(new HeaderEntry(text));
		}

		@Override
		public int getRowWidth() {
			return ROW_WIDTH;
		}

		abstract static class Entry extends ContainerObjectSelectionList.Entry<Entry> {
		}

		static class WidgetEntry extends Entry {
			private static final int LABEL_WIDTH = 118;

			private final AbstractWidget widget;
			@Nullable
			private final Component label;

			WidgetEntry(AbstractWidget widget, @Nullable Component label) {
				this.widget = widget;
				this.label = label;
			}

			@Override
			public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
				int x = getContentX();
				int y = getContentY();
				int width = getContentWidth();
				if (label == null) {
					widget.setX(x);
					widget.setY(y);
					widget.setWidth(width);
				} else {
					Minecraft client = Minecraft.getInstance();
					context.text(client.font, label, x, y + 6, 0xFFE0E0E0, true);
					widget.setX(x + LABEL_WIDTH);
					widget.setY(y + 1);
					widget.setWidth(width - LABEL_WIDTH);
				}
				widget.extractRenderState(context, mouseX, mouseY, tickDelta);
			}

			@Override
			public List<? extends GuiEventListener> children() {
				return List.of(widget);
			}

			@Override
			public List<? extends NarratableEntry> narratables() {
				return List.of(widget);
			}
		}

		static class HeaderEntry extends Entry {
			private final Component text;

			HeaderEntry(Component text) {
				this.text = text;
			}

			@Override
			public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
				Minecraft client = Minecraft.getInstance();
				context.centeredText(client.font, text, getContentX() + getContentWidth() / 2, getContentY() + 8, 0xFFE0C070);
			}

			@Override
			public List<? extends GuiEventListener> children() {
				return List.of();
			}

			@Override
			public List<? extends NarratableEntry> narratables() {
				return List.of();
			}
		}
	}
}
