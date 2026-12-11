package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.rogue.RogueFx;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** v0.18.5 Rogue: a mob's or boss's memory makes its kind glow for her alone. */
@Mixin(Minecraft.class)
public abstract class RogueGlimpseGlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void projecthero$rogueGlimpse(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (RogueFx.glows(entity)) {
			cir.setReturnValue(true);
		}
	}
}
