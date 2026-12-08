package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.saiyan.ape.ApeClient;
import com.projecthero.mod.client.saiyan.ape.ApeRenderer;
import com.projecthero.mod.saiyan.ape.ApeState;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2: a Great Ape is drawn as the ape ({@link ApeRenderer}), never the player -- armour, cape and held items included. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererApeMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void projecthero$buildApeRenderer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		ApeRenderer.rebuild(context);
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$renderApe(AbstractClientPlayer player, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light,
			CallbackInfo ci) {
		ApeState s = SaiyanApe.state(player);
		ApeRenderer renderer = ApeRenderer.get();
		if (s == null || renderer == null || player.isSpectator()) {
			return;
		}
		boolean shown = ApeRenderer.shown(player, s, partial);
		if (shown) {
			ci.cancel();
		}
		if (!player.isInvisible()) {
			renderer.draw(player, s, yaw, partial, pose, buffers, light, !shown);
		}
		if (!shown && !s.exiting()) {
			ApeClient.tremble(player, s, partial, pose);
		}
	}
}
