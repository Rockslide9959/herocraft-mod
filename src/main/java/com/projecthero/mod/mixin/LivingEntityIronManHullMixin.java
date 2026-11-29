package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.IronManDamage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.17.7 (user, Era I armour): the Mk I / Mk II / Mk III integrity takes exactly the damage the wearer took. The return
 * of {@code getDamageAfterMagicAbsorb} inside {@code actuallyHurt} (LivingEntity's and Player's) is the final damage --
 * after armour, toughness, Resistance and Protection -- so the suit is worn by that amount ({@link IronManDamage#wearHull}).
 * Server players only; read-only (the hit itself is untouched).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityIronManHullMixin {
	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
	private void projecthero$ironManHull(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ServerPlayer player) {
			IronManDamage.wearHull(player, source, cir.getReturnValueF());
		}
	}
}
