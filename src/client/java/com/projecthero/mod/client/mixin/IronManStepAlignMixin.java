package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.ironman.IronManSentryClient;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: a player stepping out of / into a Sentry Mode suit is drawn upright and lined up with it, so nothing of them comes out through its back. */
@Mixin(PlayerRenderer.class)
public abstract class IronManStepAlignMixin {
	@Inject(method = "setModelProperties(Lnet/minecraft/client/player/AbstractClientPlayer;)V", at = @At("TAIL"))
	private void projecthero$upright(AbstractClientPlayer player, CallbackInfo ci) {
		if (IronManSentryClient.steppingUpright(player)) {
			((PlayerModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel()).crouching = false;
		}
	}

	@Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"),
			cancellable = true)
	private void projecthero$lineUp(AbstractClientPlayer player, float partialTick, CallbackInfoReturnable<Vec3> cir) {
		Vec3 by = IronManSentryClient.stepOffset(player, partialTick);
		if (by != null) {
			cir.setReturnValue(by);
		}
	}

	/** v0.18.12: for a few frames after a big suit is off, the server's "back to your own size" hasn't come yet: no giant standing in the suit. */
	@Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("TAIL"))
	private void projecthero$ownSize(AbstractClientPlayer player, com.mojang.blaze3d.vertex.PoseStack pose, float partialTick, CallbackInfo ci) {
		com.projecthero.mod.ironman.entity.IronManSentryEntity s = IronManSentryClient.stepping(player);
		if (s != null && s.suit() != null && s.suit().scale() > 1.2f && Math.abs(player.getScale() - s.suit().scale()) < 0.05f
				&& com.projecthero.mod.ironman.IronManArmor.wornSuitId(player) == null) {
			float own = 1f / player.getScale();
			pose.scale(own, own, own);
		}
	}
}
