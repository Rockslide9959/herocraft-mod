package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.falcon.FalconRender;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.17.1: the Falcon suit's sleeve and glove in first person, drawn over the bare arm vanilla just rendered (the wearer's
 * own sleeve layer is hidden while the suit shows), so it rides every swing of the hand.
 */
@Mixin(PlayerRenderer.class)
public abstract class FalconFirstPersonArmMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$falconSleeve(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
			ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player || player.isInvisible()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		if (FalconRender.suited(player)) {
			FalconRender.renderArm(pose, buffers, light, player, arm, arm == model.rightArm);
		} else if (com.projecthero.mod.client.antman.AntManRender.suited(player)) { // v0.18.11: the Ant-Man suit's sleeve and glove
			com.projecthero.mod.client.antman.AntManRender.renderArm(pose, buffers, light, player, arm, arm == model.rightArm);
		}
	}
}
