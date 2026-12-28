package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.incursion.HoldClient;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: under the other Earth nobody moves, and whoever is thrown down falls, before any flight has a say. */
@Mixin(value = Player.class, priority = 500)
public abstract class HoldTravelMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdStill(Vec3 way, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer p && HoldClient.travel(p)) {
			ci.cancel();
		}
	}
}
