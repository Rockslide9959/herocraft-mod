package com.projecthero.mod.mixin;

import com.projecthero.mod.ironman.HulkbusterShield;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.11: whatever kills a Hulkbuster's pilot outright spends the suit instead ({@link HulkbusterShield#refusesDeath}). */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHulkbusterDeathMixin {
	@Inject(method = "die", at = @At("HEAD"), cancellable = true)
	private void projecthero$suitDiesFirst(DamageSource source, CallbackInfo ci) {
		if (HulkbusterShield.refusesDeath((ServerPlayer) (Object) this, source)) {
			ci.cancel();
		}
	}
}
