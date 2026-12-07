package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.stand.TuskCrawlPose;
import com.projecthero.mod.client.stand.TuskWormhole;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.18.2 Tusk's Wormhole Uppercut: he spins down into the hole in the ground, then is gone until he comes up. And the crawl's height
 * ({@link TuskCrawlPose#ground}).
 */
@Mixin(PlayerRenderer.class)
public abstract class TuskSinkMixin {
	private static final float SINK = 6f;

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$gone(AbstractClientPlayer p, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		long at = Tusk.look(p).sunkAt();
		if (at != 0L && p.level().getGameTime() - at + partial >= SINK || TuskWormhole.hidden(p, partial)) {
			ci.cancel();
		}
	}

	/** Holding Shift draws your own body 2 px lower, as if sneaking: lying down that is into the floor. */
	@Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
	private void projecthero$noSneak(AbstractClientPlayer p, float partial, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.phys.Vec3> cir) {
		if (TuskCrawlPose.lying(p)) {
			cir.setReturnValue(net.minecraft.world.phys.Vec3.ZERO);
		}
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$ground(AbstractClientPlayer p, PoseStack pose, float bob, float bodyYaw, float partial, float scale, CallbackInfo ci) {
		TuskCrawlPose.ground(p, pose, partial);
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("HEAD"))
	private void projecthero$sink(AbstractClientPlayer p, PoseStack pose, float bob, float bodyYaw, float partial, float scale, CallbackInfo ci) {
		TuskWormhole.body(p, pose, partial);
		long at = Tusk.look(p).sunkAt();
		if (at != 0L) {
			float x = Math.min(1f, (p.level().getGameTime() - at + partial) / SINK), s = 1f - x * 0.7f;
			pose.translate(0f, -x * x * 1.1f, 0f);
			pose.mulPose(Axis.YP.rotationDegrees(x * x * 420f));
			pose.scale(s, 1f, s);
		}
	}
}
