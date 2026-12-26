package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.shangchi.RingConstructs;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Shang-Chi's Ring Ladder: any player beside it climbs like on a ladder ({@link RingConstructs#onLadder}). */
@Mixin(LivingEntity.class)
public abstract class ShangRingLadderMixin {
	@Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
	private void projecthero$ringLadder(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Player p && RingConstructs.onLadder(p)) {
			cir.setReturnValue(true);
		}
	}
}
