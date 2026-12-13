package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.saiyan.kit.SaiyanKitPose;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.3 Saiyan revamp: the move kit's limb poses on every player model ({@link SaiyanKitPose#apply}).
 * <p>v0.18.3: listed AFTER {@code HumanoidModelMixin} in projecthero.client.mixins.json, so its per-frame torso reset
 * ({@code projecthero$resetTorsoZ}, TAIL) runs before these poses instead of after them -- after them it undid the hip bend's
 * forward neck and the Exhausted pose's arms hung detached in front of the torso. (Since the reset moved to HEAD later in
 * v0.18.3 the list order no longer matters for any pose.)
 */
@Mixin(HumanoidModel.class)
public abstract class SaiyanKitPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$saiyanKitPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			SaiyanKitPose.apply(player, (HumanoidModel<?>) (Object) this);
			com.projecthero.mod.client.saiyan.trial.VegetaTrialFx.pose(player, (HumanoidModel<?>) (Object) this); // v0.18.7: the trial scenes
		}
	}
}
