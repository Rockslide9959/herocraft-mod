package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.11: a shared cutscene may pose the players who are in it, after everything else has. */
@Mixin(value = PlayerModel.class, priority = 2000)
public abstract class CinematicPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$scenePose(LivingEntity e, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
		if (e instanceof AbstractClientPlayer p && CinematicClient.of(p.getId()) instanceof CinematicClient.Playing s && s.fx() != null) {
			s.fx().pose((PlayerModel<?>) (Object) this, s, s.time(age - (int) age));
		}
	}
}
