package com.projecthero.mod.mixin;

import com.projecthero.mod.ironman.suit.SuitAfterDeath;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.11 (user): the Iron Man suit somebody dies in stays there ({@link SuitAfterDeath}). Here the death is certain and nothing has dropped yet. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSuitLeftMixin {
	@Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;dropAllDeathLoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void projecthero$suitStaysHere(DamageSource source, CallbackInfo ci) {
		SuitAfterDeath.died((ServerPlayer) (Object) this);
	}
}
