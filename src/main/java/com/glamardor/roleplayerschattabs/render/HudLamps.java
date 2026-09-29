package com.glamardor.roleplayerschattabs.render;

import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.network.message.ChatVisibility;
import net.minecraft.text.Text;

/**
 * The lit lamps, shown while the chat is closed.
 *
 * <p>With the chat closed, only the open tab's lines pop up, so an out-of-character reply to you
 * would go unseen until the next time you opened the chat. The lamps sit just under the chat, left
 * of the offhand slot, and only while something is waiting.
 */
public final class HudLamps {

	private static final int HEIGHT = 10;

	private HudLamps() {
	}

	public static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ChatTabs.enabled() || !TabsConfig.get().hudLamps || !ChatTabs.anyLit()) {
			return;
		}
		if (client.currentScreen instanceof ChatScreen || client.options.hudHidden) {
			return;
		}
		if (client.options.getChatVisibility().getValue() == ChatVisibility.HIDDEN) {
			return;
		}
		TextRenderer font = client.textRenderer;
		int x = 3;
		int y = context.getScaledWindowHeight() - 38;
		for (ChatTab tab : ChatTab.values()) {
			if (!ChatTabs.isLit(tab)) {
				continue;
			}
			Text name = Text.translatable(tab.translationKey());
			int width = 3 + Lamps.SIZE + 3 + font.getWidth(name) + 3;
			context.fill(x, y, x + width, y + HEIGHT, 0x80000000);
			Lamps.draw(context, x + 3, y + (HEIGHT - Lamps.SIZE) / 2, tab.accent, true);
			Labels.draw(context, font, name, x + 3 + Lamps.SIZE + 3, y + 1, tab.accent, true);
			x += width + 2;
		}
	}
}
