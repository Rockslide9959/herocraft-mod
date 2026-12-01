package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.ironman.IronManHulkbusterAnimatable;
import com.projecthero.mod.client.ironman.IronManHulkbusterRenderer;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.16.1: a player wearing the full Mark 8 HULKBUSTER is drawn as the segmented Hulkbuster body
 * ({@link IronManHulkbusterRenderer}) instead of the vanilla player + armour -- the same player-replacement trick as the
 * Hulk. Invisible players stay invisible.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererHulkbusterMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void projecthero$buildHulkbusterRenderer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		IronManHulkbusterRenderer.rebuild(context);
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$renderHulkbuster(AbstractClientPlayer player, float entityYaw, float partialTicks,
			PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
		IronManHulkbusterRenderer renderer = IronManHulkbusterRenderer.get();
		if (renderer == null || !IronManHulkbusterAnimatable.active(player)) {
			return;
		}
		ci.cancel();
		if (!player.isInvisible()) {
			renderer.renderBody(player, entityYaw, partialTicks, poseStack, buffer, packedLight);
		}
	}

	/**
	 * v0.17.7 (user): during the Veronica build the pilot is drawn lifted into the Hulkbuster's torso
	 * ({@code HulkbusterBuildClient#pilotLift}) at their normal size, so the plates close round a player sitting in the suit's
	 * chest rather than one standing in its boots. Never invisible: the plates hide them as they lock on.
	 */
	@Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("TAIL"))
	private void projecthero$tuckPilot(AbstractClientPlayer player, PoseStack poseStack, float partialTick, CallbackInfo ci) {
		// v0.17.7 (user: "I dont want the black underarmour thing ... make it look good with the player"): no under-frame and no
		// tuck any more -- the pilot, at their normal size, is held up into the suit's torso (head in its helmet, body in its chest,
		// legs in its hips) while the plates close round them. Here the model is upside down (scale -1 -1 1) and scaled by the
		// entity's scale and the player renderer's 0.9375, so the lift in blocks is divided back out.
		float lift = com.projecthero.mod.client.ironman.HulkbusterBuildClient.pilotLift(player, partialTick);
		if (lift <= 0f) {
			float k = com.projecthero.mod.client.ironman.HulkbusterBuildClient.pilotScale(player, partialTick); // climbing in / out
			if (k > 1.001f) {
				poseStack.scale(k, k, k);
			}
		}
		if (lift > 0f) {
			poseStack.translate(0f, -lift / (0.9375f * Math.max(0.01f, player.getScale())), 0f);
			// v0.17.7 (user): and drawn bigger, so the head fills the helmet, the chest the chest cavity and the legs reach the thighs
			float k = com.projecthero.mod.client.ironman.HulkbusterBuildClient.pilotScale(player, partialTick);
			poseStack.scale(k, k, k);
		}
	}

	/**
	 * v0.16.7 (user) Veronica: the mid-air build -- the player (in whatever suit they wear) is drawn as normal and the
	 * Hulkbuster's arrived / flying pieces round them.
	 */
	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("RETURN"))
	private void projecthero$renderHulkbusterBuild(AbstractClientPlayer player, float entityYaw, float partialTicks,
			PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
		IronManHulkbusterRenderer renderer = IronManHulkbusterRenderer.get();
		if (renderer == null || player.isInvisible() || IronManHulkbusterAnimatable.active(player)
				|| com.projecthero.mod.client.ironman.HulkbusterVeronicaClient.buildPose(player, partialTicks) == null) {
			return;
		}
		var pod = com.projecthero.mod.client.ironman.HulkbusterVeronicaClient.buildPod(player);
		renderer.renderBody(player, entityYaw, partialTicks, poseStack, buffer, packedLight); // v0.17.7: the pilot moves and turns during the build
	}
}
