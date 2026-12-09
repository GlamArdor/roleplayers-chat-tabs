package com.glamardor.roleplayerschattabs.render;

import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.ChatVisiblity;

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

	public static void render(GuiGraphicsExtractor context) {
		Minecraft client = Minecraft.getInstance();
		if (!ChatTabs.enabled() || !TabsConfig.get().hudLamps || !ChatTabs.anyLit()) {
			return;
		}
		if (client.gui.screen() instanceof ChatScreen || client.gui.hud.isHidden()) {
			return;
		}
		if (client.options.chatVisibility().get() == ChatVisiblity.HIDDEN) {
			return;
		}
		Font font = client.font;
		int x = 3;
		int y = context.guiHeight() - 38;
		for (ChatTab tab : ChatTab.values()) {
			if (!ChatTabs.isLit(tab)) {
				continue;
			}
			Component name = Component.translatable(tab.translationKey());
			int width = 3 + Lamps.SIZE + 3 + font.width(name) + 3;
			context.fill(x, y, x + width, y + HEIGHT, 0x80000000);
			Lamps.draw(context, x + 3, y + (HEIGHT - Lamps.SIZE) / 2, tab.accent, true);
			context.text(font, name, x + 3 + Lamps.SIZE + 3, y + 1, tab.accent, true);
			x += width + 2;
		}
	}
}
