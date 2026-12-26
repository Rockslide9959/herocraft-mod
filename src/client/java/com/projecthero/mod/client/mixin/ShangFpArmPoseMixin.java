package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.shangchi.ShangFp;
import com.projecthero.mod.client.shangchi.ShangSuit;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11 Shang-Chi's first-person arms: placed by {@link ShangFp} (the part's own pose is zeroed), with his rolled sleeve over the skin. */
@Mixin(PlayerRenderer.class)
public abstract class ShangFpArmPoseMixin {
	private static final String HAND = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V";

	@Inject(method = HAND, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/PlayerModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", shift = At.Shift.AFTER))
	private void projecthero$shangZero(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (ShangFp.drawing()) {
			arm.loadPose(PartPose.ZERO);
			sleeve.loadPose(PartPose.ZERO);
		}
	}

	@Inject(method = HAND, at = @At("TAIL"))
	private void projecthero$shangSleeve(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		ShangSuit.renderArm(pose, buffers, light, player, arm, arm == model.rightArm);
	}
}
