package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: nothing heals a Saiyan in Super Saiyan Blue Kaioken. */
@Mixin(LivingEntity.class)
public abstract class SaiyanNoHealMixin {
	@Inject(method = "heal", at = @At("HEAD"), cancellable = true)
	private void projecthero$blueKaiokenNeverHeals(float amount, CallbackInfo ci) {
		if ((Object) this instanceof Player p && Saiyan.form(p) == SaiyanForm.SSB_KAIOKEN) {
			ci.cancel();
		}
	}
}
