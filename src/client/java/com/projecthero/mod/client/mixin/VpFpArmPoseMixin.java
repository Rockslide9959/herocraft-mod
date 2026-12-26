package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.viltrumitepower.VpFp;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11 the Viltrumite power's first-person arms are placed by {@link VpFp}: the part's own pose is zeroed. */
@Mixin(PlayerRenderer.class)
public abstract class VpFpArmPoseMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/PlayerModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", shift = At.Shift.AFTER))
	private void projecthero$vpZero(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (VpFp.drawing()) {
			arm.loadPose(PartPose.ZERO);
			sleeve.loadPose(PartPose.ZERO);
		} else if (ViltrumitePower.hasPower(player)) { // the plain hand: the landing's kneel is for the body, it would lift the hand into view
			arm.loadPose(arm.getInitialPose());
			sleeve.loadPose(sleeve.getInitialPose());
		}
	}
}
