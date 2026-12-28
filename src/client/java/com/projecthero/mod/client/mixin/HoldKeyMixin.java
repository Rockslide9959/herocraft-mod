package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.InputConstants;
import com.projecthero.mod.client.incursion.HoldClient;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/** v0.18.11: while they hold up the other Earth the walking keys play the notes and nothing else happens; chat, the player list and the camera stay. */
@Mixin(KeyMapping.class)
public abstract class HoldKeyMixin {
	@Shadow
	private int clickCount;

	@Inject(method = "set", at = @At("HEAD"))
	private static void projecthero$notes(InputConstants.Key key, boolean held, CallbackInfo ci) {
		HoldClient.raw(key, held);
	}

	@Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdNotDown(CallbackInfoReturnable<Boolean> cir) {
		if (HoldClient.locked() && !projecthero$free()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdNoPress(CallbackInfoReturnable<Boolean> cir) {
		if (HoldClient.locked() && !projecthero$free()) {
			clickCount = 0;
			cir.setReturnValue(false);
		}
	}

	private boolean projecthero$free() {
		Options o = Minecraft.getInstance().options;
		Object self = this;
		return self == o.keyChat || self == o.keyCommand || self == o.keyPlayerList || self == o.keyScreenshot || self == o.keyFullscreen || self == o.keyTogglePerspective || self == o.keySmoothCamera;
	}
}
