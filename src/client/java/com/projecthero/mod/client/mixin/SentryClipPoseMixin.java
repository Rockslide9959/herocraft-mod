package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.sentry.SentryClipPose;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Sentry moveset 3's moves on the player model ({@link SentryClipPose}); {@code ShangPoseMixin} puts moved parts back first. */
@Mixin(HumanoidModel.class)
public abstract class SentryClipPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$sentryPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player p) {
			SentryClipPose.apply(p, (HumanoidModel<?>) (Object) this, limbSwingAmount);
		}
	}
}
