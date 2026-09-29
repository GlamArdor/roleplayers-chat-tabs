package com.glamardor.roleplayerschattabs.mixin;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The input line is protected; the tab bar needs it to hand the focus back and to shorten it. */
@Mixin(ChatScreen.class)
public interface ChatScreenAccessor {
	@Accessor("chatField")
	TextFieldWidget roleplayerschattabs$getChatField();
}
