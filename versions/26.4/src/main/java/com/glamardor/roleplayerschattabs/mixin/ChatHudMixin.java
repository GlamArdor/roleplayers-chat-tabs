package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Predicate;

/**
 * Where the tabs live: in the step between the game's list of messages and the lines it draws.
 *
 * <p>Every message still goes into the game's own list, untouched, so the general tab, the chat
 * log, and every other mod reading the chat see exactly what they always did. Only what reaches the
 * screen is filtered – a new line that belongs to another tab is kept back – and when the view is
 * rebuilt, it is rebuilt from the open tab's own list instead of the game's.
 */
@Mixin(ChatComponent.class)
public abstract class ChatHudMixin {

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	/** The game's own filter, from the player's chat restrictions; the tabs respect it as well. */
	@Shadow
	private Predicate<GuiMessage> visibleMessageFilter;

	@Shadow
	private void addMessageToDisplayQueue(GuiMessage message) {
		throw new AssertionError();
	}

	@Inject(method = "addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V",
			at = @At("HEAD"), cancellable = true)
	private void roleplayerschattabs$onlyThisTab(GuiMessage message, CallbackInfo ci) {
		if (!ChatTabs.shows(message)) {
			ci.cancel();
		}
	}

	@Inject(method = "addMessageToQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V", at = @At("HEAD"))
	private void roleplayerschattabs$file(GuiMessage message, CallbackInfo ci) {
		ChatTabs.stored(message);
	}

	@Inject(method = "refreshTrimmedMessages()V", at = @At("HEAD"), cancellable = true)
	private void roleplayerschattabs$rebuild(CallbackInfo ci) {
		if (roleplayerschattabs$rebuildFromTab()) {
			ci.cancel();
		}
	}

	@Inject(method = "clearMessages(Z)V", at = @At("HEAD"))
	private void roleplayerschattabs$cleared(boolean clearHistory, CallbackInfo ci) {
		ChatTabs.cleared();
	}

	private boolean roleplayerschattabs$rebuildFromTab() {
		List<GuiMessage> lines = ChatTabs.linesToShow();
		if (lines == null) {
			return false;
		}
		this.trimmedMessages.clear();
		for (int i = lines.size() - 1; i >= 0; i--) {
			GuiMessage line = lines.get(i);
			if (this.visibleMessageFilter.test(line)) {
				addMessageToDisplayQueue(line);
			}
		}
		return true;
	}
}
