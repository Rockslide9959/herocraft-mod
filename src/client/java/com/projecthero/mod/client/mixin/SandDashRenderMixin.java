package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.mars.worm.WormToothBlade;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: somebody racing under the sand with the Worm Tooth Blade isn't drawn. */
@Mixin(EntityRenderDispatcher.class)
public abstract class SandDashRenderMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void projecthero$underSand(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof Player && entity.getAttachedOrElse(WormToothBlade.DASH, 0) == WormToothBlade.UNDER) {
			cir.setReturnValue(false);
		}
	}
}
