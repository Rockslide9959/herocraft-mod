package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.titan.entity.TitanEntity;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: the server's reach check for a player's attack/interact measures to the Titan boss's whole posed body
 * (vanilla box plus the body boxes), so swinging at a fist or the head that sticks out past its narrow vanilla box
 * isn't thrown away as "too far".
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class TitanBodyReachMixin {
	@WrapOperation(method = "handleInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
	private AABB projecthero$titanReachBox(Entity target, Operation<AABB> original) {
		if (target instanceof TitanEntity titan) {
			return titan.reachBounds();
		}
		return original.call(target);
	}
}
