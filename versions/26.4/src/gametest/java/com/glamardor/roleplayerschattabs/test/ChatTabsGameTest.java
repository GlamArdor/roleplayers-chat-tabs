package com.glamardor.roleplayerschattabs.test;

import com.glamardor.roleplayerschattabs.chat.Category;
import com.glamardor.roleplayerschattabs.chat.ChatTab;
import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import com.glamardor.roleplayerschattabs.chat.TabBar;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import com.glamardor.roleplayerschattabs.gui.ConfigScreenFactory;
import com.glamardor.roleplayerschattabs.gui.FallbackConfigScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Drives the whole mod from inside a running client: sorts lines, clicks the tabs with the mouse,
 * sends messages, opens both settings screens and takes screenshots on the way. Every check is
 * written to run/chattabs-test.log.
 */
public final class ChatTabsGameTest implements FabricClientGameTest {

	private static final String IC = "[3] Элиандрэль: Добрый вечер, господа.";
	private static final String OOC = "[3] Элиандрэль: ((кто сегодня ведёт?";
	private static final String WHISPER = "Glam_Ardor шепчет вам: зайди в дискорд";
	private static final String SCENE = "Ветер гонит листья по площади. (([3] Элиандрэль))";
	private static final String OTHER = "Сервер перезапустится через 10 минут";

	/** A full-width row of buttons in the gap above the input line, the way Roleplayer's Quill puts one. */
	private static volatile boolean fakeQuill;

	private final List<String> log = new ArrayList<>();
	private int failures;

	@Override
	public void runTest(ClientGameTestContext ctx) {
		Identifier early = Identifier.fromNamespaceAndPath("roleplayerschattabs-test", "early");
		ScreenEvents.AFTER_INIT.addPhaseOrdering(early, Event.DEFAULT_PHASE);
		ScreenEvents.AFTER_INIT.register(early, (client, screen, width, height) -> {
			if (fakeQuill && screen instanceof ChatScreen) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("§ ¶ « » — … ✦ ✧ ❦"), b -> { })
						.bounds(2, height - 34, width - 4, 18).build());
			}
		});

		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			ctx.waitTicks(40);
			ctx.runOnClient(mc -> {
				TabsConfig.get().resetToDefaults();
				ChatTabs.select(ChatTab.ALL);
				chat(mc).clearMessages(false);
			});

			// ── sorting ──
			ctx.runOnClient(mc -> {
				for (String line : List.of(IC, OOC, WHISPER, SCENE, OTHER)) {
					chat(mc).addServerSystemMessage(Component.literal(line));
				}
				chat(mc).addServerSystemMessage(Component.translatable("commands.message.display.incoming",
						"Steve", "vanilla tell"));
			});
			ctx.waitTick();
			check("IC line goes to IC", category(IC) == Category.IC);
			check("OOC line goes to OOC", category(OOC) == Category.OOC);
			check("whisper goes to OOC", category(WHISPER) == Category.OOC);
			check("scene description goes to IC", category(SCENE) == Category.IC);
			check("server notice stays general", category(OTHER) == Category.OTHER);
			check("general tab shows all 6 lines", ctx.computeOnClient(mc -> shown(mc).size()) == 6);
			check("nothing lit on the general tab", ctx.computeOnClient(mc -> !ChatTabs.anyLit()));

			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.IC));
			ctx.waitTick();
			List<String> icShown = ctx.computeOnClient(ChatTabsGameTest::shown);
			check("IC tab shows exactly the 2 scene lines " + icShown,
					icShown.size() == 2 && icShown.contains(IC) && icShown.contains(SCENE));

			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.OOC));
			ctx.waitTick();
			List<String> oocShown = ctx.computeOnClient(ChatTabsGameTest::shown);
			check("OOC tab shows OOC, whisper and vanilla tell " + oocShown,
					oocShown.size() == 3 && oocShown.contains(OOC) && oocShown.contains(WHISPER));

			// ── lamps ──
			ctx.runOnClient(mc -> chat(mc).addServerSystemMessage(Component.literal("[7] Лориан: Тише.")));
			ctx.waitTick();
			check("new IC line seen from OOC lights the IC lamp", ChatTabs.isLit(ChatTab.IC));
			check("…and does not reach the OOC view", ctx.computeOnClient(mc -> shown(mc).size()) == 3);
			ctx.runOnClient(mc -> chat(mc).addServerSystemMessage(Component.literal(OTHER + " (2)")));
			ctx.waitTick();
			check("a server notice lights the general lamp", ChatTabs.isLit(ChatTab.ALL));
			ctx.waitTicks(5);
			ctx.takeScreenshot("chattabs_hud_lamps");

			// ── the open chat: drawing and clicking ──
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			ctx.waitTicks(3);
			ctx.takeScreenshot("chattabs_open_ooc");
			check("tab row sits in the gap, chat not lifted", ctx.computeOnClient(mc -> TabBar.chatLift()) == 0);

			click(ctx, ChatTab.IC);
			check("mouse click on the IC tab selects it", ChatTabs.active() == ChatTab.IC);
			check("…and clears the IC lamp", !ChatTabs.isLit(ChatTab.IC));
			check("IC view now has 3 lines", ctx.computeOnClient(mc -> shown(mc).size()) == 3);
			check("focus went back to the input line",
					ctx.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof net.minecraft.client.gui.components.EditBox));
			ctx.takeScreenshot("chattabs_open_ic");

			// ── sending from the OOC tab ──
			click(ctx, ChatTab.OOC);
			check("mouse click on the OOC tab selects it", ChatTabs.active() == ChatTab.OOC);
			ctx.takeScreenshot("chattabs_ooc_hint");
			ctx.getInput().typeChars("привет всем");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(10);
			List<String> afterSend = ctx.computeOnClient(ChatTabsGameTest::all);
			check("sent with (( in front " + afterSend.getFirst(), afterSend.getFirst().endsWith("> ((привет всем"));
			check("input history keeps it without ((",
					"привет всем".equals(ctx.computeOnClient(mc -> chat(mc).getRecentChat().getLast())));
			check("own OOC message lands in the OOC tab", ctx.computeOnClient(mc -> shown(mc).getFirst()).endsWith("((привет всем"));

			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			ctx.getInput().typeChars("/say проверка");
			ctx.waitTicks(2);
			ctx.takeScreenshot("chattabs_command_hides_row");
			check("row hidden while a command is typed", !tabButtons(ctx).getFirst().isVisible());
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(10);
			String said = ctx.computeOnClient(ChatTabsGameTest::all).getFirst();
			check("commands are never marked " + said, said.contains("проверка") && !said.contains("(("));

			// ── the (( switch on the general tab ──
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			click(ctx, ChatTab.ALL);
			check("general tab selected, all lamps off", ChatTabs.active() == ChatTab.ALL && !ChatTabs.anyLit());
			clickToggle(ctx);
			check("(( switch turns on", TabsConfig.get().generalOoc);
			ctx.takeScreenshot("chattabs_general_switch_on");
			ctx.getInput().typeChars("из общего");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(10);
			check("general tab with switch sends ((",
					ctx.computeOnClient(ChatTabsGameTest::all).getFirst().endsWith("((из общего"));
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			clickToggle(ctx);
			check("(( switch turns off", !TabsConfig.get().generalOoc);
			ctx.getInput().typeChars("без скобок");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(10);
			check("general tab without switch sends plain",
					ctx.computeOnClient(ChatTabsGameTest::all).getFirst().endsWith("> без скобок"));

			// ── input length ──
			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.OOC));
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			ctx.getInput().typeChars("x".repeat(300));
			ctx.waitTicks(2);
			int typed = ctx.computeOnClient(mc -> ((com.glamardor.roleplayerschattabs.mixin.ChatScreenAccessor) mc.gui.screen())
					.roleplayerschattabs$getChatField().getValue().length());
			check("OOC input capped at 254 so (( fits (got " + typed + ")", typed == 254);
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			// A full line typed first, the switch turned on after: the text has to shrink under the caret.
			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.ALL));
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			ctx.waitTicks(2);
			ctx.getInput().typeChars("y".repeat(256));
			ctx.waitTicks(2);
			clickToggle(ctx);
			ctx.waitTicks(3);
			int shrunk = ctx.computeOnClient(mc -> ((com.glamardor.roleplayerschattabs.mixin.ChatScreenAccessor) mc.gui.screen())
					.roleplayerschattabs$getChatField().getValue().length());
			check("full line then (( on: shrinks to 254 without a crash (got " + shrunk + ")", shrunk == 254);
			clickToggle(ctx);
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			// ── another mod's row in the gap: tabs climb over it and the chat goes up ──
			fakeQuill = true;
			ctx.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			ctx.waitForScreen(ChatScreen.class);
			ctx.waitTicks(3);
			int lift = ctx.computeOnClient(mc -> TabBar.chatLift());
			check("with a full-width row in the gap the chat is lifted (lift " + lift + ")", lift > 0);
			int rowY = tabButtons(ctx).getFirst().getY();
			int guiH = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
			check("tabs moved above the other row (y " + rowY + ")", rowY + 12 <= guiH - 34);
			ctx.takeScreenshot("chattabs_over_quill_row");
			click(ctx, ChatTab.IC);
			check("lifted tabs still take clicks", ChatTabs.active() == ChatTab.IC);
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			fakeQuill = false;

			// ── client commands and keys ──
			ctx.runOnClient(mc -> mc.player.connection.sendCommand("chattabs all"));
			ctx.waitTicks(2);
			check("/chattabs all switches the tab", ChatTabs.active() == ChatTab.ALL);
			ctx.runOnClient(mc -> mc.player.connection.sendCommand("roleplayerschattabs ooc"));
			ctx.waitTicks(2);
			check("/roleplayerschattabs ooc switches the tab", ChatTabs.active() == ChatTab.OOC);
			check("key mappings registered", ctx.computeOnClient(mc -> {
				int found = 0;
				for (KeyMapping key : mc.options.keyMappings) {
					if (key.getName().startsWith("key.roleplayerschattabs.")) {
						found++;
					}
				}
				return found == 2;
			}));

			// ── master switch ──
			ctx.runOnClient(mc -> TabsConfig.get().enabled = false);
			ctx.waitTicks(2);
			check("switched off, the chat shows everything again",
					ctx.computeOnClient(mc -> shown(mc).size() == all(mc).size()));
			ctx.runOnClient(mc -> TabsConfig.get().enabled = true);
			ctx.waitTicks(2);

			// ── settings ──
			ctx.runOnClient(mc -> mc.gui.setScreen(new FallbackConfigScreen(null)));
			ctx.waitTicks(5);
			ctx.takeScreenshot("chattabs_settings_builtin");
			ctx.getInput().typeChars("лампоч");
			ctx.waitTicks(3);
			ctx.takeScreenshot("chattabs_settings_builtin_search");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			log("cloth present: " + ConfigScreenFactory.isClothPresent());
			ctx.runOnClient(mc -> mc.gui.setScreen(ConfigScreenFactory.create(null)));
			ctx.waitTicks(10);
			check("Cloth screen opens (not the fallback)", ctx.computeOnClient(mc ->
					mc.gui.screen() != null && !(mc.gui.screen() instanceof FallbackConfigScreen)));
			ctx.takeScreenshot("chattabs_settings_cloth");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			// ── F3+D style clear ──
			ctx.runOnClient(mc -> chat(mc).clearMessages(false));
			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.IC));
			check("clearing the chat empties the tabs", ctx.computeOnClient(mc -> shown(mc).isEmpty()));
			ctx.runOnClient(mc -> ChatTabs.select(ChatTab.ALL));
		} catch (Throwable error) {
			failures++;
			log("CRASH " + error);
			for (StackTraceElement element : error.getStackTrace()) {
				log("    at " + element);
			}
		}
		log(failures == 0 ? "ALL PASSED" : failures + " FAILED");
		try {
			Files.write(Path.of("chattabs-test.log"), log, StandardCharsets.UTF_8);
		} catch (IOException ignored) {
		}
	}

	private void check(String name, boolean ok) {
		if (!ok) {
			failures++;
		}
		log((ok ? "PASS " : "FAIL ") + name);
	}

	private void log(String line) {
		System.out.println("[chattabs-test] " + line);
		log.add(line);
	}

	private static ChatComponent chat(Minecraft mc) {
		return mc.gui.hud.getChat();
	}

	private static Category category(String line) {
		return com.glamardor.roleplayerschattabs.chat.Classifier.classify(Component.literal(line));
	}

	/** What the chat has on screen right now, one entry per message, newest first. */
	@SuppressWarnings("unchecked")
	private static List<String> shown(Minecraft mc) {
		try {
			Field field = ChatComponent.class.getDeclaredField("trimmedMessages");
			field.setAccessible(true);
			List<String> out = new ArrayList<>();
			for (GuiMessage.Line line : (List<GuiMessage.Line>) field.get(chat(mc))) {
				String text = line.parent().content().getString();
				if (out.isEmpty() || !out.getLast().equals(text)) {
					out.add(text);
				}
			}
			return out;
		} catch (ReflectiveOperationException error) {
			throw new RuntimeException(error);
		}
	}

	/** The game's own message list, newest first. */
	@SuppressWarnings("unchecked")
	private static List<String> all(Minecraft mc) {
		try {
			Field field = ChatComponent.class.getDeclaredField("allMessages");
			field.setAccessible(true);
			List<String> out = new ArrayList<>();
			for (GuiMessage message : (List<GuiMessage>) field.get(chat(mc))) {
				out.add(message.content().getString());
			}
			return out;
		} catch (ReflectiveOperationException error) {
			throw new RuntimeException(error);
		}
	}

	/** The four buttons the bar adds, in order: general, IC, OOC, then the (( switch. */
	private static List<Button> tabButtons(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> {
			List<AbstractWidget> widgets = Screens.getWidgets(mc.gui.screen());
			List<Button> out = new ArrayList<>();
			for (AbstractWidget widget : widgets.subList(widgets.size() - 4, widgets.size())) {
				out.add((Button) widget);
			}
			return out;
		});
	}

	private static void click(ClientGameTestContext ctx, ChatTab tab) {
		clickButton(ctx, tabButtons(ctx).get(tab.ordinal()));
	}

	private static void clickToggle(ClientGameTestContext ctx) {
		clickButton(ctx, tabButtons(ctx).get(3));
	}

	private static void clickButton(ClientGameTestContext ctx, Button button) {
		double[] at = ctx.computeOnClient(mc -> {
			Window window = mc.getWindow();
			double scale = window.getWidth() / (double) window.getGuiScaledWidth();
			return new double[] {(button.getX() + button.getWidth() / 2.0) * scale,
					(button.getY() + button.getHeight() / 2.0) * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTick();
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}
}
