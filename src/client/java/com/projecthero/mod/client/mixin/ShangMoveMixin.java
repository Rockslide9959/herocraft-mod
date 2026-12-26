package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.shangchi.ShangMoveClient;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the rings move him ({@link ShangMoveClient}): swing, hook, stilts, platform, the run through the air. */
@Mixin(Player.class)
public abstract class ShangMoveMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void projecthero$shangTravel(Vec3 input, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer p && ShangMoveClient.travel(p, input)) {
			ci.cancel();
		}
	}
}
