package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.5: during your own cutscene, another entity standing between the camera and you is not drawn -- e.g. a mob the Blue awakening's
 * explosion threw back into the shot blocked the whole crystal-shell shot.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class CinematicClearViewMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void projecthero$clearView(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (CinematicClient.blocksView(entity, x, y, z)) {
			cir.setReturnValue(false);
		}
	}
}
