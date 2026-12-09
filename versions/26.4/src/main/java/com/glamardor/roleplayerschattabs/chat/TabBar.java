package com.glamardor.roleplayerschattabs.chat;

import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.mixin.ChatScreenAccessor;
import com.glamardor.roleplayerschattabs.render.Lamps;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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
 * through Fabric's early click event, which fires in the mouse handler before the chat screen and
 * every mod hooked into it – Roleplayer's Quill takes every click on its row of symbols at the head
 * of {@code mouseClicked}. Transparent buttons sit under the tabs as well: they carry the tooltip,
 * and should the early event ever be missing, they still take the click the ordinary way.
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
	private final Map<ChatTab, Button> tabs = new EnumMap<>(ChatTab.class);
	private final Button toggle;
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
		Screen current = Minecraft.getInstance().gui.screen();
		if (!(current instanceof ChatScreen) || !ChatTabs.enabled()) {
			return 0;
		}
		TabBar bar = BARS.get(current);
		return bar == null ? 0 : bar.lift;
	}

	private TabBar(ChatScreen screen, int width, int height) {
		this.screen = screen;
		Font font = Minecraft.getInstance().font;
		Map<ChatTab, Integer> widths = new EnumMap<>(ChatTab.class);
		int rowWidth = 0;
		for (ChatTab tab : ChatTab.values()) {
			int tabWidth = PAD + Lamps.SIZE + 3 + font.width(Component.translatable(tab.translationKey())) + PAD;
			widths.put(tab, tabWidth);
			rowWidth += tabWidth + SPACING;
		}
		int toggleWidth = PAD + font.width(Component.translatable("roleplayerschattabs.toggle")) + PAD;
		rowWidth += 4 + toggleWidth;

		List<AbstractWidget> others = List.copyOf(Screens.getWidgets(screen));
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
		Screens.getWidgets(screen).addAll(tabs.values());
		Screens.getWidgets(screen).add(toggle);
	}

	/**
	 * Where the row goes: its usual place if that is free, otherwise to the right of whatever is in
	 * the way, otherwise above it.
	 *
	 * @return x and y of the row's top-left corner
	 */
	private static int[] place(List<AbstractWidget> others, int rowWidth, int width, int height) {
		int x = 2;
		int y = height - 14 - 1 - HEIGHT;
		if (!blocked(others, x, y, rowWidth)) {
			return new int[] {x, y};
		}
		int right = x;
		for (AbstractWidget other : others) {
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
			for (AbstractWidget other : others) {
				if (overlaps(other, x, y, rowWidth, HEIGHT)) {
					top = Math.min(top, other.getY());
				}
			}
			y = top - HEIGHT - 1;
		}
		return new int[] {x, y};
	}

	private static boolean blocked(List<AbstractWidget> others, int x, int y, int rowWidth) {
		for (AbstractWidget other : others) {
			if (overlaps(other, x, y, rowWidth, HEIGHT)) {
				return true;
			}
		}
		return false;
	}

	/** Whether a visible widget other than the input line covers any of this rectangle. */
	private static boolean overlaps(AbstractWidget other, int x, int y, int w, int h) {
		if (!other.isVisible() || other instanceof EditBox) {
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
		for (Map.Entry<ChatTab, Button> entry : tabs.entrySet()) {
			Button button = entry.getValue();
			if (button.isVisible() && over(button, mouseX, mouseY)) {
				ChatTabs.select(entry.getKey());
				button.playDownSound(Minecraft.getInstance().getSoundManager());
				update();
				return true;
			}
		}
		if (toggle.isVisible() && over(toggle, mouseX, mouseY)) {
			flipToggle();
			toggle.playDownSound(Minecraft.getInstance().getSoundManager());
			update();
			return true;
		}
		return false;
	}

	public static void install() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof ChatScreen chat)) {
				return;
			}
			TabBar created = new TabBar(chat, width, height);
			BARS.put(screen, created);
			created.update();
			if (HOOKED.add(screen)) {
				ScreenEvents.afterTick(screen).register(ticked -> {
					TabBar bar = BARS.get(ticked);
					if (bar != null) {
						bar.update();
					}
				});
				ScreenMouseEvents.allowMouseClick(screen).register((clicked, event) -> {
					if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
						return true;
					}
					TabBar bar = BARS.get(clicked);
					return bar == null || !bar.click(event.x(), event.y());
				});
				ScreenEvents.afterExtract(screen).register((drawn, context) -> {
					TabBar bar = BARS.get(drawn);
					if (bar != null) {
						bar.render(context, context.mouseX(), context.mouseY());
					}
				});
			}
		});
	}

	/** A button with no face and no label: the tab is drawn over it by {@link #render}. */
	private Button invisibleButton(int x, int width, Runnable action) {
		Button button = Button.builder(Component.empty(), pressed -> action.run())
				.bounds(x, y, width, HEIGHT)
				.build();
		button.setAlpha(0f);
		return button;
	}

	private void updateTooltip() {
		toggle.setTooltip(Tooltip.create(Component.translatable(TabsConfig.get().generalOoc
				? "roleplayerschattabs.toggle.on" : "roleplayerschattabs.toggle.off")));
	}

	/**
	 * Brings the row and the input line in line with the open tab: which buttons are there, where
	 * the focus is, how long the line may be. Every tick as well as every frame, so that what is
	 * typed is held to the right length even while the game draws slowly.
	 *
	 * @return whether the row is on screen at all
	 */
	private boolean update() {
		EditBox field = ((ChatScreenAccessor) screen).roleplayerschattabs$getChatField();
		if (field == null) {
			return false;
		}
		boolean command = field.getValue().startsWith("/");
		boolean shown = ChatTabs.enabled() && !command;

		for (Button button : tabs.values()) {
			button.setVisible(shown);
		}
		toggle.setVisible(shown && ChatTabs.active() == ChatTab.ALL);

		// A click leaves the focus on the button it hit, and then typing goes nowhere. It goes
		// straight back to the input line.
		GuiEventListener focused = screen.getFocused();
		if (focused != null && focused != field && (focused == toggle || tabs.containsValue(focused))) {
			screen.setFocused(field);
		}

		int limit = command ? Outgoing.MAX_LENGTH : Outgoing.inputLimit();
		if (limit != appliedLimit) {
			// Shortened by hand first: setMaxLength cuts the text but leaves the caret past its end,
			// and the command suggester then reads up to the caret and takes the game down.
			if (field.getValue().length() > limit) {
				field.setValue(field.getValue().substring(0, limit));
			}
			field.setMaxLength(limit);
			appliedLimit = limit;
		}
		return shown;
	}

	private void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (!update()) {
			return;
		}
		EditBox field = ((ChatScreenAccessor) screen).roleplayerschattabs$getChatField();
		ChatTab active = ChatTabs.active();

		Font font = Minecraft.getInstance().font;
		for (Map.Entry<ChatTab, Button> entry : tabs.entrySet()) {
			ChatTab tab = entry.getKey();
			Button button = entry.getValue();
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
			context.text(font, Component.translatable(tab.translationKey()),
					left + PAD + Lamps.SIZE + 3, y + 2, color, true);
		}

		if (toggle.isVisible()) {
			boolean on = TabsConfig.get().generalOoc;
			boolean hovered = over(toggle, mouseX, mouseY);
			int left = toggle.getX();
			int right = left + toggle.getWidth();
			int accent = ChatTab.OOC.accent;
			context.fill(left, y, right, y + HEIGHT, on ? 0xC0203448 : hovered ? FACE_HOVER : FACE);
			if (on) {
				context.fill(left, y + HEIGHT - 1, right, y + HEIGHT, accent);
			}
			context.text(font, Component.translatable("roleplayerschattabs.toggle"), left + PAD, y + 2,
					on ? accent : hovered ? TEXT_HOVER : 0xFF6A6A6A, true);
		}

		// With the input empty, show what will be put in front of it.
		if (field.getValue().isEmpty() && Outgoing.marking()) {
			Component hint = Component.literal(TabsConfig.get().oocPrefix + " ")
					.append(Component.translatable("roleplayerschattabs.hint"));
			context.text(font, hint, 4, screen.height - 12, HINT, false);
		}
	}

	private static boolean over(Button button, double mouseX, double mouseY) {
		return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
				&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
	}
}
