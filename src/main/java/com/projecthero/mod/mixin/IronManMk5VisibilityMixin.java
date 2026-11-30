package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) Iron Man Mk V Stealth passive: mobs notice the wearer from half their normal detection range. Every mob's target
 * search ({@code TargetingConditions}) multiplies its range by {@code getVisibilityPercent}, so scaling that for a Mk V wearer
 * ({@link EraOneMk5Stealth#detectionFactor}) halves how close a mob must be before it picks him (the Moon Knight / spider pattern).
 * Revenge targeting (being hit) is untouched.
 */
@Mixin(LivingEntity.class)
public abstract class IronManMk5VisibilityMixin {
	@Inject(method = "getVisibilityPercent", at = @At("RETURN"), cancellable = true)
	private void projecthero$mk5HalfDetection(Entity looker, CallbackInfoReturnable<Double> cir) {
		if ((Object) this instanceof Player player && looker instanceof Mob) {
			double factor = EraOneMk5Stealth.detectionFactor(player);
			if (factor < 1.0) {
				cir.setReturnValue(cir.getReturnValue() * factor);
			}
		}
	}
}
