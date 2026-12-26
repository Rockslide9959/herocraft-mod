package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.saiyan.Saiyan;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 (user: "Saiyans take fall damage"): no fall for a Saiyan at the source, any form, Base included -- the landing never
 * becomes damage, a thud or the fall sound at all. {@code SaiyanDamage} still cancels any fall-type damage that arrives some other
 * way (another mod's landing code calling {@code hurt} with a fall source); every other damage is untouched.
 */
@Mixin(Player.class)
public abstract class SaiyanNoFallMixin {
	@Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
	private void projecthero$saiyanNoFall(float distance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (Saiyan.hasPower(self) && !com.projecthero.mod.dampener.PowersOff.off(self)) {
			self.resetFallDistance();
			cir.setReturnValue(false);
		}
	}
}
