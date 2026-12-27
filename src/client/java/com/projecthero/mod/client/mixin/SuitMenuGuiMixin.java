package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.gui.IronManSuitCallScreen;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** v0.18.11 (user): nothing of the HUD or the chat shines through the Armour menu. A line that answers a click there goes in its hint. */
@Mixin(Gui.class)
public abstract class SuitMenuGuiMixin {
	@Shadow
	private Component overlayMessageString;
	@Shadow
	private int overlayMessageTime;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void projecthero$suitMenuHud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (Minecraft.getInstance().screen instanceof IronManSuitCallScreen menu) {
			menu.said(overlayMessageTime > 0 ? overlayMessageString : null);
			ci.cancel();
		}
	}
}
