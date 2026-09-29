package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.chat.TabBar;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Raises the open chat when the tabs had to move up over it.
 *
 * <p>The game keeps the lowest chat line 40 pixels off the bottom of the screen, and it says so in
 * three places: where the lines are drawn, and twice where a click or the cursor is matched to a
 * line. All three are moved together, or hovering a name would show the line below it.
 *
 * <p>Only while the tabs are in the way – which is when another mod, like Roleplayer's Quill with
 * its row of symbols, has taken the gap the tabs normally sit in. Methods are named without their
 * descriptors and the constants are optional: on a version where they read differently, the chat
 * simply stays where the game puts it.
 */
@Mixin(ChatHud.class)
public abstract class ChatHudLiftMixin {

	@ModifyConstant(method = "render", constant = @Constant(intValue = 40), require = 0)
	private int roleplayerschattabs$liftDrawn(int offset) {
		return offset + TabBar.chatLift();
	}

	@ModifyConstant(method = {"toChatLineY", "mouseClicked"}, constant = @Constant(doubleValue = 40.0),
			require = 0)
	private double roleplayerschattabs$liftClicked(double offset) {
		return offset + TabBar.chatLift();
	}
}
