package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.ironman.ability.era1.EraOneMk1Smoke;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * v0.17.7 round 2 (user) Iron Man Mk I Smoke Screen: a player hidden in a live smoke cloud (their own or a squadmate's,
 * {@link EraOneMk1Smoke#hidden}) cannot be taken as a mob's target -- the target goals, revenge targeting and the boss threat
 * table all go through {@code setTarget}. A mob keeps another target it already has instead of dropping it (the
 * {@code IronManMk5MobMixin} pattern).
 */
@Mixin(Mob.class)
public abstract class IronManSmokeMobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity projecthero$smokeHidesTarget(LivingEntity target) {
		Mob self = (Mob) (Object) this;
		if (target != null && !self.level().isClientSide() && EraOneMk1Smoke.hidden(target)) {
			LivingEntity current = self.getTarget();
			return current != null && current != target && current.isAlive() && !EraOneMk1Smoke.hidden(current) ? current : null;
		}
		return target;
	}
}
