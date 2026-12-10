package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.stand.TuskFinale;

import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.3 Tusk Act 4's Infinite Rotation: the Spin Charge it leaves works on any living thing, saved with it, for as long as it lives
 * ({@link TuskFinale#tickCharge}). After the effects have ticked, so putting its status effect back is safe.
 */
@Mixin(LivingEntity.class)
public abstract class TuskSpinChargeMixin {
	@Inject(method = "baseTick", at = @At("TAIL"))
	private void projecthero$spinCharge(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!self.level().isClientSide()) {
			TuskFinale.tickCharge(self);
		}
	}
}
