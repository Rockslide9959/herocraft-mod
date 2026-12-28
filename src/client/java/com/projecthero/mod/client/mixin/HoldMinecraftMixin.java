package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.incursion.HoldClient;

import net.minecraft.client.Minecraft;

/** v0.18.11: the use key takes hold of the other Earth when the screen says so; Esc lets go of it instead of pausing. */
@Mixin(value = Minecraft.class, priority = 900)
public abstract class HoldMinecraftMixin {
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdUp(CallbackInfo ci) {
		if (HoldClient.use()) {
			ci.cancel();
		}
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdNoAttack(CallbackInfoReturnable<Boolean> cir) {
		if (HoldClient.locked()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdNoMining(boolean leftClick, CallbackInfo ci) {
		if (HoldClient.locked()) {
			ci.cancel();
		}
	}

	@Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdLetGo(boolean pauseOnly, CallbackInfo ci) {
		if (HoldClient.letGo()) {
			ci.cancel();
		}
	}
}
