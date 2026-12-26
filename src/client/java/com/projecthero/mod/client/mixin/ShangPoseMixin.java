package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.shangchi.ShangPose;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Shang-Chi's kung fu on the player model ({@link ShangPose}). */
@Mixin(HumanoidModel.class)
public abstract class ShangPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$shangBefore(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		ShangPose.before((HumanoidModel<?>) (Object) this);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$shangPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (com.projecthero.mod.client.shangchi.MasterStage.pose((HumanoidModel<?>) (Object) this)) {
			return; // his figure in a cutscene
		}
		if (entity instanceof Player p) {
			ShangPose.apply(p, (HumanoidModel<?>) (Object) this, limbSwingAmount);
		}
	}
}
