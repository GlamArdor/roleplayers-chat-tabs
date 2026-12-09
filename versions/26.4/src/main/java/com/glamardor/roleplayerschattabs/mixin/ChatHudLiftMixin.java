package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.chat.TabBar;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Raises the open chat when the tabs had to move up over it.
 *
 * <p>The game keeps the lowest chat line 40 pixels off the bottom of the screen. On 26.x that is
 * said once, in the one method that both draws the lines and finds the line under a click, so
 * moving it moves both together.
 *
 * <p>Only while the tabs are in the way – which is when another mod, like Roleplayer's Quill with
 * its row of symbols, has taken the gap the tabs normally sit in. The constant is optional: on a
 * version where it reads differently, the chat simply stays where the game puts it.
 */
@Mixin(ChatComponent.class)
public abstract class ChatHudLiftMixin {

	@ModifyConstant(
			method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
			constant = @Constant(intValue = 40), require = 0)
	private int roleplayerschattabs$lift(int offset) {
		return offset + TabBar.chatLift();
	}
}
