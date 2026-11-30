package com.projecthero.mod.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v0.17.7 (user) the Mk VIII Space armour's Sealed Life Support: a wearer can't be given poison or wither
 * ({@code ironman.ability.era1.EraTwoMk8Moves#blocksEffect}). Inert for everyone else.
 */
@Mixin(LivingEntity.class)
public abstract class SpaceLifeSupportMixin {
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void projecthero$spaceLifeSupport(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.blocksEffect((LivingEntity) (Object) this, effect)) {
			cir.setReturnValue(false);
		}
	}
}
