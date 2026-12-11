package com.projecthero.mod.mixin;

import com.projecthero.mod.arthur.ArthurItems;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v0.18.5 Arthur's Knight's Guard uses the BLOCK use pose for the raised sword, and vanilla treats every BLOCK item as a shield (a full
 * block from the front). The guard is only 60% off ({@code ArthurDamage}), so Excalibur is never "blocking" to vanilla.
 */
@Mixin(LivingEntity.class)
public abstract class ExcaliburNotAShieldMixin {
	@Shadow
	public abstract ItemStack getUseItem();

	@Inject(method = "isBlocking", at = @At("HEAD"), cancellable = true)
	private void projecthero$excaliburIsNoShield(CallbackInfoReturnable<Boolean> cir) {
		if (getUseItem().is(ArthurItems.EXCALIBUR)) {
			cir.setReturnValue(false);
		}
	}
}
