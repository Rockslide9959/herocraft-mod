package com.projecthero.mod.mixin;

import com.projecthero.mod.dampener.PowersOff;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 Power Dampener / Power Cuffs: a power doesn't heal or buff a player whose powers are off, and nobody sprints in cuffs. */
@Mixin(LivingEntity.class)
public abstract class DampenedLivingMixin {
	@Inject(method = "heal", at = @At("HEAD"), cancellable = true)
	private void projecthero$noPowerHeal(float amount, CallbackInfo ci) {
		if (PowersOff.refusesHeal((Entity) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$noPowerBuff(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
		if (effect != null && PowersOff.refusesEffect((Entity) (Object) this, effect.getEffect())) {
			cir.setReturnValue(false);
		}
	}

	@ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true)
	private boolean projecthero$noCuffedSprint(boolean sprinting) {
		return sprinting && !PowersOff.cuffed((Entity) (Object) this);
	}
}
