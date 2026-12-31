package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.waypoint.WaypointHud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** v0.18.11 (user): who a soft waypoint outlines (the paramedic's injured), on this player's screen only. */
@Mixin(Minecraft.class)
public abstract class SoftMarkGlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void projecthero$softMarkGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (WaypointHud.outline(entity) >= 0) {
			cir.setReturnValue(true);
		}
	}
}
