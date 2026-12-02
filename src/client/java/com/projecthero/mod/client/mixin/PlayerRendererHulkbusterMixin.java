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
		if (renderer != null && !IronManHulkbusterAnimatable.active(player) && !player.isInvisible()) {
			// v0.17.7 round 9: the call's last piece has clamped shut -- the suit is whole, so the pilot is no longer drawn inside it
			// (their shirt would show through the dark reactor before it lights)
			var pod = com.projecthero.mod.client.ironman.HulkbusterVeronicaClient.buildPod(player);
			float age = pod == null ? -1f : pod.age(partialTicks);
			if (pod != null && age >= com.projecthero.mod.client.ironman.HulkbusterBuildClient.bodyEnclosedAt()) {
				ci.cancel();
				// below the helmet the suit is whole: only the pilot's head is drawn (until the faceplate has shut and settled)
				if (age < com.projecthero.mod.ironman.HulkbusterCallSchedule.lastLock()
						+ com.projecthero.mod.client.ironman.HulkbusterBuildClient.SETTLE_TICKS) {
					projecthero$pilotHead(player, partialTicks, poseStack, buffer, packedLight);
				}
				renderer.renderBody(player, entityYaw, partialTicks, poseStack, buffer, packedLight);
				return;
			}
		}
		if (renderer == null || !IronManHulkbusterAnimatable.active(player)) {
			return;
		}
		ci.cancel();
		if (!player.isInvisible()) {
			renderer.renderBody(player, entityYaw, partialTicks, poseStack, buffer, packedLight);
		}
	}

	/** v0.17.7 round 9: the pilot's head alone (skin + hat layer), placed and turned as the vanilla render would place it, lifted. */
	private void projecthero$pilotHead(AbstractClientPlayer player, float partial, PoseStack poseStack, MultiBufferSource buffer, int light) {
		net.minecraft.client.model.PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		float bodyYaw = net.minecraft.util.Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
		float headYaw = net.minecraft.util.Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot);
		float lift = com.projecthero.mod.client.ironman.HulkbusterBuildClient.pilotLift(player, partial);
		float s = Math.max(0.01f, player.getScale());
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - bodyYaw));
		poseStack.scale(-1f, -1f, 1f);
		poseStack.scale(0.9375f, 0.9375f, 0.9375f);
		poseStack.translate(0f, -lift / (0.9375f * s), 0f);
		poseStack.translate(0f, -1.501f, 0f);
		float yaw = net.minecraft.util.Mth.wrapDegrees(headYaw - bodyYaw) * net.minecraft.util.Mth.DEG_TO_RAD;
		float pitch = player.getViewXRot(partial) * net.minecraft.util.Mth.DEG_TO_RAD;
		var vc = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(player.getSkin().texture()));
		int overlay = net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(player, 0f);
		for (net.minecraft.client.model.geom.ModelPart part : new net.minecraft.client.model.geom.ModelPart[] { model.head, model.hat }) {
			boolean was = part.visible;
			part.setPos(0f, 0f, 0f);
			part.setRotation(pitch, yaw, 0f);
			part.visible = true;
			part.render(poseStack, vc, light, overlay);
			part.visible = was;
		}
		poseStack.popPose();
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
		// v0.17.7 round 9 (user: never grow the player model): lifted only, at their own size, so the top of their torso meets the
		// top of the Hulkbuster's torso and the head comes out of it
		float lift = com.projecthero.mod.client.ironman.HulkbusterBuildClient.pilotLift(player, partialTick);
		if (lift > 0f) {
			poseStack.translate(0f, -lift / (0.9375f * Math.max(0.01f, player.getScale())), 0f);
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
