package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.space.rocket.RocketCamera;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** v0.18.2: no hotbar, hearts or crosshair over a rocket's launch; and its own HUD says how to climb out. */
@Mixin(Gui.class)
public abstract class RocketGuiMixin {
	@Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
	private void projecthero$rocketHotbar(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (RocketCamera.scene()) {
			ci.cancel();
		}
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void projecthero$rocketCrosshair(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (RocketCamera.mine() != null) {
			ci.cancel();
		}
	}

	@Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
	private void projecthero$rocketHint(Component message, boolean animate, CallbackInfo ci) {
		if (RocketCamera.mine() != null && message.getContents() instanceof TranslatableContents tc && "mount.onboard".equals(tc.getKey())) {
			ci.cancel();
		}
	}
}
