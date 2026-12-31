package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.waypoint.WaypointHud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;

/** v0.18.11: the colour of a soft waypoint's outline. Only answered for the client's own entities, never the integrated server's. */
@Mixin(Entity.class)
public abstract class SoftMarkGlowColorMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void projecthero$softMarkColour(CallbackInfoReturnable<Integer> cir) {
		Entity self = (Entity) (Object) this;
		if (!com.projecthero.mod.ironman.IronManHighlight.mayDecide(self)) {
			return;
		}
		int rgb = WaypointHud.outline(self);
		if (rgb >= 0) {
			cir.setReturnValue(rgb);
		}
	}
}
