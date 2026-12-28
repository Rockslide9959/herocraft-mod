package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.ironman.drone.RemoteEyes;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** v0.18.11 Mind Link ({@link RemoteEyes}): monsters round the suit stay. */
@Mixin(Mob.class)
public abstract class RemoteEyesMobMixin {
	@WrapOperation(method = "checkDespawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
	private double projecthero$pilotIsHere(Entity player, Entity mob, Operation<Double> original) {
		return RemoteEyes.nearer(mob, original.call(player, mob));
	}
}
