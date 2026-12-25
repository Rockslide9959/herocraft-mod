package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** v0.18.11 Hulkbuster V2 in Sentry Mode: a mob the parked suit has drawn onto itself takes nobody else as its target. */
@Mixin(Mob.class)
public abstract class HulkbusterWallMobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity projecthero$busyWithTheWall(LivingEntity target) {
		Mob self = (Mob) (Object) this;
		return target != null && !self.level().isClientSide() && HulkbusterWall.holds(self) ? null : target;
	}
}
