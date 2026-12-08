package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.gambit.GambitClient;
import com.projecthero.mod.client.gambit.GambitPose;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2 Gambit: the vault's flip (third person), and his sleeve, cards and staff on the first-person arm. */
@Mixin(PlayerRenderer.class)
public abstract class GambitArmMixin {
	private static final String HAND = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V";

	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$gambitFlip(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partial, float scale, CallbackInfo ci) {
		GambitPose.flip(player, pose, partial);
	}

	@Inject(method = HAND, at = @At("HEAD"))
	private void projecthero$gambitHandStart(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
			CallbackInfo ci) {
		GambitPose.firstPersonHand = true;
	}

	@Inject(method = HAND, at = @At("TAIL"))
	private void projecthero$gambitHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
			CallbackInfo ci) {
		GambitPose.firstPersonHand = false;
		if (player == Minecraft.getInstance().player) {
			PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
			GambitClient.firstPersonArm(pose, buffers, light, player, arm, arm == model.rightArm);
		}
	}
}
