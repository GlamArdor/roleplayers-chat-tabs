package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.chat.Outgoing;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Puts the out-of-character mark in front of what is typed.
 *
 * <p>On the way to the network only, after the line has gone into the input history: pressing up
 * brings back what you typed, not what was sent, so a line from the out-of-character tab can be
 * sent again from the scene without a stray (( in front of it. Commands take a different call and
 * are never touched.
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {

	@ModifyArg(method = "sendMessage(Ljava/lang/String;Z)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;sendChatMessage(Ljava/lang/String;)V"))
	private String roleplayerschattabs$markOoc(String message) {
		return Outgoing.mark(message);
	}
}
