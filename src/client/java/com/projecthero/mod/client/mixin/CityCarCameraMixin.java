package com.projecthero.mod.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.projecthero.mod.city.cars.CityCarEntity;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** v0.18.11: in a City car the third-person camera hangs far enough back to see the car and the road. */
@Mixin(Camera.class)
public abstract class CityCarCameraMixin {
	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"), index = 0)
	private float projecthero$behindTheCar(float distance, @Local(argsOnly = true) Entity entity) {
		return entity != null && entity.getVehicle() instanceof CityCarEntity c ? Math.max(distance, (float) c.kind().half + 5.5f) : distance;
	}
}
