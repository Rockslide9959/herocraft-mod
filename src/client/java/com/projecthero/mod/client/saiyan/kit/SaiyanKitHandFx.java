package com.projecthero.mod.client.saiyan.kit;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 (user: "making the animation for charging the kamehama look better ... and how it looks in first person"): the Kamehameha
 * in your own first-person view is drawn in the HAND pass ({@code mixin.SaiyanKitFirstPersonMixin}, just before the hands' batch is
 * drawn), not the world, so it sits between your cupped hands, sways and bobs with them and is never cut by a wall in front of you:
 * <ul>
 *   <li><b>charging</b>: the ball between the palms (where the two first-person hands' ends are this frame, worked out with
 *       vanilla's own arm transforms), a white heart in a blue body, a soft glow spilling over the fingers, small arcs crackling round
 *       it, all growing with the charge. It stays low in the main-hand corner: it never covers the crosshair.</li>
 *   <li><b>firing</b>: the beam leaves the palms and runs out to the middle of the view, where it meets the beam in the world
 *       ({@link SaiyanKitClient}, which starts the local player's own beam further out in first person).</li>
 * </ul>
 * Held items keep vanilla's hands; the ball then sits where the hands would be.
 */
public final class SaiyanKitHandFx {
	private SaiyanKitHandFx() {
	}

	/** From {@code ItemInHandRenderer.renderHandsWithItems}, before its {@code endBatch}: the pose is the hands' (view space, bobbing in). */
	public static void render(PoseStack hands, MultiBufferSource buffers, LocalPlayer p, float partial) {
		boolean charging = SaiyanKitClient.beamCharging(p), firing = SaiyanKitClient.beamFiring(p);
		if (!charging && !firing || BeamClashClient.hides(p)) {
			return;
		}
		// round 3: between the arms SaiyanKameFpArms draws (both from the same points); vanilla's hands with an item in the main hand
		Vec3 mid = SaiyanKameFpArms.active(p) ? SaiyanKameFpArms.palms(p, partial) : palms(hands, p, partial);
		Vector3f mv = hands.last().pose().transformPosition(new Vector3f((float) mid.x, (float) mid.y, (float) mid.z));
		if (SaiyanKameFpArms.active(p)) {
			mid = new Vec3(mv.x, mv.y, mv.z); // the arms are drawn in the hands' pose (bob and sway); so is the ball
		}
		int rgb = SaiyanKitClient.beamRgb(p);
		float t = p.tickCount + partial;
		MultiBufferSource was = SaiyanKitDraw.buffers;
		SaiyanKitDraw.buffers = buffers;
		PoseStack view = new PoseStack();
		Vec3 cam = Vec3.ZERO;
		if (charging) {
			float c = SaiyanKitClient.beamCharge(p, partial), age = SaiyanKitClient.beamAge(p, partial);
			float born = smooth01((age - 2f) / 5f); // it sparks into being as the hands lock
			float flick = 0.9f + 0.1f * Mth.sin(t * 2.3f) + 0.04f * Mth.sin(t * 7.1f);
			float rad = (0.035f + 0.065f * c) * (1f + 0.4f * SaiyanKitClient.beamOver(p, partial)) * flick * born;
			// v0.18.8 Final Flash: arms flung wide, a glow in each palm at the edges of the view (the ball comes when the palms meet)
			Vec3[] wide = SaiyanKameFpArms.active(p) ? SaiyanKameFpArms.flashPalms(p, partial) : null;
			if (wide != null) {
				for (Vec3 w : wide) {
					Vector3f wv = hands.last().pose().transformPosition(new Vector3f((float) w.x, (float) w.y, (float) w.z));
					Vec3 at = new Vec3(wv.x, wv.y, wv.z);
					SaiyanKitDraw.glow(view, cam, at, rad * 3.0f + 0.03f, rgb, (0.3f + 0.55f * c) * born);
					SaiyanKitDraw.orb(view, cam, at, rad * 0.7f, rgb, born);
					crackle(view, cam, at, rad * 0.7f, rgb, c * born, t);
				}
				SaiyanKitDraw.buffers = was;
				return;
			}
			// the glow over the fingers, then the ball itself, the rays, then the crackle
			SaiyanKitDraw.glow(view, cam, mid, rad * 3.8f + 0.03f, rgb, (0.3f + 0.55f * c) * born);
			SaiyanKitDraw.glow(view, cam, mid, rad * 1.8f, 0xFFFFFF, 0.3f * c * born);
			SaiyanKitDraw.orb(view, cam, mid, rad, rgb, born);
			SaiyanKitClient.kameRays(view, cam, mid, rad, 0.2f + 0.26f * c, 0.012f, rgb, c * born, t);
			crackle(view, cam, mid, rad, rgb, c * born, t);
		} else {
			float fa = SaiyanKitClient.beamFireAge(p, partial);
			int ft = SaiyanKitClient.beamFireTicks(p);
			float fade = Mth.clamp((ft - fa) / 5f, 0f, 1f);
			// only the light at the palms: the beam itself is the world one, which starts just under the crosshair between them.
			// (v0.18.3 fix: a short beam drawn here from the palms came out along a fixed world axis, a second beam off to the side)
			float boil = 0.85f + 0.15f * Mth.sin(t * 4.7f);
			SaiyanKitDraw.glow(view, cam, mid, 0.16f * boil * fade, rgb, 0.85f * fade);
			SaiyanKitDraw.orb(view, cam, mid, 0.045f * boil * fade, rgb, fade);
		}
		SaiyanKitDraw.buffers = was;
	}

	/** Little arcs crawling round the ball, a few flickering off it. */
	private static void crackle(PoseStack view, Vec3 cam, Vec3 at, float rad, int rgb, float k, float t) {
		if (k <= 0.05f) {
			return;
		}
		view.pushPose();
		view.translate(at.x, at.y, at.z);
		Matrix4f m = view.last().pose();
		for (int i = 0; i < 3; i++) {
			float ph = t * 0.8f + i * 2.1f;
			Vector3f dir = new Vector3f(Mth.cos(ph), Mth.sin(ph * 1.3f), Mth.sin(ph)).normalize();
			Vector3f aa = SaiyanKitDraw.perp(dir), bb = new Vector3f(dir).cross(aa).normalize();
			SaiyanKitDraw.helix(SaiyanKitDraw.G(), m, dir, aa, bb, rad * 1.7f, rad * 0.55f, ph, 0.0025f, 0.85f, 0.95f, 1f, 0.7f * k);
		}
		view.popPose();
		// sparks jumping off it, each a short life
		for (int i = 0; i < 4; i++) {
			float life = (t * 0.22f + SaiyanKitPose.hash(i * 11 + 3)) % 1f;
			int n = (int) (t * 0.22f + SaiyanKitPose.hash(i * 11 + 3));
			float a = SaiyanKitPose.hash(n * 7 + i) * Mth.TWO_PI, b = (SaiyanKitPose.hash(n * 13 + i) - 0.5f) * 2.4f;
			Vec3 out = new Vec3(Mth.cos(a) * Mth.cos(b), Mth.sin(b), Mth.sin(a) * Mth.cos(b));
			Vec3 from = at.add(out.scale(rad * (1.1f + 1.4f * life))), to = at.add(out.scale(rad * (1.6f + 2.4f * life)));
			SaiyanKitDraw.streak(view, cam, from, to, rad * 0.22f, rgb, 0.9f, (1f - life) * k);
		}
	}

	/**
	 * Between the two first-person hands this frame, view space: each hand's end found by running the hands' pose, the move's arm
	 * offset ({@link QuirkFirstPersonPose#apply}) and vanilla's {@code renderPlayerArm} transforms (no swing, fully equipped) down to
	 * the bottom of the arm. With an item in the main hand (vanilla's hands, no clip), where the cupped hands would be.
	 */
	static Vec3 palms(PoseStack hands, LocalPlayer p, float partial) {
		Matrix4f base = hands.last().pose();
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		QuirkFirstPersonPose.Sample s = p.getMainHandItem().isEmpty() ? SaiyanKitPose.firstPerson(p, partial) : null;
		if (s == null || s.weight() <= 0.01f) {
			Vector3f v = base.transformPosition(new Vector3f(side * 0.34f, -0.36f, -0.78f));
			return new Vec3(v.x, v.y, v.z);
		}
		Vector3f a = tip(base, s, true, side, slim, SaiyanKitPose.kameFpElbow(p, partial, true));
		Vector3f b = s.twoHanded() && p.getOffhandItem().isEmpty() ? tip(base, s, false, -side, slim, SaiyanKitPose.kameFpElbow(p, partial, false)) : a;
		return new Vec3((a.x + b.x) * 0.5, (a.y + b.y) * 0.5, (a.z + b.z) * 0.5);
	}

	/** The end of one first-person arm (the middle of its hand's bottom face), view space. */
	private static Vector3f tip(Matrix4f base, QuirkFirstPersonPose.Sample s, boolean main, float side, boolean slim, Quaternionf elbow) {
		PoseStack ps = new PoseStack();
		ps.last().pose().set(base);
		QuirkFirstPersonPose.apply(ps, s, main, side);
		// ItemInHandRenderer.renderPlayerArm, swing 0, equipped 0
		ps.translate(side * 0.64000005f, -0.6f, -0.71999997f);
		ps.mulPose(Axis.YP.rotationDegrees(side * 45f));
		ps.translate(side * -1f, 3.6f, 3.5f);
		ps.mulPose(Axis.ZP.rotationDegrees(side * 120f));
		ps.mulPose(Axis.XP.rotationDegrees(200f));
		ps.mulPose(Axis.YP.rotationDegrees(side * -135f));
		ps.translate(side * 5.6f, 0f, 0f);
		// PlayerRenderer.renderHand: the arm part at its pivot, xRot 0, vanilla's idle bob roll at age 0
		ps.translate(-side * 5f / 16f, 2f / 16f, 0f);
		ps.mulPose(new Quaternionf().rotationZYX(side * 0.1f, 0f, 0f));
		Vector3f end = new Vector3f(-side * (slim ? 0.5f : 1f) / 16f, 10f / 16f, 0f);
		if (elbow != null) {
			// the forearm folded about the elbow (JointedLimbs: the cube's centre line, 4 px below the pivot)
			Vector3f j = new Vector3f(end.x, 4f / 16f, 0f);
			end = elbow.transform(end.sub(j)).add(j);
		}
		return ps.last().pose().transformPosition(end);
	}

	private static float smooth01(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
