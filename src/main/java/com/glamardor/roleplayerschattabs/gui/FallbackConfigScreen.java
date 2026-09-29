package com.glamardor.roleplayerschattabs.gui;

import com.glamardor.roleplayerschattabs.RoleplayersChatTabs;
import com.glamardor.roleplayerschattabs.chat.Classifier;
import com.glamardor.roleplayerschattabs.config.ConfigScreenMarker;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.render.Labels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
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
	private TextFieldWidget search;

	public FallbackConfigScreen(@Nullable Screen parent) {
		super(Text.translatable("roleplayerschattabs.config.title"));
		this.parent = parent;
		ConfigScreenMarker.mark(this);
	}

	/** Leaves the world visible. */
	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
	}

	@Override
	protected void init() {
		search = new TextFieldWidget(this.textRenderer, this.width / 2 - 100, 20, 200, 18,
				Text.translatable("roleplayerschattabs.config.search"));
		search.setPlaceholder(Text.translatable("roleplayerschattabs.config.search")
				.copy().formatted(net.minecraft.util.Formatting.DARK_GRAY));
		search.setText(filter);
		search.setChangedListener(value -> {
			if (!value.equals(filter)) {
				filter = value;
				rebuildList();
			}
		});
		addDrawableChild(search);

		list = new OptionList(this.client, this.width, this.height - 96, 44, 25);
		buildOptions();
		addDrawableChild(list);

		ButtonWidget reset = ButtonWidget.builder(Text.translatable("roleplayerschattabs.config.reset"), button -> {
			config.resetToDefaults();
			clearAndInit();
		}).dimensions(this.width / 2 - 100, this.height - 54, 200, 20).build();
		reset.setTooltip(Tooltip.of(Text.translatable("roleplayerschattabs.config.reset.tooltip")));
		addDrawableChild(reset);

		addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
				.dimensions(this.width / 2 - 100, this.height - 28, 200, 20)
				.build());
	}

	/** Rebuilds only the list, so typing in the search box does not steal the caret from itself. */
	private void rebuildList() {
		remove(list);
		list = new OptionList(this.client, this.width, this.height - 96, 44, 25);
		buildOptions();
		addDrawableChild(list);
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
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 8, 0xFFFFFFFF);
		if (!ConfigScreenFactory.isClothPresent()) {
			context.drawCenteredTextWithShadow(this.textRenderer,
					Text.translatable("roleplayerschattabs.config.no_cloth"), this.width / 2,
					this.height - 66, 0xFF9A9A9A);
		}
	}

	@Override
	public void close() {
		TabsConfig.save();
		MinecraftClient.getInstance().setScreen(parent);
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
			list.addHeader(Text.translatable("roleplayerschattabs.category." + name));
			for (Option option : kept) {
				list.addWidget(option.widget(), option.label());
			}
		}
	}

	/**
	 * A widget together with the key it was built from, which is what the search looks at. The label
	 * is for widgets that do not carry their own name, like a text field; it goes to the left of them.
	 */
	private record Option(String key, ClickableWidget widget, @Nullable Text label) {
		Option(String key, ClickableWidget widget) {
			this(key, widget, null);
		}
	}

	private boolean matches(String key) {
		if (filter.isBlank()) {
			return true;
		}
		String needle = filter.toLowerCase(Locale.ROOT).trim();
		String label = Text.translatable("roleplayerschattabs.option." + key).getString().toLowerCase(Locale.ROOT);
		String tooltip = Text.translatable("roleplayerschattabs.option." + key + ".tooltip")
				.getString().toLowerCase(Locale.ROOT);
		return label.contains(needle) || tooltip.contains(needle) || key.contains(needle);
	}

	private Option toggle(String key, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		return cycle(key, () -> getter.get() ? ScreenTexts.ON : ScreenTexts.OFF,
				() -> setter.accept(!getter.get()));
	}

	private Option cycle(String key, Supplier<Text> value, Runnable onClick) {
		ButtonWidget button = ButtonWidget.builder(label(key, value.get()), widget -> {
			onClick.run();
			widget.setMessage(label(key, value.get()));
		}).dimensions(0, 0, ROW_WIDTH, 20).build();
		button.setTooltip(Tooltip.of(Text.translatable("roleplayerschattabs.option." + key + ".tooltip")));
		return new Option(key, button);
	}

	private Option slider(String key, int current, int min, int max, Consumer<Integer> setter,
			Function<Integer, Text> display) {
		return new Option(key, new OptionSlider(key, current, min, max, setter, display));
	}

	/**
	 * A line of text. With a checker, a value it objects to turns red, says why in its tooltip, and is
	 * not written into the config until it is fixed: a half-typed rule would otherwise empty a tab on
	 * every keystroke.
	 */
	private Option text(String key, String current, Consumer<String> setter, Function<String, Text> problem) {
		Tooltip plain = Tooltip.of(Text.translatable("roleplayerschattabs.option." + key + ".tooltip"));
		TextFieldWidget field = new TextFieldWidget(this.textRenderer, 0, 0, ROW_WIDTH, 18,
				Text.translatable("roleplayerschattabs.option." + key));
		field.setMaxLength(1024);
		field.setText(current);
		field.setTooltip(plain);
		field.setChangedListener(value -> {
			Text error = problem.apply(value);
			field.setEditableColor(error == null ? 0xFFE0E0E0 : 0xFFFF6060);
			field.setTooltip(error == null ? plain : Tooltip.of(error));
			if (error == null) {
				setter.accept(value);
			}
		});
		return new Option(key, field, Text.translatable("roleplayerschattabs.option." + key));
	}

	private static Text label(String key, Text value) {
		return Text.translatable("roleplayerschattabs.option." + key).copy().append(": ").append(value);
	}

	/** Slider over a whole-number range that writes straight back into the config object. */
	private static class OptionSlider extends SliderWidget {
		private final String key;
		private final int min;
		private final int max;
		private final Consumer<Integer> setter;
		private final Function<Integer, Text> display;

		OptionSlider(String key, int current, int min, int max, Consumer<Integer> setter,
				Function<Integer, Text> display) {
			super(0, 0, ROW_WIDTH, 20, Text.empty(),
					MathHelper.clamp((current - min) / (double) (max - min), 0.0, 1.0));
			this.key = key;
			this.min = min;
			this.max = max;
			this.setter = setter;
			this.display = display;
			setTooltip(Tooltip.of(Text.translatable("roleplayerschattabs.option." + key + ".tooltip")));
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

	/**
	 * The list itself.
	 *
	 * <p>Its rows have to be drawn by two different methods. Up to 1.21.8 a row is handed its
	 * position with every draw call; from 1.21.9 it is drawn with only the mouse and keeps its
	 * position itself, behind new getters. Each row implements both: the old one the ordinary way,
	 * the new one under its runtime name {@code method_25343}, which this jar's mappings do not know
	 * and therefore leave as written – so on a new game it overrides exactly the method that game
	 * calls, and on an old one it is an unused extra.
	 */
	private static class OptionList extends ElementListWidget<OptionList.Entry> {
		OptionList(MinecraftClient client, int width, int height, int y, int itemHeight) {
			super(client, width, height, y, itemHeight);
		}

		void addWidget(ClickableWidget widget, @Nullable Text label) {
			addEntry(new WidgetEntry(widget, label));
		}

		void addHeader(Text text) {
			addEntry(new HeaderEntry(text));
		}

		@Override
		public int getRowWidth() {
			return ROW_WIDTH;
		}

		abstract static class Entry extends ElementListWidget.Entry<Entry> {

			@Override
			public void render(DrawContext context, int index, int y, int x, int entryWidth,
					int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
				draw(context, x, y, entryWidth, mouseX, mouseY, tickDelta);
			}

			/** 1.21.9 and later. See the class comment for why it is named like this. */
			@SuppressWarnings("unused")
			public void method_25343(DrawContext context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
				draw(context, NewRows.x(this), NewRows.y(this), NewRows.width(this), mouseX, mouseY, tickDelta);
			}

			abstract void draw(DrawContext context, int x, int y, int width, int mouseX, int mouseY, float tickDelta);
		}

		static class WidgetEntry extends Entry {
			private static final int LABEL_WIDTH = 118;

			private final ClickableWidget widget;
			@Nullable
			private final Text label;

			WidgetEntry(ClickableWidget widget, @Nullable Text label) {
				this.widget = widget;
				this.label = label;
			}

			@Override
			void draw(DrawContext context, int x, int y, int width, int mouseX, int mouseY, float tickDelta) {
				if (label == null) {
					widget.setX(x);
					widget.setY(y);
					widget.setWidth(width);
				} else {
					MinecraftClient client = MinecraftClient.getInstance();
					Labels.draw(context, client.textRenderer, label, x, y + 6, 0xFFE0E0E0, true);
					widget.setX(x + LABEL_WIDTH);
					widget.setY(y + 1);
					widget.setWidth(width - LABEL_WIDTH);
				}
				widget.render(context, mouseX, mouseY, tickDelta);
			}

			@Override
			public List<? extends Element> children() {
				return List.of(widget);
			}

			@Override
			public List<? extends Selectable> selectableChildren() {
				return List.of(widget);
			}
		}

		static class HeaderEntry extends Entry {
			private final Text text;

			HeaderEntry(Text text) {
				this.text = text;
			}

			@Override
			void draw(DrawContext context, int x, int y, int width, int mouseX, int mouseY, float tickDelta) {
				MinecraftClient client = MinecraftClient.getInstance();
				context.drawCenteredTextWithShadow(client.textRenderer, text, x + width / 2, y + 8, 0xFFE0C070);
			}

			@Override
			public List<? extends Element> children() {
				return List.of();
			}

			@Override
			public List<? extends Selectable> selectableChildren() {
				return List.of();
			}
		}
	}

	/**
	 * Where a row sits, on 1.21.9 and later: {@code getContentX}, {@code getContentY} and
	 * {@code getContentWidth} of the row, which do not exist in the mappings this was compiled
	 * against and so are looked up by their runtime names.
	 */
	private static final class NewRows {
		private static final Method X = find("method_73380");
		private static final Method Y = find("method_73382");
		private static final Method WIDTH = find("method_73387");

		@Nullable
		private static Method find(String name) {
			try {
				Method method = ElementListWidget.Entry.class.getMethod(name);
				return method;
			} catch (NoSuchMethodException error) {
				RoleplayersChatTabs.LOGGER.warn("settings list: no {} on this version", name);
				return null;
			}
		}

		private static int call(@Nullable Method method, Object row) {
			if (method == null) {
				return 0;
			}
			try {
				return (int) method.invoke(row);
			} catch (ReflectiveOperationException error) {
				return 0;
			}
		}

		static int x(Object row) {
			return call(X, row);
		}

		static int y(Object row) {
			return call(Y, row);
		}

		static int width(Object row) {
			return call(WIDTH, row);
		}
	}
}
