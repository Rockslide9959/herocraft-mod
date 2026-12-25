package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.hero.SaddleShift;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Tusk round 3, shared in v0.18.5 (Spin): in the saddle Shift is also the Shift+key modifier, so it only gets a Tusk or Spin
 * user down when it was not used for a move ({@link SaddleShift#dismounts}).
 */
@Mixin(Player.class)
public abstract class SaddleShiftMixin {
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void projecthero$saddleShift(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer p && SaddleShift.applies(p)) {
			cir.setReturnValue(com.projecthero.mod.ironman.entity.PetFlight.dismounts(p, SaddleShift.dismounts(p)));
		}
	}
}
