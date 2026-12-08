package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.TrialsGuard;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;

/** v0.18.2 Trials of Ares: a captive never leaves the dimension on their own and never dies ({@code /kill} and the void included). */
@Mixin(ServerPlayer.class)
public abstract class TrialsPlayerMixin {
	@Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
	private void projecthero$trialsStay(DimensionTransition to, CallbackInfoReturnable<Entity> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (to.newLevel() != self.level() && TrialsGuard.blocksTravel(self)) {
			cir.setReturnValue(self);
		}
	}

	@Inject(method = "die", at = @At("HEAD"), cancellable = true)
	private void projecthero$trialsBeaten(DamageSource source, CallbackInfo ci) {
		if (Trials.beaten((ServerPlayer) (Object) this, source)) {
			ci.cancel();
		}
	}
}
