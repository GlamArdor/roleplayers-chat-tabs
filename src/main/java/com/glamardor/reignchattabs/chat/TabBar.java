package com.glamardor.reignchattabs.chat;

import com.glamardor.reignchattabs.config.TabsConfig;
import com.glamardor.reignchattabs.mixin.ChatScreenAccessor;
import com.glamardor.reignchattabs.render.Labels;
import com.glamardor.reignchattabs.render.Lamps;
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
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The row of tabs just above the input line, and the (( switch next to them.
 *
 * <p>Clicks go through ordinary buttons, which keep working the same on every version in the range;
 * the buttons themselves are fully transparent, and the tabs are drawn on top of them after the
 * screen, out of plain rectangles and text. Drawing a button's own face would mean the game's
 * button texture, which is not what a tab looks like.
 *
 * <p>The row sits in the gap the game leaves between the input line and the lowest chat line, so
 * nothing moves to make room for it. While a command is being typed it steps aside: that gap is
 * where the command suggestions open.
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
	private int appliedLimit = -1;

	private TabBar(ChatScreen screen, int height) {
		this.screen = screen;
		this.y = height - 14 - 1 - HEIGHT;
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		int x = 2;
		for (ChatTab tab : ChatTab.values()) {
			int width = PAD + Lamps.SIZE + 3 + font.getWidth(Text.translatable(tab.translationKey())) + PAD;
			ButtonWidget button = invisibleButton(x, width, () -> ChatTabs.select(tab));
			tabs.put(tab, button);
			x += width + SPACING;
		}
		int toggleWidth = PAD + font.getWidth(Text.translatable("reignchattabs.toggle")) + PAD;
		toggle = invisibleButton(x + 4, toggleWidth, () -> {
			TabsConfig config = TabsConfig.get();
			config.generalOoc = !config.generalOoc;
			TabsConfig.save();
			updateTooltip();
		});
		updateTooltip();
		Screens.getButtons(screen).addAll(tabs.values());
		Screens.getButtons(screen).add(toggle);
	}

	public static void install() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof ChatScreen chat)) {
				return;
			}
			BARS.put(screen, new TabBar(chat, height));
			if (HOOKED.add(screen)) {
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
				? "reignchattabs.toggle.on" : "reignchattabs.toggle.off")));
	}

	private void render(DrawContext context, int mouseX, int mouseY) {
		TextFieldWidget field = ((ChatScreenAccessor) screen).reignchattabs$getChatField();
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
			Labels.draw(context, font, Text.translatable("reignchattabs.toggle"), left + PAD, y + 2,
					on ? accent : hovered ? TEXT_HOVER : 0xFF6A6A6A, true);
		}

		// With the input empty, show what will be put in front of it.
		if (field.getText().isEmpty() && Outgoing.marking()) {
			Text hint = Text.literal(TabsConfig.get().oocPrefix + " ")
					.append(Text.translatable("reignchattabs.hint"));
			Labels.draw(context, font, hint, 4, screen.height - 12, HINT, false);
		}
	}

	private static boolean over(ButtonWidget button, int mouseX, int mouseY) {
		return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
				&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
	}
}
