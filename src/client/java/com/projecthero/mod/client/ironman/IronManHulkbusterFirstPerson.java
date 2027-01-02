package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.HulkbusterCallSchedule;
import com.projecthero.mod.ironman.hulkbuster1.RepairTime;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.16.1: first person in the full Mark 8 -- instead of the player's hands, the Hulkbuster's own huge forearms and fists
 * (the body model's {@code forearm_*} / {@code hand_*} bones and texture) reach in from the bottom corners of the screen,
 * fists forward. A punch / swing drives the right fist forward; the Rocket Fist hides the right one while it is away
 * (the server's pose clock, like the body). Called from {@code ItemInHandRendererHulkbusterMixin}.
 */
public final class IronManHulkbusterFirstPerson {
	private static final Arms ARMS = new Arms();
	/** v0.16.7 (user): "they're slimmer than the old ones" -- the first-person gauntlets drawn this much bigger. */
	public static final float FIST_SCALE = 0.92f; // v0.18.12: the classic gauntlets are that big themselves
	private static Renderer renderer;

	private IronManHulkbusterFirstPerson() {
	}

	public static void render(float partialTick, PoseStack poseStack, MultiBufferSource buffer, LocalPlayer player, int packedLight) {
		if (renderer == null) {
			renderer = new Renderer();
		}
		float swing = player.getAttackAnim(partialTick);
		float punch = Mth.sin(Mth.sqrt(swing) * Mth.PI);
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		if (play != null && com.projecthero.mod.ironman.IronManAbilityFx.hulkbusterClip(play.anim()) != null) {
			float t = IronManAbilityPose.age(play);
			punch = Math.max(punch, 0.35f * Mth.sin(t * 0.35f) * Mth.sin(t * 0.35f));
		}
		float bob = Mth.sin((player.tickCount + partialTick) * 0.12f) * 0.012f;
		// v0.16.7 (user): the gauntlets are big and heavy again -- FIST_SCALE, pushed out into the bottom corners
		float[] eff = com.projecthero.mod.ironman.HulkbusterParts.of(player);
		renderer.rightTier = HulkbusterPartRender.tiers(eff)[com.projecthero.mod.ironman.HulkbusterParts.RARM];
		renderer.leftTier = HulkbusterPartRender.tiers(eff)[com.projecthero.mod.ironman.HulkbusterParts.LARM];
		// v0.17.7 (user-approved moveset): an ejected arm leaves no gauntlet in view
		// v0.17.7 (user): a destroyed arm stays on (its damaged texture); v0.18.11: until a replacement is called -- then it drops, and
		// the drone brings the new one in from the side and presses it home, and its fist clenches and opens (RepairTime's clock)
		if (swap(player, true, partialTick)) {
			drawArm(poseStack, buffer, packedLight, partialTick, true, 1.18f + sx, -1.12f + bob + sy, -2.0f - punch * 0.75f, punch);
		}
		if (swap(player, false, partialTick)) {
			drawArm(poseStack, buffer, packedLight, partialTick, false, -1.18f - sx, -1.17f - bob + sy, -2.05f, 0f);
		}
	}

	/** This frame's arm: how far out to its side / up, degrees left to twist, how clenched. */
	private static float sx, sy, twist, fist;

	/** Clip ticks: the drone has the forearm and the hand in front of the shoulder, the hand is pressed home (repair.js). */
	private static final int BROUGHT = 53, PRESSED = 66;

	/** Work out where the arm of a running replacement is; false = there is none on him now. */
	private static boolean swap(LocalPlayer player, boolean right, float partialTick) {
		sx = sy = twist = fist = 0f;
		int part = right ? com.projecthero.mod.ironman.HulkbusterParts.RARM : com.projecthero.mod.ironman.HulkbusterParts.LARM;
		boolean gone = (com.projecthero.mod.ironman.HulkbusterParts.missingPieces(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))
				& 1 << part) != 0;
		com.projecthero.mod.ironman.entity.HulkbusterPodEntity pod = HulkbusterVeronicaClient.partPod(player);
		if (pod == null || pod.part() != part) {
			return !gone;
		}
		float t = pod.age(partialTick) - RepairTime.START;
		if (t < BROUGHT) {
			if (!gone) {
				return true;
			}
			float d = pod.age(partialTick) - HulkbusterCallSchedule.EJECT_AT;
			sx = 0.03f * d;
			sy = -0.022f * d * d;
			twist = 4f * d;
			return d < 12f;
		}
		float in = 1f - Mth.clamp((t - BROUGHT) / (PRESSED - BROUGHT), 0f, 1f), since = t - PRESSED, shut = t - RepairTime.home(part);
		sx = 3.2f * in * in - (since > 0f && since < 4f ? 0.09f * Mth.sin(since / 4f * Mth.PI) : 0f);
		sy = 0.5f * in * in;
		fist = Mth.sin(Mth.clamp((shut - 1f) / 9f, 0f, 1f) * Mth.PI); // and it tries the fist once it works
		if (right) {
			renderer.rightTier = 0;
		} else {
			renderer.leftTier = 0;
		}
		return true;
	}

	private static void drawArm(PoseStack poseStack, MultiBufferSource buffer, int light, float partialTick, boolean right, float x, float y,
			float z, float punch) {
		poseStack.pushPose();
		poseStack.translate(x, y, z);
		poseStack.scale(FIST_SCALE, FIST_SCALE, FIST_SCALE);
		// the forearm points into the screen, tipped slightly in toward the centre, the fist leading
		poseStack.mulPose(Axis.YP.rotationDegrees(right ? 8f : -8f));
		poseStack.mulPose(Axis.XP.rotationDegrees(-8f - punch * 10f));
		// lay the forearm along the view, raised: the elbow (model +Y) down and back toward the camera, the fist up and
		// leading into the screen
		poseStack.mulPose(Axis.XP.rotationDegrees(118f));
		poseStack.mulPose(Axis.YP.rotationDegrees(right ? twist : -twist)); // about its own length
		renderer.side = right;
		renderer.render(poseStack, ARMS, buffer, null, null, light, partialTick);
		poseStack.popPose();
	}

	/** A bare animatable for the arm draw (no animations of its own). */
	static final class Arms implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return cache;
		}

		@Override
		public double getTick(Object object) {
			return 0;
		}
	}

	static final class Renderer extends GeoObjectRenderer<Arms> {
		boolean side;
		/** v0.16.7 (user) Veronica: each arm's damage tier (a broken arm shows its wrecked plating). */
		int rightTier;
		int leftTier;

		@Override
		public net.minecraft.client.renderer.RenderType getRenderType(Arms animatable, net.minecraft.resources.ResourceLocation texture,
				MultiBufferSource bufferSource, float partialTick) {
			net.minecraft.resources.ResourceLocation damaged = IronManBattleDamage.hulkbusterBody(side ? rightTier : leftTier, false);
			return super.getRenderType(animatable, damaged != null ? damaged : texture, bufferSource, partialTick);
		}

		Renderer() {
			super(new IronManHulkbusterModel<>());
			addRenderLayer(new com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.Lights<>(this));
		}

		@Override
		public void preRender(PoseStack poseStack, Arms animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
				boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
			super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
			if (isReRender) {
				return;
			}
			poseStack.translate(-0.5f, -0.51f, -0.5f); // undo the object renderer's block-centring
			for (GeoBone bone : model.topLevelBones()) {
				showOnly(bone, side ? "forearm_r" : "forearm_l", side ? "hand_r" : "hand_l");
			}
			// centre the forearm + fist (v0.18.12: x 8..17 px, y 12..31 px) on the origin (drawArm has already laid it along the view)
			float cx = (side ? -12.2f : 12.2f) / 16f;
			model.getBone(side ? "hand_r" : "hand_l").ifPresent(h -> h.updateScale(1f - 0.12f * fist, 1f - 0.32f * fist, 1f - 0.12f * fist)); // v0.18.11
			poseStack.translate(cx, -21.2f / 16f, 0f); // GeckoLib mirrors bedrock X, so the right forearm sits at +cx
		}

		/** v0.18.12: every box of a bone in one go. */
		@Override
		public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
			if (!bone.isHidden()) {
				com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.draw(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			}
		}

		private static void showOnly(GeoBone bone, String a, String b) {
			boolean keep = a.equals(bone.getName()) || b.equals(bone.getName());
			bone.setHidden(!keep);
			bone.setChildrenHidden(false);
			bone.updateRotation(0f, 0f, 0f);
			bone.updatePosition(0f, 0f, 0f);
			bone.updateScale(1f, 1f, 1f);
			for (GeoBone child : bone.getChildBones()) {
				showOnly(child, a, b);
			}
		}
	}
}
