package com.projecthero.mod.client.shangchi;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: his own two forearms in first person, with the rings on them. The same clips as the body's ({@link ShangPose}),
 * brought in front of the eyes; vanilla draws the skin. Where each arm was drawn is kept in view space, so the rings leaving and coming home
 * in the world meet the hand exactly, whatever the field of view.
 */
public final class ShangFp {
	private static final float HAND_PX = 9f;
	private static final Matrix4f[] VIEW = { new Matrix4f(), new Matrix4f() };
	private static final double[] DRAWN = { -100, -100 };
	private static boolean drawing;

	private ShangFp() {
	}

	/** {@code ShangFpArmPoseMixin}: is this hand draw one of ours (the part's own pose is zeroed)? */
	public static boolean drawing() {
		return drawing;
	}

	/** Do his own arms take the place of vanilla's? Always with an empty main hand, else while a move plays. */
	public static boolean active(AbstractClientPlayer p) {
		if (!ShangChi.hasPower(p) || p.isInvisible() || p.isScoping()) {
			return false;
		}
		RingsState r = Rings.peek(p);
		return p.getMainHandItem().isEmpty() || ShangPose.clip(p) || catching(p) || r.shape(RingShape.SWING) != null || r.shape(RingShape.PULL) != null;
	}

	/** Nothing in the other hand is drawn while a move uses both arms. */
	public static boolean hidesOffHand(AbstractClientPlayer p) {
		return ShangPose.clip(p) || catching(p);
	}

	/** His arms are out for the rings (not while he eats, draws a bow or strikes with what he holds). */
	private static boolean catching(AbstractClientPlayer p) {
		return !p.isUsingItem() && !p.swinging && (RingFlight.reach(p, true) > 0.02f || RingFlight.reach(p, false) > 0.02f);
	}

	/** The world pass is about to start: the arms as last drawn, turned with this frame's camera. */
	static void place(RingFlight.Track t, AbstractClientPlayer p, Camera cam, Matrix4f projection) {
		double now = ShangClock.now();
		float k = 1f / projection.m11() / (float) Math.tan(Math.toRadians(35));
		t.zoom = Mth.clamp(k, 0.4f, 2.5f);
		t.slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		for (int a = 0; a < 2; a++) {
			if (now - DRAWN[a] < 2) {
				t.arm[a].identity().rotate(cam.rotation()).scale(t.zoom, t.zoom, 1f).mul(VIEW[a]);
				t.cam[a] = cam.getPosition();
				t.armAt[a] = now;
			}
		}
	}

	private static Vector3f palm(float[] v, int at, boolean right) {
		float x = v[at], y = v[at + 1], z = v[at + 2], s = right ? 1 : -1;
		return new Vector3f(s * 0.20f - x / 16f * 0.72f, -0.31f - (y - 3.5f) / 16f * 0.62f, -0.56f + z / 16f * 0.74f);
	}

	/** The hand's way from the stance, half as far again: seen along the arm a blow looks shorter than it is. */
	private static Vector3f reach(float[] v, float[] rest, int at, boolean right) {
		Vector3f a = palm(rest, at, right), b = palm(v, at, right);
		b.sub(a).mul(1.55f).add(a);
		b.z = Mth.clamp(b.z, -1.35f, -0.36f);
		b.y = Mth.clamp(b.y, -0.75f, 0.30f);
		return b;
	}

	/** A kick: the leg comes up into view. */
	private static void leg(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float[] v, int at, boolean right) {
		float up = Mth.clamp((19 - v[at + 1]) / 5f, 0, 1) * Mth.clamp((-3 - v[at + 2]) / 3f, 0, 1);
		if (v[ShangClips.FEET] < 0.5f || up <= 0.01f || Math.abs(Mth.wrapDegrees(v[ShangClips.SPIN])) > 100) {
			return;
		}
		Vector3f foot = new Vector3f(-v[at] / 16f * 1.1f, -0.38f - (v[at + 1] - 9.5f) / 16f * 0.9f, -0.75f + v[at + 2] / 16f * 0.85f).lerp(new Vector3f(right ? 0.25f : -0.25f, -1.5f, -0.6f), 1 - up);
		Vector3f hip = new Vector3f(right ? 0.16f : -0.16f, -0.95f, -0.25f), y = new Vector3f(foot).sub(hip).normalize();
		Vector3f z = new Vector3f(0, 1, 0.2f);
		z.sub(new Vector3f(y).mul(z.dot(y))).normalize();
		pose.pushPose();
		pose.translate(foot.x, foot.y, foot.z);
		pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z).normalize(), y, z)));
		pose.translate(0, -12 / 16f, 0);
		renderLeg(pose, buffers, light, p, right);
		pose.popPose();
	}

	private static net.minecraft.client.model.PlayerModel<net.minecraft.world.entity.LivingEntity> wideLegs, slimLegs;

	/** His own leg, and whatever part of a costume he has on it. */
	private static void renderLeg(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, boolean right) {
		if (wideLegs == null) {
			wideLegs = legs(false);
			slimLegs = legs(true);
		}
		var m = p.getSkin().model() == PlayerSkin.Model.SLIM ? slimLegs : wideLegs;
		m.setAllVisible(false);
		var leg = right ? m.rightLeg : m.leftLeg;
		var over = right ? m.rightPants : m.leftPants;
		leg.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
		over.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
		leg.visible = true;
		boolean covered = com.projecthero.mod.shangchi.item.ShangOutfitItem.wornIn(p, net.minecraft.world.entity.EquipmentSlot.LEGS)
				|| com.projecthero.mod.shangchi.item.ShangOutfitItem.wornIn(p, net.minecraft.world.entity.EquipmentSlot.FEET);
		over.visible = !covered && p.isModelPartShown(right ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_PANTS_LEG : net.minecraft.world.entity.player.PlayerModelPart.LEFT_PANTS_LEG);
		var vc = buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(p.getSkin().texture()));
		leg.render(pose, vc, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		over.render(pose, vc, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		com.projecthero.mod.client.quirk.QuirkCostume.renderLegs(pose, buffers, light, p, m);
	}

	private static net.minecraft.client.model.PlayerModel<net.minecraft.world.entity.LivingEntity> legs(boolean slim) {
		return new net.minecraft.client.model.PlayerModel<>(net.minecraft.client.model.geom.builders.LayerDefinition.create(
				net.minecraft.client.model.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, slim), 64, 64).bakeRoot(), slim);
	}

	/** Draws both arms (from {@code ItemInHandRenderer.renderArmWithItem}, in the hands' pose). */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial) {
		if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) {
			return;
		}
		float[] v = ShangPose.pose(p);
		float w = ShangPose.fighting(p);
		w = w * w * (3 - 2 * w);
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		JointedLimbs.resetForHands();
		RingFlight.Track tr = RingFlight.track(p);
		RingShape swing = tr.shape(RingShape.SWING) != null ? tr.shape(RingShape.SWING) : tr.shape(RingShape.PULL);
		double now = ShangClock.now();
		float[] stance = ShangClips.stance(ShangChi.wind(p));
		leg(pose, buffers, light, p, v, ShangClips.RF, true);
		leg(pose, buffers, light, p, v, ShangClips.LF, false);
		for (int a = 0; a < 2; a++) {
			boolean right = a == 0;
			float s = right ? 1 : -1;
			if (!right && !p.getOffhandItem().isEmpty() && !hidesOffHand(p)) {
				continue;
			}
			Vector3f palm = reach(v, stance, right ? ShangClips.RH : ShangClips.LH, right);
			Vector3f easy = new Vector3f(s * 0.36f, -0.40f + 0.006f * Mth.sin((float) now * 0.1f + a), -0.78f);
			palm = easy.lerp(palm, w);
			Vector3f elbow = new Vector3f(palm).add(s * Mth.lerp(w, 0.20f, 0.24f), -0.40f, Mth.lerp(w, 0.42f, 0.50f));
			float out = ShangPose.clip(p) ? 0 : RingFlight.reach(p, right);
			if (out > 0) { // held out for his rings: the whole forearm in sight
				Vector3f to = new Vector3f(s * 0.27f, -0.17f, -0.98f);
				palm.lerp(to, out);
				elbow.lerp(to.add(s * 0.17f, -0.30f, 0.52f, new Vector3f()), out);
			}
			if (swing != null && right) { // his hand is on the chain
				Vec3 d = swing.a().subtract(p.getEyePosition(partial)).normalize();
				Vector3f in = new Quaternionf(Minecraft.getInstance().gameRenderer.getMainCamera().rotation()).invert().transform(d.toVector3f());
				if (in.z > -0.25f) {
					in.z = -0.25f;
				}
				in.normalize();
				Vector3f grip = new Vector3f(0.20f, -0.22f, -0.55f).add(new Vector3f(in).mul(0.42f));
				grip.x = Mth.clamp(grip.x, 0.02f, 0.5f);
				grip.y = Mth.clamp(grip.y, -0.32f, 0.24f);
				grip.z = Math.min(grip.z, -0.62f);
				palm = palm.lerp(grip, w);
				elbow = new Vector3f(palm).sub(new Vector3f(in).mul(0.5f)).add(0.10f, -0.26f, 0.12f);
			}
			float cx = (right ? -1f : 1f) * (slim ? 0.5f : 1f);
			Vector3f y = new Vector3f(palm).sub(elbow).normalize();
			// the back of the hand up and out
			Vector3f n = new Vector3f(right ? 0.45f : -0.45f, 0.9f, 0.1f);
			Vector3f z = new Vector3f(n).sub(new Vector3f(y).mul(n.dot(y))).normalize();
			Vector3f x = new Vector3f(y).cross(z).normalize();
			pose.pushPose();
			pose.translate(palm.x, palm.y, palm.z);
			pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
			pose.translate(-cx / 16f, -HAND_PX / 16f, 0f);
			VIEW[a].set(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
			DRAWN[a] = now;
			drawing = true;
			try {
				if (right) {
					pr.renderRightHand(pose, buffers, light, p);
				} else {
					pr.renderLeftHand(pose, buffers, light, p);
				}
			} finally {
				drawing = false;
			}
			if (ShangChi.hasRings(p)) {
				RingLayer.onArm(pose, buffers, light, tr, right, slim, false);
			}
			pose.popPose();
		}
	}
}
