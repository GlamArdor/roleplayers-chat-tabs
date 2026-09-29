package com.glamardor.roleplayerschattabs;

import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.chat.TabBar;
import com.glamardor.roleplayerschattabs.compat.Keys;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.gui.ConfigScreenFactory;
import com.glamardor.roleplayerschattabs.gui.LivePreview;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Wires the mod up. Everything it does is client side; the server is never told it exists. */
public class RoleplayersChatTabsClient implements ClientModInitializer {

	private static KeyBinding nextTabKey;
	private static KeyBinding settingsKey;

	/** What the rules and the switch were last tick, to rebuild the open tab when they change. */
	private static String lastState = "";

	@Override
	public void onInitializeClient() {
		TabsConfig.load();
		ChatTabs.load();
		TabBar.install();

		nextTabKey = Keys.register("key.roleplayerschattabs.next_tab", GLFW.GLFW_KEY_UNKNOWN);
		settingsKey = Keys.register("key.roleplayerschattabs.settings", GLFW.GLFW_KEY_UNKNOWN);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			LivePreview.tick(client);
			watchSettings();
			if (nextTabKey != null) {
				while (nextTabKey.wasPressed()) {
					if (ChatTabs.enabled()) {
						select(client, ChatTabs.active().next());
					}
				}
			}
			if (settingsKey != null) {
				while (settingsKey.wasPressed()) {
					client.setScreen(ConfigScreenFactory.create(client.currentScreen));
				}
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
			dispatcher.register(commands("chattabs"));
			dispatcher.register(commands("roleplayerschattabs"));
		});
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name) {
		return literal(name)
				.executes(context -> openSettings(context.getSource()))
				.then(literal("all").executes(context -> select(context.getSource(), ChatTab.ALL)))
				.then(literal("ic").executes(context -> select(context.getSource(), ChatTab.IC)))
				.then(literal("ooc").executes(context -> select(context.getSource(), ChatTab.OOC)))
				.then(literal("settings").executes(context -> openSettings(context.getSource())));
	}

	private static int select(FabricClientCommandSource source, ChatTab tab) {
		select(source.getClient(), tab);
		return 1;
	}

	private static void select(MinecraftClient client, ChatTab tab) {
		ChatTabs.select(tab);
		client.inGameHud.setOverlayMessage(Text.translatable("roleplayerschattabs.switched",
				Text.translatable(tab.translationKey())), false);
	}

	private static int openSettings(FabricClientCommandSource source) {
		MinecraftClient client = source.getClient();
		// Straight from a command, the chat screen is still open; the settings have to wait for it
		// to close or they will be closed with it.
		client.execute(() -> client.setScreen(ConfigScreenFactory.create(null)));
		return 1;
	}

	/**
	 * The settings apply while they are being edited, and the chat has to be rebuilt for a new
	 * rule or the master switch to show. Compared as one string because it is a handful of fields,
	 * checked once a tick.
	 */
	private static void watchSettings() {
		TabsConfig config = TabsConfig.get();
		String state = config.enabled + "\n" + config.privateToOoc + "\n" + config.privatePattern
				+ "\n" + config.oocPattern + "\n" + config.icPattern;
		if (!Objects.equals(state, lastState)) {
			boolean first = lastState.isEmpty();
			lastState = state;
			if (!first) {
				ChatTabs.refresh();
			}
		}
	}
}
