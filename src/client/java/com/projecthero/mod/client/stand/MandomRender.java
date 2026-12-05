package com.projecthero.mod.client.stand;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.maxsteel.TurboDraw;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 (user: "make mandom look really good, make the watch model look really good aswell"): Mandom and Ringo's watch,
 * built from lit geometry on the player model so the straps stay pinned to the arms through every animation.
 * <ul>
 *   <li><b>Mandom</b> ({@link #renderStand}, Stand users only, while summoned): the egg-shaped magenta head behind Ringo's right
 *       shoulder, a diamond net of dark cords with a gold rivet at every crossing, a brown leather collar with two gold strap
 *       buckles; twelve watch-strap tendrils (punched strap holes, gold keepers) out of its underside, ten ending in three-pronged
 *       gold claws dug into his arms, back and chest, two hanging loose and swaying. Summoning grows the head and pays the straps
 *       out; a rewind makes the rivets glow pink and the straps ripple.</li>
 *   <li><b>The watch</b> ({@link #renderWatch}, whenever he holds Mandom; first person too): a gold link bracelet round the right
 *       wrist, a round gold case on the back of the wrist (bezel, lugs, crown at three), a cream dial with hour and minute marks,
 *       hour / minute hands showing the world's time of day and a red second hand ticking each second. On a rewind the second
 *       hand sweeps back six seconds, the minute hand spins one full turn backwards and the dial glows.</li>
 * </ul>
 * Model space throughout: 1 unit = 1 texel, +y down, -z the front. Root-space points come from the posed {@link ModelPart}s.
 */
public final class MandomRender {
	static final int LIGHT_FULL = 0xF000F0;
	private static final int SHELL_LIT = 0xD8689A, SHELL_DARK = 0x7A1F4E, NET = 0x4A1430;
	private static final int STRAP = 0xA8386A, STRAP_EDGE = 0x701F48, HOLE = 0x2E0A1C;
	private static final int GOLD = 0xE6B94E, GOLD_LIT = 0xFFE395, GOLD_DARK = 0x9E7226;
	private static final int LEATHER = 0x8C4A2C, LEATHER_DARK = 0x5A2D19;
	private static final int DIAL = 0xF3EBD6, DIAL_GLOW = 0xFFD2EA, INK = 0x1C2238, SECOND = 0xC8323A, GLOW = 0xFF7AC0;
	private static final float REWIND_TICKS = 20f;

	private MandomRender() {
	}

	// ================================================================ state

	public static boolean isMandom(StandState s) {
		return s != null && s.isUser() && StandType.byId(s.standId) == StandType.MANDOM;
	}

	/** How far out the Stand is, 0..1 (summon / dismiss), or 0 when it is away. */
	static float appear(Player p, StandState s, float partial) {
		float age = p.level().getGameTime() - s.animStart + partial;
		if (s.animId == StandState.ANIM_SUMMON && age >= 0f && age < StandConfig.SUMMON_ANIM_TICKS) {
			return Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0.05f, 1f);
		}
		if (s.summoned) {
			return 1f;
		}
		if (s.animId == StandState.ANIM_DISMISS && age >= 0f && age < StandConfig.SUMMON_ANIM_TICKS) {
			return 1f - Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0f, 1f);
		}
		return 0f;
	}

	/** 0..1 through the rewind flourish (Mandom's V), or -1. */
	static float rewind(Player p, StandState s, float partial) {
		float age = p.level().getGameTime() - s.animStart + partial;
		return s.animId == StandState.ANIM_THE_WORLD && age >= 0f && age < REWIND_TICKS ? age / REWIND_TICKS : -1f;
	}

	private static float ease(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	// ================================================================ Mandom (third person)

	/** One strap: which part it grips (0 right arm, 1 left arm, 2 body, -1 hangs loose), where (part space) and its outward normal. */
	private record Strap(int part, float x, float y, float z, float nx, float ny, float nz, float th, float ph, boolean keeper) {
	}

	private static Strap[] straps(boolean slim) {
		float rOut = slim ? -2.05f : -3.05f;
		float lOut = slim ? 2.05f : 3.05f;
		float pi = Mth.PI;
		return new Strap[] {
				new Strap(0, rOut, 0.6f, 0.3f, -1, 0, 0, 0.62f * pi, -2.10f, false), // right upper arm, outside
				new Strap(0, -1.0f, 3.2f, 2.05f, 0, 0, 1, 0.70f * pi, -1.75f, true), // right upper arm, back
				new Strap(0, rOut, 4.6f, -0.6f, -1, 0, 0, 0.78f * pi, -2.30f, false), // right forearm, outside
				new Strap(0, -0.6f, 5.8f, 2.05f, 0, 0, 1, 0.84f * pi, -1.65f, false), // right forearm, back
				new Strap(2, -2.6f, 5.0f, 2.05f, 0, 0, 1, 0.86f * pi, -1.05f, true), // back, right side
				new Strap(2, 2.0f, 3.0f, 2.05f, 0, 0, 1, 0.66f * pi, -0.55f, false), // back, left shoulder blade
				new Strap(2, 0.6f, 9.6f, 2.05f, 0, 0, 1, 0.92f * pi, -0.80f, false), // lower back
				new Strap(1, 1.0f, 2.6f, 2.05f, 0, 0, 1, 0.60f * pi, -0.35f, false), // left upper arm, back
				new Strap(1, lOut, 6.6f, 0.3f, 1, 0, 0, 0.74f * pi, -0.15f, true), // left forearm, outside
				new Strap(2, -3.0f, 2.6f, -2.05f, 0, 0, -1, 0.42f * pi, -2.60f, false), // over the right shoulder onto the chest
				new Strap(-1, -1.0f, 9.5f, 3.0f, 0, -1, 0, 0.76f * pi, 1.05f, false), // hanging loose behind
				new Strap(-1, -2.5f, 8.5f, 1.0f, 0, -1, 0, 0.82f * pi, 2.60f, false), // hanging loose, outside
		};
	}

	/** {@code part}'s local point (lx, ly, lz) in root space. */
	private static Vector3f root(ModelPart part, float lx, float ly, float lz) {
		Vector3f v = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).transform(new Vector3f(lx, ly, lz));
		return v.add(part.x, part.y, part.z);
	}

	private static Vector3f rootDir(ModelPart part, float nx, float ny, float nz) {
		return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).transform(new Vector3f(nx, ny, nz)).normalize();
	}

	// the head (an egg, local space: centred, +y down)
	private static final float RX = 3.9f, RY = 4.8f, RZ = 3.5f;

	private static Vector3f eggLocal(float th, float ph, float lift) {
		float egg = 1f + 0.10f * (th / Mth.PI - 0.5f) * 2f; // a little fuller towards the bottom
		float st = Mth.sin(th);
		Vector3f p = new Vector3f(RX * st * Mth.cos(ph) * egg, -RY * Mth.cos(th), RZ * st * Mth.sin(ph) * egg);
		if (lift != 0f) {
			p.add(eggNormal(p).mul(lift));
		}
		return p;
	}

	private static Vector3f eggNormal(Vector3f p) {
		return new Vector3f(p.x / (RX * RX), p.y / (RY * RY), p.z / (RZ * RZ)).normalize();
	}

	public static void renderStand(PoseStack pose, MultiBufferSource buffers, int light, Player p, StandState s, PlayerModel<?> m,
			boolean slim, float partial) {
		float appear = appear(p, s, partial);
		if (appear <= 0.01f) {
			return;
		}
		float rw = rewind(p, s, partial);
		float glow = rw < 0f ? 0f : Mth.sin(rw * Mth.PI);
		float t = p.tickCount + partial;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TurboDraw.WHITE));
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		PoseStack.Pose pp = pose.last();

		// the head: behind the right shoulder, leaning out and back, breathing a little
		float bob = Mth.sin(t * 0.09f) * 0.25f;
		Vector3f headC = root(m.body, -4.0f, -2.2f + bob, 5.2f);
		Quaternionf hq = new Quaternionf().rotationZYX(m.body.zRot, m.body.yRot, m.body.xRot).rotateZ(0.32f + Mth.sin(t * 0.05f) * 0.03f)
				.rotateX(-0.30f);
		float hs = 0.35f + 0.65f * ease(appear);
		Vector3f bodyC = root(m.body, 0f, 6f, 0f);

		// --- the shell: padded diamonds (bright in the middle of each cell, dark where the cords cross)
		int lat = 24, lon = 40;
		for (int i = 0; i < lat; i++) {
			float th0 = Mth.PI * i / lat, th1 = Mth.PI * (i + 1) / lat;
			for (int j = 0; j < lon; j++) {
				float ph0 = Mth.TWO_PI * j / lon, ph1 = Mth.TWO_PI * (j + 1) / lon;
				float thc = (th0 + th1) * 0.5f, phc = (ph0 + ph1) * 0.5f;
				float h = Mth.cos(7f * thc) * Mth.cos(12f * phc); // 1 at the cord crossings, -1 mid-cell
				int col = lerp(SHELL_DARK, SHELL_LIT, 0.15f + 0.85f * (1f - h) * 0.5f);
				Vector3f a = head(headC, hq, hs, eggLocal(th0, ph0, 0f));
				Vector3f b = head(headC, hq, hs, eggLocal(th0, ph1, 0f));
				Vector3f c = head(headC, hq, hs, eggLocal(th1, ph1, 0f));
				Vector3f d = head(headC, hq, hs, eggLocal(th1, ph0, 0f));
				Vector3f n = hq.transform(eggNormal(eggLocal(thc, phc, 0f)));
				quad(vc, pp, a, b, c, d, n, col, light);
			}
		}
		// --- the net: cords between staggered rows of crossings, a gold rivet on each crossing
		int rows = 6, cols = 12;
		int cordCol = glow > 0f ? lerp(NET, GLOW, glow * 0.6f) : NET;
		int rivetCol = glow > 0f ? lerp(GOLD, GLOW, glow) : GOLD;
		int rivetLight = glow > 0.05f ? LIGHT_FULL : light;
		Vector3f[] line = new Vector3f[5];
		for (int k = 1; k <= rows; k++) {
			float th = Mth.PI * k / (rows + 1);
			for (int mI = 0; mI < cols; mI++) {
				float ph = Mth.TWO_PI * mI / cols + (k % 2 == 1 ? Mth.PI / cols : 0f);
				if (k < rows) {
					float thN = Mth.PI * (k + 1) / (rows + 1);
					for (int side = -1; side <= 1; side += 2) {
						float phN = ph + side * Mth.PI / cols;
						for (int q = 0; q < line.length; q++) {
							float f = q / (float) (line.length - 1);
							line[q] = head(headC, hq, hs, eggLocal(Mth.lerp(f, th, thN), Mth.lerp(f, ph, phN), 0.06f));
						}
						tube(vc, pp, line, line.length, 0.24f * hs, 0.14f * hs, headC, cordCol, cordCol, light);
					}
				}
				Vector3f at = head(headC, hq, hs, eggLocal(th, ph, 0.14f));
				Vector3f n = hq.transform(eggNormal(eggLocal(th, ph, 0f)));
				Vector3f[] f = frame(n);
				obox(vc, pp, at, f[1], f[2], n, 0.32f * hs, 0.32f * hs, 0.17f * hs, rivetCol, rivetLight);
				obox(vc, pp, new Vector3f(at).add(new Vector3f(n).mul(0.17f * hs)), f[1], f[2], n, 0.15f * hs, 0.15f * hs, 0.04f * hs,
						glow > 0f ? GLOW : GOLD_LIT, rivetLight);
			}
		}
		// --- the leather collar round its base, a gold strap buckle on each side
		int ringN = 28;
		Vector3f[] ring = new Vector3f[ringN + 1];
		float collarTh = 0.80f * Mth.PI;
		for (int q = 0; q <= ringN; q++) {
			ring[q] = head(headC, hq, hs, eggLocal(collarTh, Mth.TWO_PI * q / ringN, 0.22f));
		}
		tube(vc, pp, ring, ring.length, 1.7f * hs, 0.5f * hs, headC, LEATHER, LEATHER_DARK, light);
		for (int side = 0; side < 2; side++) {
			float ph = side == 0 ? -2.4f : 0.6f;
			Vector3f at = head(headC, hq, hs, eggLocal(collarTh, ph, 0.55f));
			Vector3f n = hq.transform(eggNormal(eggLocal(collarTh, ph, 0f)));
			Vector3f[] f = frame(n);
			buckle(vc, pp, at, f[1], f[2], n, 1.0f * hs, 1.25f * hs, 0.22f * hs, light);
		}

		// --- the straps
		Strap[] list = straps(slim);
		Vector3f[] pts = new Vector3f[18];
		for (int i = 0; i < list.length; i++) {
			Strap st = list[i];
			Vector3f sLocal = eggLocal(st.th, st.ph, 0f);
			Vector3f start = head(headC, hq, hs, sLocal);
			Vector3f out = hq.transform(eggNormal(sLocal));
			float sway = (rw >= 0f ? 2.2f : 1f) * (st.part < 0 ? 1.6f : 0.5f);
			float ph = t * (rw >= 0f ? 0.35f : 0.08f) + i * 1.7f;
			Vector3f end, endN;
			if (st.part < 0) {
				end = new Vector3f(start).add(root(m.body, st.x, st.y, st.z).sub(root(m.body, 0f, 0f, 0f)));
				end.add(Mth.sin(ph) * 1.2f * sway, 0f, Mth.cos(ph * 0.8f) * 0.9f * sway);
				endN = new Vector3f(0f, -1f, 0f);
			} else {
				ModelPart part = st.part == 0 ? m.rightArm : st.part == 1 ? m.leftArm : m.body;
				end = root(part, st.x, st.y, st.z);
				endN = rootDir(part, st.nx, st.ny, st.nz);
			}
			Vector3f c1 = new Vector3f(start).add(new Vector3f(out).mul(3.5f)).add(Mth.sin(ph) * 0.6f * sway, Mth.cos(ph) * 0.4f * sway, 0f);
			Vector3f c2 = new Vector3f(end).add(new Vector3f(endN).mul(3.0f)).add(0f, Mth.sin(ph * 1.3f) * 0.3f * sway, 0f);
			int n = pts.length;
			int shown = Math.max(2, Math.round(n * Mth.clamp(appear * 1.15f, 0f, 1f)));
			for (int q = 0; q < n; q++) {
				pts[q] = bezier(start, c1, c2, end, q / (float) (n - 1));
			}
			Vector3f ref = st.part < 0 ? headC : bodyC;
			Vector3f[][] fr = tube(vc, pp, pts, shown, 1.0f, 0.32f, ref, STRAP, STRAP_EDGE, light);
			// punched strap holes along the top face
			for (int q = 3; q < shown - 3; q += 3) {
				Vector3f nn = fr[0][q], ss = fr[1][q], tt = fr[2][q];
				obox(vc, pp, new Vector3f(pts[q]).add(new Vector3f(nn).mul(0.17f)), tt, ss, nn, 0.12f, 0.12f, 0.03f, HOLE, light);
			}
			if (st.keeper && shown > 5) {
				buckle(vc, pp, pts[4], fr[1][4], fr[0][4], fr[2][4], 0.72f, 0.38f, 0.28f, light);
			}
			if (shown == n) {
				Vector3f arrive = new Vector3f(end).sub(pts[n - 2]);
				claw(vc, pp, end, endN, arrive, st.part < 0, light);
			}
		}
		pose.popPose();
	}

	private static Vector3f head(Vector3f c, Quaternionf q, float s, Vector3f local) {
		return q.transform(new Vector3f(local).mul(s)).add(c);
	}

	private static Vector3f bezier(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float t) {
		float u = 1f - t;
		float w0 = u * u * u, w1 = 3f * u * u * t, w2 = 3f * u * t * t, w3 = t * t * t;
		return new Vector3f(a.x * w0 + b.x * w1 + c.x * w2 + d.x * w3, a.y * w0 + b.y * w1 + c.y * w2 + d.y * w3,
				a.z * w0 + b.z * w1 + c.z * w2 + d.z * w3);
	}

	/** A three-pronged gold claw gripping a surface at {@code at} (normal {@code n}); loose straps end in an open claw. */
	private static void claw(VertexConsumer vc, PoseStack.Pose pp, Vector3f at, Vector3f n, Vector3f arrive, boolean loose, int light) {
		Vector3f nn = new Vector3f(n).normalize();
		Vector3f fwd = new Vector3f(arrive).sub(new Vector3f(nn).mul(arrive.dot(nn)));
		if (fwd.lengthSquared() < 1.0e-4f) {
			fwd = frame(nn)[1];
		}
		fwd.normalize();
		Vector3f side = new Vector3f(nn).cross(fwd).normalize();
		Vector3f base = new Vector3f(at).add(new Vector3f(nn).mul(0.28f));
		obox(vc, pp, base, fwd, side, nn, 0.55f, 0.55f, 0.26f, GOLD, light);
		obox(vc, pp, new Vector3f(base).add(new Vector3f(nn).mul(0.28f)), fwd, side, nn, 0.30f, 0.30f, 0.10f, GOLD_LIT, light);
		for (int k = -1; k <= 1; k++) {
			float a = k * 0.85f;
			Vector3f dir = new Vector3f(fwd).mul(Mth.cos(a)).add(new Vector3f(side).mul(Mth.sin(a))).normalize();
			if (loose) {
				dir.add(new Vector3f(nn).mul(-0.6f)).normalize(); // open, hooking downwards
			}
			Vector3f dSide = new Vector3f(nn).cross(dir).normalize();
			Vector3f dUp = new Vector3f(dir).cross(dSide).normalize();
			Vector3f mid = new Vector3f(at).add(new Vector3f(dir).mul(0.95f)).add(new Vector3f(nn).mul(0.14f));
			obox(vc, pp, mid, dir, dSide, dUp, 0.55f, 0.13f, 0.13f, GOLD, light);
			Vector3f tip = new Vector3f(at).add(new Vector3f(dir).mul(1.5f)).sub(new Vector3f(nn).mul(0.02f));
			obox(vc, pp, tip, dir, dSide, dUp, 0.16f, 0.15f, 0.20f, GOLD_DARK, light);
		}
	}

	/** A square gold buckle frame: centred at {@code c}, spanning {@code a} x {@code b}, bars {@code bar} thick, facing {@code n}. */
	private static void buckle(VertexConsumer vc, PoseStack.Pose pp, Vector3f c, Vector3f a, Vector3f b, Vector3f n, float ha, float hb, float bar,
			int light) {
		Vector3f an = new Vector3f(a).normalize(), bn = new Vector3f(b).normalize(), nn = new Vector3f(n).normalize();
		obox(vc, pp, new Vector3f(c).add(new Vector3f(bn).mul(hb)), an, bn, nn, ha + bar, bar * 0.5f, bar, GOLD, light);
		obox(vc, pp, new Vector3f(c).sub(new Vector3f(bn).mul(hb)), an, bn, nn, ha + bar, bar * 0.5f, bar, GOLD, light);
		obox(vc, pp, new Vector3f(c).add(new Vector3f(an).mul(ha)), an, bn, nn, bar * 0.5f, hb, bar, GOLD_DARK, light);
		obox(vc, pp, new Vector3f(c).sub(new Vector3f(an).mul(ha)), an, bn, nn, bar * 0.5f, hb, bar, GOLD_DARK, light);
		obox(vc, pp, new Vector3f(c).add(new Vector3f(nn).mul(bar * 0.6f)), an, bn, nn, bar * 0.35f, hb, bar * 0.4f, GOLD_LIT, light); // the prong
	}

	// ================================================================ first person: two straps down the forearm

	public static void renderArmStraps(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean slim, Player p, StandState s,
			float partial) {
		float appear = appear(p, s, partial);
		if (appear <= 0.01f) {
			return;
		}
		float t = p.tickCount + partial;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TurboDraw.WHITE));
		pose.pushPose();
		arm.translateAndRotate(pose);
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		PoseStack.Pose pp = pose.last();
		float x0 = slim ? -2f : -3f;
		Vector3f centre = new Vector3f((x0 + 1f) * 0.5f, 4f, 0f);
		float[][] ends = { { x0 - 0.05f, 4.6f, 0.4f, -1, 0, 0 }, { -0.6f, 5.8f, 2.05f, 0, 0, 1 }, { 0.2f, 3.4f, -2.05f, 0, 0, -1 } };
		Vector3f[] pts = new Vector3f[14];
		for (int i = 0; i < ends.length; i++) {
			float[] e = ends[i];
			Vector3f start = new Vector3f(x0 + 0.5f + i, -3.5f, 1.5f - i * 1.5f);
			Vector3f end = new Vector3f(e[0], e[1], e[2]);
			Vector3f n = new Vector3f(e[3], e[4], e[5]);
			float ph = t * 0.08f + i * 2.1f;
			Vector3f c1 = new Vector3f(start).add(n.x * 2.5f, 1.5f, n.z * 2.5f + Mth.sin(ph) * 0.4f);
			Vector3f c2 = new Vector3f(end).add(new Vector3f(n).mul(2.2f));
			int shown = Math.max(2, Math.round(pts.length * Mth.clamp(appear * 1.15f, 0f, 1f)));
			for (int q = 0; q < pts.length; q++) {
				pts[q] = bezier(start, c1, c2, end, q / (float) (pts.length - 1));
			}
			Vector3f[][] fr = tube(vc, pp, pts, shown, 1.0f, 0.32f, centre, STRAP, STRAP_EDGE, light);
			for (int q = 3; q < shown - 3; q += 3) {
				obox(vc, pp, new Vector3f(pts[q]).add(new Vector3f(fr[0][q]).mul(0.17f)), fr[2][q], fr[1][q], fr[0][q], 0.12f, 0.12f, 0.03f, HOLE, light);
			}
			if (shown == pts.length) {
				claw(vc, pp, end, n, new Vector3f(end).sub(pts[pts.length - 2]), false, light);
			}
		}
		pose.popPose();
	}

	// ================================================================ the watch

	/** Ringo's watch round the right wrist ({@code arm} = the right arm, posed). */
	public static void renderWatch(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean slim, Player p, StandState s,
			float partial) {
		float rw = rewind(p, s, partial);
		float glow = rw < 0f ? 0f : Mth.sin(rw * Mth.PI);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TurboDraw.WHITE));
		pose.pushPose();
		arm.translateAndRotate(pose);
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		PoseStack.Pose pp = pose.last();
		float x0 = slim ? -2f : -3f, x1 = 1f;
		float cx = (x0 + x1) * 0.5f;
		float g = 0.13f; // clear of the skin's sleeve layer
		float hx = (x1 - x0) * 0.5f + g, hz = 2f + g;
		float y = 8.5f, hy = 0.6f, th = 0.15f;
		// --- the bracelet: polished links on all four sides, darker joins at the corners
		int n = 4;
		for (int i = 0; i < n; i++) {
			float f = (i + 0.5f) / n * 2f - 1f;
			int col = i % 2 == 0 ? GOLD : GOLD_DARK;
			float lx = hx / n - 0.05f, lz = hz / n - 0.05f;
			box(vc, pp, cx + f * hx, y, -hz, lx, hy, th, col, light); // front
			box(vc, pp, cx + f * hx, y, hz, lx, hy, th, i % 2 == 0 ? GOLD_DARK : GOLD, light); // back
			box(vc, pp, x1 + g, y, f * hz, th, hy, lz, col, light); // inner
			box(vc, pp, x0 - g, y, f * hz, th, hy, lz, col, light); // outer (under the case)
			box(vc, pp, cx + f * hx, y, -hz - th, lx - 0.12f, 0.14f, 0.02f, GOLD_LIT, light);
			box(vc, pp, cx + f * hx, y, hz + th, lx - 0.12f, 0.14f, 0.02f, GOLD_LIT, light);
			box(vc, pp, x1 + g + th, y, f * hz, 0.02f, 0.14f, lz - 0.12f, GOLD_LIT, light);
		}
		for (int sx = 0; sx < 2; sx++) {
			for (int sz = 0; sz < 2; sz++) {
				box(vc, pp, sx == 0 ? x0 - g : x1 + g, y, sz == 0 ? -hz : hz, th + 0.02f, hy + 0.02f, th + 0.02f, GOLD_DARK, light);
			}
		}
		// --- the case on the back of the wrist (the outer -x face), dial facing out
		float R = 1.5f, depth = 0.34f;
		float xc = x0 - g - th - depth; // case centre (x)
		float back = xc + depth, front = xc - depth;
		int seg = 28;
		for (int j = 0; j < seg; j++) {
			float a0 = Mth.TWO_PI * j / seg, a1 = Mth.TWO_PI * (j + 1) / seg;
			Vector3f n0 = clockDir(0.5f * (a0 + a1));
			// the case side
			quad(vc, pp, dial(back, y, a0, R), dial(back, y, a1, R), dial(front, y, a1, R), dial(front, y, a0, R), n0, GOLD_DARK, light);
			// the bezel: a raised gold ring
			float bz = front - 0.14f;
			quad(vc, pp, dial(front, y, a0, R), dial(front, y, a1, R), dial(bz, y, a1, R - 0.08f), dial(bz, y, a0, R - 0.08f), n0, GOLD, light);
			quad(vc, pp, dial(bz, y, a0, R - 0.08f), dial(bz, y, a1, R - 0.08f), dial(bz, y, a1, 1.2f), dial(bz, y, a0, 1.2f),
					new Vector3f(-1f, 0f, 0f), j % 2 == 0 ? GOLD_LIT : GOLD, light);
			quad(vc, pp, dial(bz, y, a0, 1.2f), dial(bz, y, a1, 1.2f), dial(front + 0.02f, y, a1, 1.2f), dial(front + 0.02f, y, a0, 1.2f),
					new Vector3f(n0).negate(), GOLD_DARK, light);
			// the dial
			int dc = glow > 0f ? lerp(DIAL, DIAL_GLOW, glow) : DIAL;
			Vector3f c = new Vector3f(front + 0.02f, y, 0f);
			quad(vc, pp, c, c, dial(front + 0.02f, y, a1, 1.2f), dial(front + 0.02f, y, a0, 1.2f), new Vector3f(-1f, 0f, 0f), dc,
					glow > 0.05f ? LIGHT_FULL : light);
			// the case back against the bracelet
			Vector3f cb = new Vector3f(back, y, 0f);
			quad(vc, pp, cb, cb, dial(back, y, a1, R), dial(back, y, a0, R), new Vector3f(1f, 0f, 0f), GOLD_DARK, light);
		}
		float face = front + 0.02f;
		int dl = glow > 0.05f ? LIGHT_FULL : light;
		Vector3f out = new Vector3f(-1f, 0f, 0f);
		// hour marks (gold batons at 12 / 3 / 6 / 9) and minute dots
		for (int i = 0; i < 60; i++) {
			float a = Mth.TWO_PI * i / 60f;
			Vector3f r = clockDir(a), tg = clockDir(a + Mth.HALF_PI);
			if (i % 15 == 0) {
				obox(vc, pp, dial(face - 0.04f, y, a, 0.93f), r, tg, out, 0.20f, 0.09f, 0.04f, GOLD_DARK, dl);
			} else if (i % 5 == 0) {
				obox(vc, pp, dial(face - 0.03f, y, a, 0.96f), r, tg, out, 0.14f, 0.055f, 0.03f, INK, dl);
			} else {
				obox(vc, pp, dial(face - 0.02f, y, a, 1.08f), r, tg, out, 0.035f, 0.025f, 0.02f, INK, dl);
			}
		}
		// the hands: the world's time of day, the second hand ticking; a rewind turns them back
		long day = p.level().getDayTime() % 24000L;
		float hours = ((day + partial) / 1000f + 6f) % 12f;
		float minutes = (hours % 1f) * 60f;
		float hourA = hours / 12f * Mth.TWO_PI;
		float minA = minutes / 60f * Mth.TWO_PI;
		float secA = (p.level().getGameTime() / 20L % 60L) / 60f * Mth.TWO_PI;
		if (rw >= 0f) {
			float e = ease(rw);
			secA += (1f - e) * Mth.TWO_PI * 6f / 60f; // six seconds ahead, sweeping back to now
			minA -= e * Mth.TWO_PI; // one full turn backwards
		}
		hand(vc, pp, face, y, hourA, 0.62f, 0f, 0.11f, 0.06f, INK, dl);
		hand(vc, pp, face, y, minA, 0.98f, 0f, 0.075f, 0.10f, INK, dl);
		hand(vc, pp, face, y, secA, 1.06f, 0.30f, 0.03f, 0.14f, SECOND, dl);
		obox(vc, pp, new Vector3f(face - 0.18f, y, 0f), new Vector3f(0f, 1f, 0f), new Vector3f(0f, 0f, 1f), out, 0.11f, 0.11f, 0.04f, GOLD, dl);
		// a glint on the crystal
		Vector3f gl = dial(face - 0.2f, y, Mth.TWO_PI * 0.85f, 0.85f);
		obox(vc, pp, gl, clockDir(Mth.TWO_PI * 0.85f + Mth.HALF_PI), clockDir(Mth.TWO_PI * 0.85f), out, 0.26f, 0.035f, 0.01f, 0xFFFFFF, LIGHT_FULL);
		// the crown at three (towards the hand) and the lugs at twelve and six
		box(vc, pp, xc, y + R + 0.22f, 0f, 0.24f, 0.22f, 0.24f, GOLD, light);
		box(vc, pp, xc, y + R + 0.46f, 0f, 0.18f, 0.04f, 0.18f, GOLD_LIT, light);
		for (int sz = -1; sz <= 1; sz += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				box(vc, pp, xc + 0.1f, y + sy * 0.55f, sz * (R + 0.08f), 0.24f, 0.13f, 0.26f, GOLD, light);
			}
		}
		pose.popPose();
	}

	/** Clock angle {@code a} (0 = twelve, clockwise seen from outside the -x face): twelve is -z, three is +y (towards the hand). */
	private static Vector3f clockDir(float a) {
		return new Vector3f(0f, Mth.sin(a), -Mth.cos(a));
	}

	private static Vector3f dial(float x, float y, float a, float r) {
		return new Vector3f(x, y + Mth.sin(a) * r, -Mth.cos(a) * r);
	}

	private static void hand(VertexConsumer vc, PoseStack.Pose pp, float face, float y, float a, float len, float tail, float halfW, float lift,
			int rgb, int light) {
		Vector3f r = clockDir(a), tg = clockDir(a + Mth.HALF_PI);
		float mid = (len - tail) * 0.5f;
		Vector3f c = new Vector3f(face - lift, y, 0f).add(new Vector3f(r).mul(mid));
		obox(vc, pp, c, r, tg, new Vector3f(-1f, 0f, 0f), (len + tail) * 0.5f, halfW, 0.025f, rgb, light);
	}

	// ================================================================ geometry

	/** Two unit tangents completing {@code n} to a frame: {n, t1, t2}. */
	private static Vector3f[] frame(Vector3f n) {
		Vector3f ref = Math.abs(n.y) < 0.9f ? new Vector3f(0f, 1f, 0f) : new Vector3f(1f, 0f, 0f);
		Vector3f t1 = new Vector3f(ref).cross(n).normalize();
		Vector3f t2 = new Vector3f(n).cross(t1).normalize();
		return new Vector3f[] { n, t1, t2 };
	}

	/**
	 * A flat strap (rectangular section {@code w} x {@code h}) along {@code pts[0..count)}, its top face turned away from {@code ref}.
	 * Returns the per-point frames {normals, sides, tangents}.
	 */
	private static Vector3f[][] tube(VertexConsumer vc, PoseStack.Pose pp, Vector3f[] pts, int count, float w, float h, Vector3f ref, int top,
			int side, int light) {
		Vector3f[] nn = new Vector3f[count], ss = new Vector3f[count], tt = new Vector3f[count];
		Vector3f[][] c = new Vector3f[count][4];
		for (int i = 0; i < count; i++) {
			Vector3f t = new Vector3f(pts[Math.min(i + 1, count - 1)]).sub(pts[Math.max(i - 1, 0)]);
			if (t.lengthSquared() < 1.0e-6f) {
				t.set(0f, 1f, 0f);
			}
			t.normalize();
			Vector3f u = new Vector3f(pts[i]).sub(ref);
			u.sub(new Vector3f(t).mul(u.dot(t)));
			if (u.lengthSquared() < 1.0e-6f) {
				u = frame(t)[1];
			}
			u.normalize();
			if (i > 0 && u.dot(nn[i - 1]) < 0f) {
				u.negate();
			}
			Vector3f s = new Vector3f(t).cross(u).normalize();
			nn[i] = u;
			ss[i] = s;
			tt[i] = t;
			Vector3f sw = new Vector3f(s).mul(w * 0.5f), uh = new Vector3f(u).mul(h * 0.5f);
			c[i][0] = new Vector3f(pts[i]).add(sw).add(uh);
			c[i][1] = new Vector3f(pts[i]).sub(sw).add(uh);
			c[i][2] = new Vector3f(pts[i]).sub(sw).sub(uh);
			c[i][3] = new Vector3f(pts[i]).add(sw).sub(uh);
		}
		for (int i = 0; i < count - 1; i++) {
			Vector3f nAvg = new Vector3f(nn[i]).add(nn[i + 1]).normalize();
			Vector3f sAvg = new Vector3f(ss[i]).add(ss[i + 1]).normalize();
			quad(vc, pp, c[i][0], c[i][1], c[i + 1][1], c[i + 1][0], nAvg, top, light); // top
			quad(vc, pp, c[i][1], c[i][2], c[i + 1][2], c[i + 1][1], new Vector3f(sAvg).negate(), side, light);
			quad(vc, pp, c[i][2], c[i][3], c[i + 1][3], c[i + 1][2], new Vector3f(nAvg).negate(), side, light); // underside
			quad(vc, pp, c[i][3], c[i][0], c[i + 1][0], c[i + 1][3], sAvg, side, light);
		}
		if (count > 1) {
			quad(vc, pp, c[0][0], c[0][1], c[0][2], c[0][3], new Vector3f(tt[0]).negate(), side, light);
			quad(vc, pp, c[count - 1][0], c[count - 1][1], c[count - 1][2], c[count - 1][3], tt[count - 1], side, light);
		}
		return new Vector3f[][] { nn, ss, tt };
	}

	/** A box centred at {@code c} on the axes a / b / n (unit) with half extents ha / hb / hn. */
	private static void obox(VertexConsumer vc, PoseStack.Pose pp, Vector3f c, Vector3f a, Vector3f b, Vector3f n, float ha, float hb, float hn,
			int rgb, int light) {
		Vector3f[] v = new Vector3f[8];
		for (int i = 0; i < 8; i++) {
			float sa = (i & 1) == 0 ? -ha : ha, sb = (i & 2) == 0 ? -hb : hb, sn = (i & 4) == 0 ? -hn : hn;
			v[i] = new Vector3f(c).add(new Vector3f(a).mul(sa)).add(new Vector3f(b).mul(sb)).add(new Vector3f(n).mul(sn));
		}
		quad(vc, pp, v[4], v[5], v[7], v[6], n, rgb, light);
		quad(vc, pp, v[0], v[2], v[3], v[1], new Vector3f(n).negate(), rgb, light);
		quad(vc, pp, v[1], v[3], v[7], v[5], a, rgb, light);
		quad(vc, pp, v[0], v[4], v[6], v[2], new Vector3f(a).negate(), rgb, light);
		quad(vc, pp, v[2], v[6], v[7], v[3], b, rgb, light);
		quad(vc, pp, v[0], v[1], v[5], v[4], new Vector3f(b).negate(), rgb, light);
	}

	private static void box(VertexConsumer vc, PoseStack.Pose pp, float x, float y, float z, float hx, float hy, float hz, int rgb, int light) {
		obox(vc, pp, new Vector3f(x, y, z), new Vector3f(1f, 0f, 0f), new Vector3f(0f, 1f, 0f), new Vector3f(0f, 0f, 1f), hx, hy, hz, rgb, light);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pp, Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f n, int rgb, int light) {
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, bl = rgb & 0xFF;
		vert(vc, pp, a, n, r, g, bl, light, 0f, 0f);
		vert(vc, pp, b, n, r, g, bl, light, 1f, 0f);
		vert(vc, pp, c, n, r, g, bl, light, 1f, 1f);
		vert(vc, pp, d, n, r, g, bl, light, 0f, 1f);
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose pp, Vector3f v, Vector3f n, int r, int g, int b, int light, float u, float w) {
		vc.addVertex(pp, v.x, v.y, v.z).setColor(r, g, b, 255).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pp, n.x, n.y, n.z);
	}

	private static int lerp(int a, int b, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
		int g = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
		int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
		return (r << 16) | (g << 8) | bl;
	}
}
