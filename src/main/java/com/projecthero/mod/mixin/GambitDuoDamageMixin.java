package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.gambit.GambitDuo;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.2: Rogue and Gambit side by side hit 10% harder (server side). */
@Mixin(LivingEntity.class)
public abstract class GambitDuoDamageMixin {
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
	private float projecthero$rogueAndGambit(float amount, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return self.level().isClientSide() ? amount : GambitDuo.scaleOutgoing(self, source, amount);
	}
}
