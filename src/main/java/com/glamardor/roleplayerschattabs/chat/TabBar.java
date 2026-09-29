package com.glamardor.roleplayerschattabs.chat;

import com.glamardor.roleplayerschattabs.compat.ClickHook;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.mixin.ChatScreenAccessor;
import com.glamardor.roleplayerschattabs.render.Labels;
import com.glamardor.roleplayerschattabs.render.Lamps;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The row of tabs just above the input line, and the (( switch next to them.
 *
 * <p>The tabs are drawn after the screen, out of plain rectangles and text; drawing a button's own
 * face would mean the game's button texture, which is not what a tab looks like. Clicks are taken
 * through Fabric's early click event (see {@link ClickHook}), ahead of the chat screen and of every
 * mod hooked into it. Transparent buttons sit under the tabs as well: they carry the tooltip, and
 * should the early event ever be missing, they still take the click the ordinary way.
 *
 * <p>The row sits in the gap the game leaves between the input line and the lowest chat line, so
 * nothing moves to make room for it – unless another mod already put its own buttons there, as
 * Roleplayer's Quill does with its row of symbols. Then the tabs go to the right of those buttons,
 * or above them when the screen is too narrow. While a command is being typed the row steps aside:
 * that gap is where the command suggestions open.
 */
public final class TabBar {

	private static final int HEIGHT = 12;
	private static final int PAD = 5;
	private static final int SPACING = 2;

	private static final int FACE = 0x90000000;
	private static final int FACE_HOVER = 0xB0202020;
	private static final int FACE_ACTIVE = 0xD0000000;
	private static final int TEXT = 0xFF9A9A9A;
	private static final int TEXT_HOVER = 0xFFFFFFFF;
	private static final int HINT = 0xFF5F7488;

	/** Screens that already draw a bar. A resize runs init again, and the bar is rebuilt, not doubled. */
	private static final Set<Screen> HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
	private static final Map<Screen, TabBar> BARS = new WeakHashMap<>();

	private final ChatScreen screen;
	private final Map<ChatTab, ButtonWidget> tabs = new EnumMap<>(ChatTab.class);
	private final ButtonWidget toggle;
	private final int y;
	/** How far the open chat has to go up so that the row does not cover its lowest line. */
	private final int lift;
	private int appliedLimit = -1;

	private static final int CHAT_BOTTOM = 40;

	/**
	 * How many pixels to raise the chat by right now: only while it is open, only while the tabs are
	 * on, and only when the row had to move up over it. Kept while a command is typed even though
	 * the row is hidden then, so the chat does not jump the moment a slash goes in.
	 */
	public static int chatLift() {
		Screen current = MinecraftClient.getInstance().currentScreen;
		if (!(current instanceof ChatScreen) || !ChatTabs.enabled()) {
			return 0;
		}
		TabBar bar = BARS.get(current);
		return bar == null ? 0 : bar.lift;
	}

	private TabBar(ChatScreen screen, int width, int height) {
		this.screen = screen;
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		Map<ChatTab, Integer> widths = new EnumMap<>(ChatTab.class);
		int rowWidth = 0;
		for (ChatTab tab : ChatTab.values()) {
			int tabWidth = PAD + Lamps.SIZE + 3 + font.getWidth(Text.translatable(tab.translationKey())) + PAD;
			widths.put(tab, tabWidth);
			rowWidth += tabWidth + SPACING;
		}
		int toggleWidth = PAD + font.getWidth(Text.translatable("roleplayerschattabs.toggle")) + PAD;
		rowWidth += 4 + toggleWidth;

		List<ClickableWidget> others = List.copyOf(Screens.getButtons(screen));
		int[] place = place(others, rowWidth, width, height);
		int x = place[0];
		this.y = place[1];
		// The game keeps the lowest chat line 40 pixels off the bottom; the row needs it 2 above itself.
		this.lift = Math.max(0, (height - CHAT_BOTTOM) - (y - 2));

		for (ChatTab tab : ChatTab.values()) {
			int tabWidth = widths.get(tab);
			tabs.put(tab, invisibleButton(x, tabWidth, () -> ChatTabs.select(tab)));
			x += tabWidth + SPACING;
		}
		toggle = invisibleButton(x + 4, toggleWidth, this::flipToggle);
		updateTooltip();
		Screens.getButtons(screen).addAll(tabs.values());
		Screens.getButtons(screen).add(toggle);
	}

	/**
	 * Where the row goes: its usual place if that is free, otherwise to the right of whatever is in
	 * the way, otherwise above it.
	 *
	 * @return x and y of the row's top-left corner
	 */
	private static int[] place(List<ClickableWidget> others, int rowWidth, int width, int height) {
		int x = 2;
		int y = height - 14 - 1 - HEIGHT;
		if (!blocked(others, x, y, rowWidth)) {
			return new int[] {x, y};
		}
		int right = x;
		for (ClickableWidget other : others) {
			if (overlaps(other, 0, y, width, HEIGHT)) {
				right = Math.max(right, other.getX() + other.getWidth());
			}
		}
		int besideX = right + 4;
		if (besideX + rowWidth <= width - 2 && !blocked(others, besideX, y, rowWidth)) {
			return new int[] {besideX, y};
		}
		// Too narrow for both side by side: climb over whatever is there, one obstacle at a time.
		for (int tries = 0; tries < 8 && blocked(others, x, y, rowWidth); tries++) {
			int top = y;
			for (ClickableWidget other : others) {
				if (overlaps(other, x, y, rowWidth, HEIGHT)) {
					top = Math.min(top, other.getY());
				}
			}
			y = top - HEIGHT - 1;
		}
		return new int[] {x, y};
	}

	private static boolean blocked(List<ClickableWidget> others, int x, int y, int rowWidth) {
		for (ClickableWidget other : others) {
			if (overlaps(other, x, y, rowWidth, HEIGHT)) {
				return true;
			}
		}
		return false;
	}

	/** Whether a visible widget other than the input line covers any of this rectangle. */
	private static boolean overlaps(ClickableWidget other, int x, int y, int w, int h) {
		if (!other.visible || other instanceof TextFieldWidget) {
			return false;
		}
		return other.getX() < x + w && other.getX() + other.getWidth() > x
				&& other.getY() < y + h && other.getY() + other.getHeight() > y;
	}

	private void flipToggle() {
		TabsConfig config = TabsConfig.get();
		config.generalOoc = !config.generalOoc;
		TabsConfig.save();
		updateTooltip();
	}

	/** An early click: taken, and kept from everything else, only when it lands on a visible tab. */
	private boolean click(double mouseX, double mouseY) {
		for (Map.Entry<ChatTab, ButtonWidget> entry : tabs.entrySet()) {
			ButtonWidget button = entry.getValue();
			if (button.visible && over(button, mouseX, mouseY)) {
				ChatTabs.select(entry.getKey());
				button.playDownSound(MinecraftClient.getInstance().getSoundManager());
				return true;
			}
		}
		if (toggle.visible && over(toggle, mouseX, mouseY)) {
			flipToggle();
			toggle.playDownSound(MinecraftClient.getInstance().getSoundManager());
			return true;
		}
		return false;
	}

	public static void install() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof ChatScreen chat)) {
				return;
			}
			BARS.put(screen, new TabBar(chat, width, height));
			if (HOOKED.add(screen)) {
				ClickHook.register(screen, (mouseX, mouseY) -> {
					TabBar bar = BARS.get(screen);
					return bar != null && bar.click(mouseX, mouseY);
				});
				ScreenEvents.afterRender(screen).register((drawn, context, mouseX, mouseY, delta) -> {
					TabBar bar = BARS.get(drawn);
					if (bar != null) {
						bar.render(context, mouseX, mouseY);
					}
				});
			}
		});
	}

	/**
	 * A button with no face and no label. The label has to be empty rather than transparent: before
	 * 1.21.6 the game draws text with an alpha of zero as fully opaque.
	 */
	private ButtonWidget invisibleButton(int x, int width, Runnable action) {
		ButtonWidget button = ButtonWidget.builder(Text.empty(), pressed -> action.run())
				.dimensions(x, y, width, HEIGHT)
				.build();
		button.setAlpha(0f);
		return button;
	}

	private void updateTooltip() {
		toggle.setTooltip(Tooltip.of(Text.translatable(TabsConfig.get().generalOoc
				? "roleplayerschattabs.toggle.on" : "roleplayerschattabs.toggle.off")));
	}

	private void render(DrawContext context, int mouseX, int mouseY) {
		TextFieldWidget field = ((ChatScreenAccessor) screen).roleplayerschattabs$getChatField();
		boolean enabled = ChatTabs.enabled();
		boolean command = field.getText().startsWith("/");
		boolean shown = enabled && !command;
		ChatTab active = ChatTabs.active();

		for (ButtonWidget button : tabs.values()) {
			button.visible = shown;
		}
		toggle.visible = shown && active == ChatTab.ALL;

		// A click leaves the focus on the button it hit, and then typing goes nowhere. It goes
		// straight back to the input line.
		Element focused = screen.getFocused();
		if (focused != null && focused != field && (focused == toggle || tabs.containsValue(focused))) {
			screen.setFocused(field);
		}

		int limit = command ? Outgoing.MAX_LENGTH : Outgoing.inputLimit();
		if (limit != appliedLimit) {
			field.setMaxLength(limit);
			appliedLimit = limit;
		}

		if (!shown) {
			return;
		}

		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		for (Map.Entry<ChatTab, ButtonWidget> entry : tabs.entrySet()) {
			ChatTab tab = entry.getKey();
			ButtonWidget button = entry.getValue();
			boolean selected = tab == active;
			boolean hovered = over(button, mouseX, mouseY);
			int left = button.getX();
			int right = left + button.getWidth();
			context.fill(left, y, right, y + HEIGHT, selected ? FACE_ACTIVE : hovered ? FACE_HOVER : FACE);
			if (selected) {
				// A line in the tab's colour along the bottom, joining it to the input line below.
				context.fill(left, y + HEIGHT - 1, right, y + HEIGHT, tab.accent);
			}
			Lamps.draw(context, left + PAD, y + (HEIGHT - Lamps.SIZE) / 2 - 1, tab.accent, ChatTabs.isLit(tab));
			int color = selected ? tab.accent : hovered ? TEXT_HOVER : TEXT;
			Labels.draw(context, font, Text.translatable(tab.translationKey()),
					left + PAD + Lamps.SIZE + 3, y + 2, color, true);
		}

		if (toggle.visible) {
			boolean on = TabsConfig.get().generalOoc;
			boolean hovered = over(toggle, mouseX, mouseY);
			int left = toggle.getX();
			int right = left + toggle.getWidth();
			int accent = ChatTab.OOC.accent;
			context.fill(left, y, right, y + HEIGHT, on ? 0xC0203448 : hovered ? FACE_HOVER : FACE);
			if (on) {
				context.fill(left, y + HEIGHT - 1, right, y + HEIGHT, accent);
			}
			Labels.draw(context, font, Text.translatable("roleplayerschattabs.toggle"), left + PAD, y + 2,
					on ? accent : hovered ? TEXT_HOVER : 0xFF6A6A6A, true);
		}

		// With the input empty, show what will be put in front of it.
		if (field.getText().isEmpty() && Outgoing.marking()) {
			Text hint = Text.literal(TabsConfig.get().oocPrefix + " ")
					.append(Text.translatable("roleplayerschattabs.hint"));
			Labels.draw(context, font, hint, 4, screen.height - 12, HINT, false);
		}
	}

	private static boolean over(ButtonWidget button, double mouseX, double mouseY) {
		return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
				&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
	}
}
