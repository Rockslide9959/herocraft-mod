package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.adamwarlock.AdamWarlockGoldTintLayer;
import com.projecthero.mod.client.adamwarlock.AdamWarlockSuitLayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2: Adam Warlock's suited arm in first person (crimson sleeve, gold gauntlet); v0.18.7: his bare arm tinted gold under it. */
@Mixin(PlayerRenderer.class)
public abstract class AdamWarlockFirstPersonArmMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$adamWarlockArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
			ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player) {
			return;
		}
		AdamWarlockGoldTintLayer.renderArm(pose, buffers, light, player, arm, sleeve); // v0.18.7: his own arm, tinted gold (under the Tunic)
		if (!AdamWarlockSuitLayer.tunicShows(player)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		AdamWarlockSuitLayer.renderArm(pose, buffers, light, player, arm, arm == model.rightArm);
	}
}
