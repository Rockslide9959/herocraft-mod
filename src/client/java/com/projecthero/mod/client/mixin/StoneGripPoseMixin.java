package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.arthur.StoneTrialClient;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.7: the two-handed grip on the Sword in the Stone's hilt during the Trial of the Stone ({@link StoneTrialClient#pose}). */
@Mixin(HumanoidModel.class)
public abstract class StoneGripPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$stoneGrip(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			StoneTrialClient.pose(player, (HumanoidModel<?>) (Object) this);
		}
	}
}
