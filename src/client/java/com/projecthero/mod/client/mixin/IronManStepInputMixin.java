package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.IronManSentryClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/**
 * v0.18.11: a player whose Sentry Mode suit is opening, closing or walking them out / in stands up straight -- the chord that
 * parks it (sneak + C) would otherwise leave them crouched inside it, their legs out through its back.
 */
@Mixin(KeyboardInput.class)
public abstract class IronManStepInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$standInSuit(CallbackInfo ci) {
		if (Minecraft.getInstance().player != null && IronManSentryClient.steppingUpright(Minecraft.getInstance().player)) {
			((Input) (Object) this).shiftKeyDown = false;
		}
	}
}
