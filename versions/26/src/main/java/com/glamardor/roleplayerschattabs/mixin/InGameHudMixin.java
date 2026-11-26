package com.glamardor.roleplayerschattabs.mixin;

import com.glamardor.roleplayerschattabs.render.HudLamps;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the lit lamps on screen while the chat is closed. */
@Mixin(Hud.class)
public abstract class InGameHudMixin {

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
			at = @At("TAIL"), require = 0)
	private void roleplayerschattabs$draw(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
		HudLamps.render(context);
	}
}
