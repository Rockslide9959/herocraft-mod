package com.projecthero.mod.client.saiyan.kit;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.JointedLimbs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * The first-person arms of the Saiyan beam supers (Kamehameha, Galick Gun and the form beams on G; Final Flash has its own charge).
 * Each forearm is placed straight in view space, aimed from a point below the screen (where the elbow would be) to its palm, so the
 * two never cross:
 * <ul>
 *   <li><b>charging</b> (v0.18.8, user: "it looks really weird"): both forearms rise in from the bottom edge to the main-hand hip, the
 *       hands cupped either side of the ball, palms in, the main hand on its outer side (stacked over and under it, the near forearm
 *       always crossed in front of the ball in first person). Final Flash: both arms flung wide, a palm glowing at each edge of the
 *       view;</li>
 *   <li><b>firing</b>: both hands thrust in together to just under the crosshair, heels of the palms touching, palms forward, the
 *       forearms a "V" from the bottom corners.</li>
 * </ul>
 * v0.18.8: the arms are drawn through vanilla's {@code PlayerRenderer.renderRightHand / renderLeftHand}, so the skin, sleeve settings,
 * slim arms, suit and fur hand layers (and other mods' first-person arm hooks) all apply; {@code SaiyanKameArmPoseMixin} only zeroes
 * the arm part's own pose right before vanilla draws it, so the placement here is exact. The old direct {@code ModelPart.render}
 * skipped all of that and, with a bend left set by another player's render (see {@link JointedLimbs#resetForHands}), could draw the
 * arms as split, untextured boxes.
 * <p>The ball and the beam ({@link SaiyanKitHandFx}) use the same palm points. Worked out right-handed and mirrored for a left-hander.
 * The hand pass draws with a fixed field of view, so the FOV setting changes nothing here.
 */
public final class SaiyanKameFpArms {
	private SaiyanKameFpArms() {
	}

	/** Model px from an arm's pivot down its centre line to the middle of the palm. */
	private static final float PALM_PX = 9f;

	// right-handed, view space (blocks; camera at 0, looking down -z; the hand pass sees about +-0.70 up/down at z -1)
	// charging: the ball low on the main-hand side (the hip), cupped between the hands, palms in, the main hand on its outer side; palm
	// points on each arm's centre line, half an arm (2 px) plus a gap off it
	private static final Vec3 BALL = new Vec3(0.29, -0.28, -1.0);
	private static final Vec3 CH_MAIN = new Vec3(0.19, -0.03, 0.02), CH_OFF = new Vec3(-0.19, -0.03, 0.02);
	/** Below the ball, toward the camera and off the bottom edge (as vanilla's arm comes in), so neither forearm crosses in front of it. */
	private static final Vec3 CH_MAIN_ELBOW = new Vec3(0.56, -0.78, -0.52), CH_OFF_ELBOW = new Vec3(0.08, -0.80, -0.52);
	// Final Flash charge: arms flung wide, the palms at the edges of the view, a little under the eyeline, facing out and forward
	private static final Vec3 FF_MAIN = new Vec3(0.98, -0.20, -0.95), FF_OFF = new Vec3(-0.98, -0.20, -0.95);
	private static final Vec3 FF_MAIN_ELBOW = new Vec3(1.30, -0.75, -0.45), FF_OFF_ELBOW = new Vec3(-1.30, -0.75, -0.45);
	// firing: palms side by side a little under the crosshair (a whole arm's width apart, heels touching), the forearms a V
	private static final Vec3 FI_MAIN = new Vec3(0.145, -0.27, -1.0), FI_OFF = new Vec3(-0.145, -0.27, -1.0);
	private static final Vec3 FI_MAIN_ELBOW = new Vec3(0.58, -0.80, -0.58), FI_OFF_ELBOW = new Vec3(-0.58, -0.80, -0.58);
	/** How far below its place an arm starts as it rises in (and drops away at the end). */
	private static final Vec3 DROP = new Vec3(0, -0.7, 0.08);

	/** Set while {@link #render} has vanilla draw one of these arms ({@code SaiyanKameArmPoseMixin} zeroes the part's pose). */
	private static boolean drawing;

	/** One arm this frame: palm point, elbow-side point, palm normal (view space, right-handed frame). */
	private record Arm(Vec3 palm, Vec3 elbow, Vec3 normal) {
	}

	/** Whether the beam supers own your first-person arms right now (empty main hand). */
	public static boolean active(AbstractClientPlayer p) {
		return p.getMainHandItem().isEmpty() && (SaiyanKitClient.beamCharging(p) || SaiyanKitClient.beamFiring(p));
	}

	/** {@code SaiyanKameArmPoseMixin}: is this hand draw one of ours? */
	public static boolean drawing() {
		return drawing;
	}

	private static boolean flash(AbstractClientPlayer p) {
		return SaiyanKitClient.beamStyle(p) == 2;
	}

	/** 0..1: how far into the fire pose (the thrust; Final Flash's arms swing in from wide, a little slower). */
	private static float thrust(AbstractClientPlayer p, float partial) {
		return SaiyanKitClient.beamFiring(p) ? smooth01(SaiyanKitClient.beamFireAge(p, partial) / (flash(p) ? 4f : 3f)) : 0f;
	}

	/** 0..1: the arms risen into view (in at the start of the charge, away at the end of the beam). */
	private static float shown(AbstractClientPlayer p, float partial) {
		if (SaiyanKitClient.beamFiring(p)) {
			float fa = SaiyanKitClient.beamFireAge(p, partial);
			return smooth01((SaiyanKitClient.beamFireTicks(p) - fa) / 5f);
		}
		return smooth01(SaiyanKitClient.beamAge(p, partial) / 5f);
	}

	/** The ball's centre this frame (right-handed frame): it trembles a little as it fills. */
	private static Vec3 ball(AbstractClientPlayer p, float partial) {
		float c = SaiyanKitClient.beamCharge(p, partial), t = p.tickCount + partial;
		double k = 0.0025 * c * c;
		return BALL.add(Mth.sin(t * 3.1f) * k, Mth.sin(t * 4.3f + 1f) * k, 0);
	}

	private static Arm arm(AbstractClientPlayer p, float partial, boolean main) {
		float f = thrust(p, partial), in = shown(p, partial);
		Vec3 chPalm, chElbow, chNormal;
		if (flash(p)) {
			float c = SaiyanKitClient.beamCharge(p, partial), t = p.tickCount + partial;
			Vec3 shake = new Vec3(0, Mth.sin(t * 3.7f + (main ? 0f : 2f)) * 0.004 * c, 0);
			chPalm = (main ? FF_MAIN : FF_OFF).add(shake);
			chElbow = main ? FF_MAIN_ELBOW : FF_OFF_ELBOW;
			chNormal = new Vec3(main ? 0.55 : -0.55, 0.05, -1).normalize(); // palms out and forward
		} else {
			Vec3 b = ball(p, partial);
			chPalm = b.add(main ? CH_MAIN : CH_OFF);
			chElbow = main ? CH_MAIN_ELBOW : CH_OFF_ELBOW;
			chNormal = b.subtract(chPalm).normalize(); // cupped round the ball
		}
		Vec3 palm = lerp(chPalm, main ? FI_MAIN : FI_OFF, f);
		Vec3 elbow = lerp(chElbow, main ? FI_MAIN_ELBOW : FI_OFF_ELBOW, f);
		Vec3 down = DROP.scale(1f - in);
		Vec3 fiNormal = new Vec3(main ? -0.25 : 0.25, 0.1, -1).normalize(); // palms forward, a touch inward
		return new Arm(palm.add(down), elbow.add(down), lerp(chNormal, fiNormal, f).normalize());
	}

	private static Vec3 mirror(Vec3 v, float side) {
		return side > 0 ? v : new Vec3(-v.x, v.y, v.z);
	}

	/** The middle of the palms (view space, this player's handedness): where the ball sits / the beam starts. */
	public static Vec3 palms(AbstractClientPlayer p, float partial) {
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		if (SaiyanKitClient.beamCharging(p) && !flash(p)) {
			Vec3 b = ball(p, partial).add(DROP.scale(1f - shown(p, partial)));
			return mirror(b, side);
		}
		Arm a = arm(p, partial, true), o = arm(p, partial, false);
		return mirror(a.palm().add(o.palm()).scale(0.5).add(0, 0, -0.12), side);
	}

	/**
	 * Final Flash's charge: the two palms (view space, this player's handedness), each a glow; null for every other beam or once it
	 * fires.
	 */
	public static Vec3[] flashPalms(AbstractClientPlayer p, float partial) {
		if (!SaiyanKitClient.beamCharging(p) || !flash(p)) {
			return null;
		}
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		Vec3[] out = new Vec3[2];
		for (int i = 0; i < 2; i++) {
			Arm a = arm(p, partial, i == 0);
			out[i] = mirror(a.palm().add(a.normal().scale(0.09)), side);
		}
		return out;
	}

	/** Draws both arms (from {@code ItemInHandRenderer.renderArmWithItem}, in the hands' pose). */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial) {
		EntityRenderer<? super AbstractClientPlayer> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
		if (!(r instanceof PlayerRenderer pr)) {
			return;
		}
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		JointedLimbs.resetForHands(); // straight arms, whatever another player's render left set
		for (boolean main : new boolean[] { false, true }) {
			Arm a = arm(p, partial, main);
			boolean right = (side > 0) == main; // the right arm is the main one for a right-hander
			Vec3 palm = mirror(a.palm(), side), elbow = mirror(a.elbow(), side), normal = mirror(a.normal(), side);
			float cx = (right ? -1f : 1f) * (slim ? 0.5f : 1f);
			// model +y runs down the arm to the hand; the palm is +x on the right arm, -x on the left
			Vector3f y = toV(palm.subtract(elbow).normalize());
			Vector3f n = toV(right ? normal : normal.scale(-1));
			Vector3f x = new Vector3f(n).sub(new Vector3f(y).mul(n.dot(y))).normalize();
			Vector3f z = new Vector3f(x).cross(y).normalize();
			Matrix3f m = new Matrix3f(x, y, z);
			pose.pushPose();
			pose.translate(palm.x, palm.y, palm.z);
			pose.mulPose(new Quaternionf().setFromNormalized(m));
			pose.translate(-cx / 16f, -PALM_PX / 16f, 0f);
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
			pose.popPose();
		}
	}

	/** {@code SaiyanKameArmPoseMixin}: the arm and sleeve parts at their model origin, unturned (this class places them). */
	public static void zero(ModelPart arm, ModelPart sleeve) {
		arm.loadPose(PartPose.ZERO);
		sleeve.loadPose(PartPose.ZERO);
	}

	private static Vector3f toV(Vec3 v) {
		return new Vector3f((float) v.x, (float) v.y, (float) v.z);
	}

	private static Vec3 lerp(Vec3 a, Vec3 b, float t) {
		return a.add(b.subtract(a).scale(t));
	}

	private static float smooth01(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
