package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.FlightPoseHelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;

/**
 * The body half of the flight pose (the limbs live in {@code HumanoidModelMixin}): tilts the whole
 * player forward by {@link FlightPoseHelper#lean}, from upright while hovering through a slight
 * walking lean to fully horizontal while sprinting -- THOR_DESIGN.md's Flight power, with the
 * superman pose at the top end.
 *
 * <p>The head is deliberately <em>not</em> carried along by that tilt; {@code HumanoidModelMixin}
 * takes the same angle back out of the head part so it keeps looking where the player is looking
 * instead of being driven face-down into the ground at full sprint.
 *
 * <p>Everything keys off the smoothed pose values, which are driven by the synced flight flag and
 * the entity's own position/sprint state -- so remote viewers see the same animation the flying
 * player does.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	/** v0.18.11: the Sentry burst into light (Reform): no body until the light has gathered into one. */
	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
	private void projecthero$sentryReforming(AbstractClientPlayer player, float yaw, float partialTicks, PoseStack poseStack,
			net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (com.projecthero.mod.client.sentry.SentryGlowFx.hides(player)) {
			ci.cancel();
		}
	}

	/**
	 * Ceiling crawling: turn the model over.
	 *
	 * <p>Done to the <em>model</em> and not the camera, deliberately. Rolling a first-person view 180
	 * degrees is genuinely nauseating and makes the player's own controls unreadable, and the design
	 * is explicit that movement reliability and a legible camera come first. Rotating here instead
	 * costs nothing in either: the crawl still works exactly the same, the player still sees the world
	 * the right way up, and because it keys off the synced climb state every <em>other</em> player
	 * sees the upside-down pose too, which is the half that actually reads as Spider-Man.
	 */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$ceilingCrawlPose(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		if (!com.projecthero.mod.spider.SpiderClimb.onCeiling(player)) {
			return;
		}
		com.projecthero.mod.client.spider.SpiderHang.noteCeiling(player); // v0.16.2: a hang dropped from here starts flipped
		// Flip about the model's local Z (its facing axis at this point in setupRotations) and lift it
		// back onto the ceiling, since rotating about the feet would put the model below the surface.
		poseStack.translate(0.0f, player.getBbHeight() - 0.1f, 0.0f);
		poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
	}

	/**
	 * v0.16.1: the classic upside-down hang on a web line -- the whole body flipped head-down inside its (upright) box,
	 * feet at the top where the line is tied on. Keyed off the synced move flag, so every viewer sees it.
	 */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$upsideDownHang(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		// v0.16.2: eased in / out (a cartwheel about his middle), with a little sway while he climbs / lowers
		com.projecthero.mod.client.spider.SpiderHang.applyBodyRotation(player, poseStack, partialTicks);
	}

	/** v0.16.1: the living web swing -- the body hangs along the rope and rolls into turns; the corkscrew release. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$spiderSwingBody(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		com.projecthero.mod.client.spider.SpiderSwingPose.applyBodyRotation(player, poseStack, partialTicks);
	}

	/** v0.16.1: Spider-Man's flips (swing release, counter) and spins (Web Whip), the zip-kick lay-back. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$spiderFlip(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		float[] r = com.projecthero.mod.client.spider.SpiderPose.bodyRotation(player, partialTicks);
		if (r == null) {
			return;
		}
		poseStack.translate(0.0f, r[2], 0.0f);
		poseStack.mulPose(r[0] == 0f ? Axis.XP.rotationDegrees(r[1]) : Axis.YP.rotationDegrees(r[1]));
		poseStack.translate(0.0f, -r[2], 0.0f);
	}

	/** Wolverine Claw Dash: pitch the whole body forward into the lunge (limbs are posed in HumanoidModelMixin). */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$clawDashLean(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		if (com.projecthero.mod.client.wolverine.WolverineDashPose.amount(player) <= 0.0f) {
			return;
		}
		poseStack.translate(0.0f, 0.3f, 0.0f);
		poseStack.mulPose(Axis.XP.rotationDegrees(-com.projecthero.mod.client.wolverine.WolverineDashPose.LEAN_DEGREES));
	}

	/** v0.16.1: Wolverine's Whirlwind (Shift+G) -- the whole body spins a full turn per spin, about its own axis. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$wolverineWhirl(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		float deg = com.projecthero.mod.client.wolverine.WolverineClawPose.spinDegrees(player, partialTicks);
		if (deg != 0.0f) {
			poseStack.mulPose(Axis.YP.rotationDegrees(deg));
		}
	}

	/** v0.15.16: the Punisher's Tactical Roll -- a full tumble about the body's middle (forward / back / to either side). */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$punisherRoll(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		float[] r = com.projecthero.mod.client.punisher.PunisherGunPose.rollAngle(player, partialTicks);
		if (r == null) {
			return;
		}
		poseStack.translate(0.0f, 0.75f - r[2], 0.0f);
		poseStack.mulPose(r[0] == 0f ? Axis.XP.rotationDegrees(r[1]) : Axis.ZP.rotationDegrees(r[1]));
		poseStack.translate(0.0f, -0.75f, 0.0f);
	}

	/** v0.15.18: the Punisher's Brutal Strike leans the body into the punch, the Breach Kick back away from the kick. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$punisherMeleeLean(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		float lean = com.projecthero.mod.client.punisher.PunisherGunPose.meleeLean(player, partialTicks);
		if (lean != 0.0f) {
			poseStack.mulPose(Axis.XP.rotationDegrees(lean)); // about the feet; + = back
		}
	}

	/** v0.16.7 (user): climbing out of / into a Hulkbuster's back, the whole body pitches about the hips. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$hulkbusterClimb(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		com.projecthero.mod.client.ironman.HulkbusterClimbPose.rotate(player, poseStack);
	}

	/** v0.14.11: the speed-force whirl of a Flash Ring suit-up (two turns) / suit-down (one turn back). */
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$flashWhirl(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		float spin = com.projecthero.mod.client.flash.FlashSuitReveal.spin(player, partialTicks)
				+ com.projecthero.mod.client.sentry.SentryClipPose.spin(player, partialTicks); // v0.18.11: Golden Cyclone
		if (spin != 0.0f) {
			poseStack.mulPose(Axis.YP.rotationDegrees(-spin));
		}
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void projecthero$leanWhileFlying(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
			float rotationYaw, float partialTicks, float scale, CallbackInfo ci) {
		// v0.15.9 Repulsor Boots: a slow hover bob, and a bank into a strafe -- before the lean, so the banked body
		// then leans forward along its own axis. Local +X is the flier's right here, and a positive Z rotation tips the
		// top toward -X, hence the minus. (IronManFlightFxClient mirrors this order for the boot jets.)
		// v0.17.3 flight feel: every other flight's hover bob too (FlightPoseHelper#bob; 0 for Iron Man)
		float bob = com.projecthero.mod.client.ironman.IronManFlightPose.bootsBob(player, partialTicks)
				+ FlightPoseHelper.bob(player, partialTicks)
				+ com.projecthero.mod.client.sentry.SentrySuitUp.lift(player, partialTicks) // v0.18.11: he floats while his suit forms
				+ com.projecthero.mod.client.sentry.SentryFlightPose.lift(player, partialTicks); // v0.18.11: the crouch of his take-off
		if (bob != 0.0f) {
			poseStack.translate(0.0f, bob, 0.0f);
		}
		float roll = com.projecthero.mod.client.ironman.IronManFlightPose.bootsRoll(player, partialTicks);
		if (Math.abs(roll) >= 0.05f) {
			poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));
		}
		float lean = FlightPoseHelper.lean(player, partialTicks);
		// v0.16.2 Physics Flight: roll the body about its own long axis (the flight path) through its middle -- around
		// the forward axis while still fairly upright, along the body once laid out flat or diving. Before the lean, so
		// it turns the already-leaned body; a positive roll drops the flier's right side (local +X).
		float physicsRoll = FlightPoseHelper.roll(player, partialTicks)
				+ com.projecthero.mod.client.mutation.FlightClient.barrelRoll(player, partialTicks) // v0.16.5 Barrel Roll spin
				+ com.projecthero.mod.client.sentry.SentryFlightPose.roll(player, partialTicks); // v0.18.11: his deep turns and rolls
		if (Math.abs(physicsRoll) >= 0.05f) {
			float l = lean * Mth.DEG_TO_RAD;
			float axis = Math.max(lean, 90.0f) * Mth.DEG_TO_RAD;
			float cy = 0.9f * Mth.cos(l);
			float cz = -0.9f * Mth.sin(l);
			poseStack.translate(0.0f, cy, cz);
			poseStack.mulPose(new org.joml.Quaternionf().rotationAxis(physicsRoll * Mth.DEG_TO_RAD, 0.0f, Mth.cos(axis),
					-Mth.sin(axis)));
			poseStack.translate(0.0f, -cy, -cz);
		}
		if (Math.abs(lean) < 0.05f) {
			return;
		}

		// Negative: by this point setupRotations has already yawed the model so its local -Z
		// axis points along the player's facing direction; a *positive* X rotation tips the
		// head toward +Z (backward, away from facing) -- negative tips it toward -Z (forward),
		// which is the dive-forward pose we actually want.
		poseStack.mulPose(Axis.XP.rotationDegrees(-lean));
	}
}
