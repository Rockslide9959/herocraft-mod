package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits;

import net.minecraft.world.entity.LivingEntity;

/** v0.18.11: an Upgrade inside somebody's Iron Man suit sits where their eyes are: no click, shot or crosshair may stop at him. */
@Mixin(LivingEntity.class)
public abstract class UpgradeSuitHiddenMixin {
	@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
	private void projecthero$insideASuit(CallbackInfoReturnable<Boolean> cir) {
		if (UpgradeSuits.inside((LivingEntity) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
