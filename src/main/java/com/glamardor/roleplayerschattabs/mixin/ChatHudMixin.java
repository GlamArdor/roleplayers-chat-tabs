package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.chat.ChatTabs;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Where the tabs live: in the step between the game's list of messages and the lines it draws.
 *
 * <p>Every message still goes into the game's own list, untouched, so the general tab, the chat
 * log, and every other mod reading the chat see exactly what they always did. Only what reaches the
 * screen is filtered – a new line that belongs to another tab is kept back – and when the view is
 * rebuilt, it is rebuilt from the open tab's own list instead of the game's.
 */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {

	@Shadow
	@Final
	private List<ChatHudLine.Visible> visibleMessages;

	@Shadow
	private void addVisibleMessage(ChatHudLine message) {
		throw new AssertionError();
	}

	@Inject(method = "addVisibleMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
			at = @At("HEAD"), cancellable = true)
	private void roleplayerschattabs$onlyThisTab(ChatHudLine message, CallbackInfo ci) {
		if (!ChatTabs.shows(message)) {
			ci.cancel();
		}
	}

	@Inject(method = "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", at = @At("HEAD"))
	private void roleplayerschattabs$file(ChatHudLine message, CallbackInfo ci) {
		ChatTabs.stored(message);
	}

	@Inject(method = "refresh()V", at = @At("HEAD"), cancellable = true)
	private void roleplayerschattabs$rebuild(CallbackInfo ci) {
		if (roleplayerschattabs$rebuildFromTab()) {
			ci.cancel();
		}
	}

	@Inject(method = "clear(Z)V", at = @At("HEAD"))
	private void roleplayerschattabs$cleared(boolean clearHistory, CallbackInfo ci) {
		ChatTabs.cleared();
	}

	private boolean roleplayerschattabs$rebuildFromTab() {
		List<ChatHudLine> lines = ChatTabs.linesToShow();
		if (lines == null) {
			return false;
		}
		this.visibleMessages.clear();
		for (int i = lines.size() - 1; i >= 0; i--) {
			addVisibleMessage(lines.get(i));
		}
		return true;
	}
}
