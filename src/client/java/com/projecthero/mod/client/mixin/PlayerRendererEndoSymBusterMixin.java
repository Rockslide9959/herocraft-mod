package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.nano.EndoSymBuster;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.11 Mk XVIII, Hulkbuster Form: the big body, over its wearer while it closes and then instead of them (their name stays). */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererEndoSymBusterMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private PlayerRendererEndoSymBusterMixin(EntityRendererProvider.Context context, PlayerModel<AbstractClientPlayer> model, float shadow) {
		super(context, model, shadow);
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$endoSymBuster(AbstractClientPlayer player, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!EndoSymBuster.on(player)) {
			return;
		}
		EndoSymBuster.render(player, partial, pose, buffers, light);
		if (EndoSymBuster.hides(player, partial)) {
			if (shouldShowName(player)) {
				renderNameTag(player, player.getDisplayName(), pose, buffers, light, partial);
			}
			ci.cancel();
		}
	}
}
