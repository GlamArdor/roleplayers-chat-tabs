package com.glamardor.roleplayerschattabs;

import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.chat.TabBar;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.gui.ConfigScreenFactory;
import com.glamardor.roleplayerschattabs.gui.LivePreview;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Objects;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/** Wires the mod up. Everything it does is client side; the server is never told it exists. */
public class RoleplayersChatTabsClient implements ClientModInitializer {

	private static KeyMapping nextTabKey;
	private static KeyMapping settingsKey;

	/** What the rules and the switch were last tick, to rebuild the open tab when they change. */
	private static String lastState = "";

	@Override
	public void onInitializeClient() {
		TabsConfig.load();
		ChatTabs.load();
		TabBar.install();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(RoleplayersChatTabs.MOD_ID, "main"));
		nextTabKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.roleplayerschattabs.next_tab",
				InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.roleplayerschattabs.settings",
				InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			LivePreview.tick(client);
			watchSettings();
			while (nextTabKey.consumeClick()) {
				if (ChatTabs.enabled()) {
					select(client, ChatTabs.active().next());
				}
			}
			while (settingsKey.consumeClick()) {
				client.gui.setScreen(ConfigScreenFactory.create(client.gui.screen()));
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

	private static void select(Minecraft client, ChatTab tab) {
		ChatTabs.select(tab);
		client.gui.hud.setOverlayMessage(Component.translatable("roleplayerschattabs.switched",
				Component.translatable(tab.translationKey())), false);
	}

	private static int openSettings(FabricClientCommandSource source) {
		Minecraft client = source.getClient();
		// Straight from a command, the chat screen is still open; the settings have to wait for it
		// to close or they will be closed with it.
		client.execute(() -> client.gui.setScreen(ConfigScreenFactory.create(null)));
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
