package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.saiyan.kit.SaiyanKameFpArms;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.18.8: the Saiyan beam supers' first-person arms ({@link SaiyanKameFpArms}) are drawn by vanilla's {@code renderHand} (skin, sleeves,
 * suit and fur hand layers); right after its {@code setupAnim} the arm and sleeve parts are put at their origin, unturned, because
 * {@code SaiyanKameFpArms} has already placed them.
 */
@Mixin(PlayerRenderer.class)
public abstract class SaiyanKameArmPoseMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/PlayerModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", shift = At.Shift.AFTER))
	private void projecthero$kameArmPose(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
			CallbackInfo ci) {
		if (SaiyanKameFpArms.drawing()) {
			SaiyanKameFpArms.zero(arm, sleeve);
		}
	}
}
