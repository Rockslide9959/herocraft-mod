package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.arthur.ArthurFormRender;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2: Arthur Pendragon's gauntleted arm in first person. v0.18.5: in the Arthur Pendragon form the player is drawn in Arthur's
 * skin ({@link ArthurFormRender#skin}) through {@code getTextureLocation}; the first-person arm ({@code renderHand} reads the real skin)
 * is redrawn in it.
 */
@Mixin(PlayerRenderer.class)
public abstract class ArthurFirstPersonArmMixin {
	@Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("RETURN"), cancellable = true)
	private void projecthero$arthurSkin(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
		if (ArthurFormRender.skinShows(player)) {
			cir.setReturnValue(ArthurFormRender.skin(player));
		}
	}

	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$arthurArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
			ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player || player.isInvisible() || !ArthurFormRender.skinShows(player)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		ArthurFormRender.renderArm(pose, buffers, light, player, arm, arm == model.rightArm);
	}
}
