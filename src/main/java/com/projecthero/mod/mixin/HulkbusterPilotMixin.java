package com.projecthero.mod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.projecthero.mod.ironman.HulkbusterShield;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11: nothing but the void and /kill reaches whoever is sealed in a Hulkbuster ({@link HulkbusterShield}). */
@Mixin(LivingEntity.class)
public abstract class HulkbusterPilotMixin {
	@WrapMethod(method = "hurt")
	private boolean projecthero$suitTookIt(DamageSource source, float amount, Operation<Boolean> original) {
		return (Object) this instanceof ServerPlayer p ? HulkbusterShield.aroundHurt(p, source, amount, () -> original.call(source, amount))
				: original.call(source, amount);
	}

	@Inject(method = "setHealth", at = @At("HEAD"), cancellable = true)
	private void projecthero$sealedPilot(float health, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer p && HulkbusterShield.refusesHealth(p, health)) {
			ci.cancel();
		}
	}

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$sealedFromPoison(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
		if (effect != null && (Object) this instanceof ServerPlayer p && HulkbusterShield.refusesEffect(p, effect.getEffect())) {
			cir.setReturnValue(false);
		}
	}
}
