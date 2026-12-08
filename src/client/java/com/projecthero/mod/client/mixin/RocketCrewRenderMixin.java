package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.rocket.RocketEntity;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;

/** v0.18.2: people inside a rocket aren't drawn (their faces are in its portholes), so a Hulk doesn't stick out of the hull. */
@Mixin(EntityRenderDispatcher.class)
public abstract class RocketCrewRenderMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void projecthero$insideRocket(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (entity.getRootVehicle() instanceof RocketEntity && !(entity instanceof RocketEntity)) {
			cir.setReturnValue(false);
		}
	}
}
