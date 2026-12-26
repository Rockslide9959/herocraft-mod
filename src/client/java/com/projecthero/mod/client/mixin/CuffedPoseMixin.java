package com.projecthero.mod.client.mixin;

import com.projecthero.mod.dampener.Cuffs;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.11: hands together in front of whoever is in Power Cuffs. Late, so it wins over the walk and any power's pose. */
@Mixin(value = HumanoidModel.class, priority = 1900)
public abstract class CuffedPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$cuffedHands(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		if (Cuffs.worn(entity) == null || entity.isUsingItem()) {
			return;
		}
		HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
		float bob = net.minecraft.util.Mth.sin(ageInTicks * 0.06f) * 0.03f + net.minecraft.util.Mth.cos(limbSwing * 0.66f) * 0.06f * limbSwingAmount;
		m.rightArm.xRot = m.leftArm.xRot = -0.75f + bob;
		m.rightArm.yRot = -0.5f;
		m.leftArm.yRot = 0.5f;
		m.rightArm.zRot = m.leftArm.zRot = 0f;
	}
}
