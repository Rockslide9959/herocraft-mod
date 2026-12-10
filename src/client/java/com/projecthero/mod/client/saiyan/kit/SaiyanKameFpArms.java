package com.projecthero.mod.client.saiyan.kit;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 round 3 (user: "in first person the arms still cross each other and make a weird X ... make it look good"): the
 * Kamehameha's first-person arms are placed straight in view space, not through vanilla's first-person arm transforms. Each forearm
 * is aimed from a point off the bottom of the screen (where the elbow would be) to its palm, so the two can never cross:
 * <ul>
 *   <li><b>charging</b>: both forearms low on the main-hand side, wrists together, the main hand under the ball palm up and the
 *       off hand over it palm down (both rising in from below as the charge starts);</li>
 *   <li><b>firing</b>: both hands thrust in to just under the crosshair, side by side, heels of the palms together, palms forward,
 *       the forearms a "V" from the bottom corners;</li>
 * </ul>
 * The ball and the beam ({@link SaiyanKitHandFx}) use the same palm points. Worked out right-handed and mirrored for a left-hander.
 * The hand pass draws with a fixed field of view, so the FOV setting changes nothing here.
 */
public final class SaiyanKameFpArms {
	private SaiyanKameFpArms() {
	}

	/** Model px from an arm's pivot down its centre line to the middle of the palm. */
	private static final float PALM_PX = 9f;

	// right-handed, view space (blocks; camera at 0, looking down -z)
	// charging: the ball low on the main-hand side; the main forearm rises from the bottom corner under it (palm up), the off forearm
	// comes across from the other side, nearly level, over it (palm down). Palm points are on each arm's centre line, so they sit
	// half an arm (2 px) plus a gap off the ball.
	private static final Vec3 BALL = new Vec3(0.19, -0.34, -1.05);
	private static final Vec3 CH_MAIN = new Vec3(0.02, -0.195, 0.02), CH_OFF = new Vec3(-0.03, 0.195, -0.01);
	private static final Vec3 CH_MAIN_ELBOW = new Vec3(0.72, -1.02, -0.80), CH_OFF_ELBOW = new Vec3(-0.62, -0.30, -0.95);
	// firing: palms side by side a little under the crosshair (a whole arm's width apart, heels touching), the forearms a V
	private static final Vec3 FI_MAIN = new Vec3(0.145, -0.27, -1.0), FI_OFF = new Vec3(-0.145, -0.27, -1.0);
	private static final Vec3 FI_MAIN_ELBOW = new Vec3(0.58, -0.80, -0.58), FI_OFF_ELBOW = new Vec3(-0.58, -0.80, -0.58);
	/** How far below its place an arm starts as it rises in (and drops away at the end). */
	private static final Vec3 DROP = new Vec3(0, -0.65, 0.05);

	/** One arm this frame: palm point, elbow-side point, palm normal (view space, right-handed frame). */
	private record Arm(Vec3 palm, Vec3 elbow, Vec3 normal) {
	}

	/** Whether the Kamehameha owns your first-person arms right now (empty main hand). */
	public static boolean active(AbstractClientPlayer p) {
		return p.getMainHandItem().isEmpty() && (SaiyanKitClient.beamCharging(p) || SaiyanKitClient.beamFiring(p));
	}

	/** 0..1: how far into the fire pose (the thrust). */
	private static float thrust(AbstractClientPlayer p, float partial) {
		return SaiyanKitClient.beamFiring(p) ? smooth01(SaiyanKitClient.beamFireAge(p, partial) / 2f) : 0f;
	}

	/** 0..1: the arms risen into view (in at the start of the charge, away at the end of the beam). */
	private static float shown(AbstractClientPlayer p, float partial) {
		if (SaiyanKitClient.beamFiring(p)) {
			float fa = SaiyanKitClient.beamFireAge(p, partial);
			return smooth01((SaiyanKitClient.beamFireTicks(p) - fa) / 4f);
		}
		return smooth01(SaiyanKitClient.beamAge(p, partial) / 4f);
	}

	/** The ball's centre this frame (right-handed frame): it trembles a little as it fills. */
	private static Vec3 ball(AbstractClientPlayer p, float partial) {
		float c = SaiyanKitClient.beamCharge(p, partial), t = p.tickCount + partial;
		double k = 0.0025 * c * c;
		return BALL.add(Mth.sin(t * 3.1f) * k, Mth.sin(t * 4.3f + 1f) * k, 0);
	}

	private static Arm arm(AbstractClientPlayer p, float partial, boolean main) {
		float f = thrust(p, partial), in = shown(p, partial);
		Vec3 b = ball(p, partial);
		Vec3 chPalm = b.add(main ? CH_MAIN : CH_OFF);
		Vec3 palm = lerp(chPalm, main ? FI_MAIN : FI_OFF, f);
		Vec3 elbow = lerp(main ? CH_MAIN_ELBOW : CH_OFF_ELBOW, main ? FI_MAIN_ELBOW : FI_OFF_ELBOW, f);
		Vec3 down = DROP.scale(1f - in);
		Vec3 chNormal = b.subtract(chPalm).normalize();
		Vec3 fiNormal = new Vec3(main ? -0.25 : 0.25, 0.1, -1).normalize(); // palms forward, a touch inward
		return new Arm(palm.add(down), elbow.add(down), lerp(chNormal, fiNormal, f).normalize());
	}

	private static Vec3 mirror(Vec3 v, float side) {
		return side > 0 ? v : new Vec3(-v.x, v.y, v.z);
	}

	/** The middle of the palms (view space, this player's handedness): where the ball sits / the beam starts. */
	public static Vec3 palms(AbstractClientPlayer p, float partial) {
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		if (SaiyanKitClient.beamCharging(p)) {
			Vec3 b = ball(p, partial).add(DROP.scale(1f - shown(p, partial)));
			return mirror(b, side);
		}
		Arm a = arm(p, partial, true), o = arm(p, partial, false);
		return mirror(a.palm().add(o.palm()).scale(0.5).add(0, 0, -0.12), side);
	}

	/** Draws both arms (from {@code ItemInHandRenderer.renderArmWithItem}, in the hands' pose). */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial) {
		EntityRenderer<? super AbstractClientPlayer> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
		if (!(r instanceof PlayerRenderer pr)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = pr.getModel();
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		for (boolean main : new boolean[] { false, true }) {
			Arm a = arm(p, partial, main);
			boolean right = (side > 0) == main; // the right arm is the main one for a right-hander
			Vec3 palm = mirror(a.palm(), side), elbow = mirror(a.elbow(), side), normal = mirror(a.normal(), side);
			ModelPart arm = right ? model.rightArm : model.leftArm, sleeve = right ? model.rightSleeve : model.leftSleeve;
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
			PartPose armWas = arm.storePose(), sleeveWas = sleeve.storePose();
			boolean sleeveShown = sleeve.visible;
			arm.loadPose(PartPose.ZERO);
			sleeve.loadPose(PartPose.ZERO);
			sleeve.visible = p.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
			arm.render(pose, buffers.getBuffer(RenderType.entitySolid(p.getSkin().texture())), light, OverlayTexture.NO_OVERLAY);
			sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(p.getSkin().texture())), light, OverlayTexture.NO_OVERLAY);
			arm.loadPose(armWas);
			sleeve.loadPose(sleeveWas);
			sleeve.visible = sleeveShown;
			pose.popPose();
		}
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
