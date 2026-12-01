package com.projecthero.mod.client.spin.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.17.7 revamp: the ULTIMATE Ball Breaker's figure, an ORIGINAL design (it replaces the earlier lime, studded model): the
 * <b>Gyre Colossus</b>, a translucent golden skeleton made only of spinning light.
 * <ul>
 *   <li>No legs: from the hips down it is a tapering vortex, three helix strands and rings winding round each other.</li>
 *   <li>A spine of counter-rotating diamond vertebrae, a ribcage of open golden arcs, a shoulder bar with gyroscope joints.</li>
 *   <li>The skull is a gyroscope -- three crossed rings, one spinning fast -- with two white-gold eye points and a V jaw.</li>
 *   <li>Behind the head turns a golden-spiral halo (the Golden Rectangle's spiral, the Spin's own sign).</li>
 *   <li>The right arm is the strike: wound back, then a downward haymaker ending in a drill-fist of three spinning rings round a bright core.</li>
 * </ul>
 * Model space: blocks, y up, +z toward the target, base of the vortex at y 0, about {@link #HEIGHT} tall; the fist lands {@link #REACH}
 * ahead at strike = 1. Everything is additive light ({@link RenderType#lightning()}), both windings, so it reads from any side.
 */
public final class BreakerConstruct {
	public static final float HEIGHT = 6.2f;
	/** How far ahead of the base (and how high) the fist lands at strike = 1. */
	public static final float REACH = 2.5f, FIST_Y = 1.4f;

	private static final float[] GOLD = { 1f, 0.74f, 0.22f };
	private static final float[] CORE = { 1f, 0.95f, 0.72f };
	private static final float PHI = 1.618034f;

	private BreakerConstruct() {
	}

	/**
	 * Draws the figure at the pose's origin. {@code alpha} fades it as a whole; {@code glow} (0..1+) brightens the core lines; {@code strike}
	 * 0..1 drives the right arm from wound back to the haymaker; {@code time} turns the rings; {@code perfect} burns it whiter.
	 */
	public static void render(PoseStack pose, MultiBufferSource buffers, float alpha, float glow, float strike, float time, boolean perfect) {
		VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		float a = alpha * (perfect ? 0.95f : 0.75f);
		float[] gold = perfect ? mix(GOLD, CORE, 0.35f) : GOLD;
		float bright = Mth.clamp(0.55f + glow * 0.45f, 0f, 1.4f);

		// ---- the vortex below the hips
		for (int strand = 0; strand < 3; strand++) {
			Vector3f prev = null;
			for (int i = 0; i <= 24; i++) {
				float f = i / 24f;
				float y = f * 2.3f;
				float r = 0.12f + f * 0.8f;
				float ang = time * 0.45f + strand * Mth.TWO_PI / 3f + f * 7f;
				Vector3f p = new Vector3f(Mth.cos(ang) * r, y, Mth.sin(ang) * r);
				if (prev != null) {
					beam(vc, m, prev, p, 0.035f + f * 0.03f, gold, a * (0.25f + 0.6f * f));
				}
				prev = p;
			}
		}
		for (int k = 0; k < 3; k++) {
			float y = 0.55f + k * 0.7f;
			ring(vc, m, new Vector3f(0, y, 0), X, Z, 0.3f + k * 0.28f, 0.03f, 24, time * (0.3f + 0.1f * k), Mth.TWO_PI * 0.7f, gold, a * 0.55f);
		}

		// ---- hips, spine and ribs
		ring(vc, m, new Vector3f(0, 2.4f, 0), X, Z, 0.72f, 0.05f, 28, 0f, Mth.TWO_PI, gold, a * 0.8f);
		beam(vc, m, new Vector3f(0, 2.4f, -0.05f), new Vector3f(0, 4.85f, -0.05f), 0.05f, CORE, a * bright * 0.8f);
		for (int k = 0; k < 8; k++) {
			float y = 2.55f + k * 0.29f;
			float spin = (k % 2 == 0 ? 1 : -1) * time * 0.12f;
			ring(vc, m, new Vector3f(0, y, -0.05f), X, Z, 0.17f, 0.035f, 4, spin, Mth.TWO_PI, gold, a * 0.9f);
		}
		for (int k = 0; k < 5; k++) {
			float y = 4.35f - k * 0.26f;
			float r = 0.62f + (k < 3 ? k * 0.06f : (4 - k) * 0.08f);
			rib(vc, m, y, r, true, gold, a * 0.75f);
			rib(vc, m, y, r, false, gold, a * 0.75f);
		}

		// ---- shoulders, neck, skull
		Vector3f shL = new Vector3f(1.0f, 4.75f, 0f), shR = new Vector3f(-1.0f, 4.75f, 0f);
		beam(vc, m, shL, shR, 0.06f, gold, a * 0.9f);
		gyro(vc, m, shL, 0.17f, time * 0.3f, gold, a * 0.8f);
		gyro(vc, m, shR, 0.17f, -time * 0.3f, gold, a * 0.8f);
		beam(vc, m, new Vector3f(0, 4.75f, -0.05f), new Vector3f(0, 5.0f, 0f), 0.045f, gold, a);
		Vector3f skull = new Vector3f(0, 5.38f, 0.05f);
		ring(vc, m, skull, X, Z, 0.42f, 0.035f, 28, time * 0.5f, Mth.TWO_PI, gold, a); // the fast ring
		ring(vc, m, skull, X, Y, 0.40f, 0.03f, 28, time * 0.05f, Mth.TWO_PI, gold, a * 0.85f);
		ring(vc, m, skull, Z, Y, 0.38f, 0.03f, 28, -time * 0.07f, Mth.TWO_PI, gold, a * 0.85f);
		float eye = 0.08f + 0.02f * Mth.sin(time * 0.6f);
		star(vc, m, new Vector3f(0.15f, 5.42f, 0.36f), eye, CORE, Math.min(1f, a * 1.3f * bright));
		star(vc, m, new Vector3f(-0.15f, 5.42f, 0.36f), eye, CORE, Math.min(1f, a * 1.3f * bright));
		Vector3f chin = new Vector3f(0, 4.98f, 0.38f);
		beam(vc, m, new Vector3f(0.3f, 5.15f, 0.12f), chin, 0.035f, gold, a);
		beam(vc, m, new Vector3f(-0.3f, 5.15f, 0.12f), chin, 0.035f, gold, a);
		halo(vc, m, new Vector3f(0, 5.0f, -0.55f), time, gold, a * 0.6f);

		// ---- the guard arm (left), raised
		Vector3f elL = new Vector3f(1.38f, 3.95f, 0.35f), haL = new Vector3f(1.05f, 3.75f, 0.95f);
		beam(vc, m, shL, elL, 0.05f, gold, a * 0.9f);
		forearm(vc, m, elL, haL, gold, a * 0.9f);
		gyro(vc, m, elL, 0.12f, time * 0.4f, gold, a * 0.7f);
		ring(vc, m, haL, X, Y, 0.18f, 0.04f, 16, time * 0.6f, Mth.TWO_PI, gold, a);

		// ---- the striking arm (right): wound back, then the downward haymaker
		float s = ease(strike);
		Vector3f elR = lerp(new Vector3f(-1.45f, 4.35f, -0.65f), new Vector3f(-0.95f, 3.55f, 1.25f), s);
		Vector3f fist = lerp(new Vector3f(-1.25f, 4.65f, -0.35f), new Vector3f(-0.15f, FIST_Y, REACH), s);
		beam(vc, m, shR, elR, 0.06f, gold, a * 0.95f);
		forearm(vc, m, elR, fist, gold, a * 0.95f);
		gyro(vc, m, elR, 0.14f, -time * 0.4f, gold, a * 0.8f);
		Vector3f dir = new Vector3f(fist).sub(elR).normalize();
		Vector3f u = perp(dir), w = new Vector3f(dir).cross(u).normalize();
		for (int k = 0; k < 3; k++) { // the drill-fist
			Vector3f c = new Vector3f(fist).add(new Vector3f(dir).mul(-0.15f + k * 0.18f));
			ring(vc, m, c, u, w, 0.42f - k * 0.1f, 0.05f, 20, time * (0.9f + 0.3f * k), Mth.TWO_PI, gold, a);
		}
		star(vc, m, fist, 0.22f + 0.25f * s * (1f - s) * 4f * 0.5f, CORE, Math.min(1f, a * bright * (1f + glow)));
	}

	// ---------------------------------------------------------------- the pieces

	private static final Vector3f X = new Vector3f(1, 0, 0), Y = new Vector3f(0, 1, 0), Z = new Vector3f(0, 0, 1);

	/** One rib: an open arc round from the spine to the front on one side, slanting down as it goes. */
	private static void rib(VertexConsumer vc, Matrix4f m, float y, float r, boolean left, float[] col, float a) {
		int seg = 10;
		Vector3f prev = null;
		for (int i = 0; i <= seg; i++) {
			float f = i / (float) seg;
			float th = Mth.lerp(f, -1.3f, 1.2f); // from just behind the side to short of the sternum
			float x = Mth.cos(th) * r * (left ? 1 : -1);
			float z = Mth.sin(th) * r * 0.75f + 0.05f;
			Vector3f p = new Vector3f(x, y - 0.18f * f, z);
			if (prev != null) {
				beam(vc, m, prev, p, 0.03f, col, a * (0.6f + 0.4f * (1f - f)));
			}
			prev = p;
		}
	}

	/** Two parallel bones (the forearm's pair). */
	private static void forearm(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, float[] col, float al) {
		Vector3f d = new Vector3f(b).sub(a).normalize();
		Vector3f off = perp(d).mul(0.06f);
		beam(vc, m, new Vector3f(a).add(off), new Vector3f(b).add(off), 0.035f, col, al);
		beam(vc, m, new Vector3f(a).sub(off), new Vector3f(b).sub(off), 0.035f, col, al);
	}

	/** A small gyroscope joint: two crossed rings, turning. */
	private static void gyro(VertexConsumer vc, Matrix4f m, Vector3f c, float r, float spin, float[] col, float a) {
		ring(vc, m, c, X, Y, r, 0.025f, 14, spin, Mth.TWO_PI, col, a);
		ring(vc, m, c, Z, Y, r, 0.025f, 14, -spin, Mth.TWO_PI, col, a);
	}

	/** The golden-spiral halo behind the head (a logarithmic spiral growing by phi each quarter turn), turning slowly. */
	private static void halo(VertexConsumer vc, Matrix4f m, Vector3f c, float time, float[] col, float a) {
		Vector3f prev = null;
		float turn = time * 0.04f;
		int n = 64;
		for (int i = 0; i <= n; i++) {
			float th = i / (float) n * 4f * Mth.PI;
			float r = 0.05f * (float) Math.pow(PHI, th / (Mth.PI / 2f));
			Vector3f p = new Vector3f(c.x + Mth.cos(th + turn) * r, c.y + Mth.sin(th + turn) * r, c.z);
			if (prev != null) {
				beam(vc, m, prev, p, 0.025f + 0.03f * i / n, col, a * (0.3f + 0.7f * i / n));
			}
			prev = p;
		}
	}

	/** A ring (or an arc of {@code sweep}) round {@code c} in the plane of {@code u}, {@code v}: a flat band plus an edge band. */
	private static void ring(VertexConsumer vc, Matrix4f m, Vector3f c, Vector3f u, Vector3f v, float r, float w, int seg, float start, float sweep,
			float[] col, float a) {
		Vector3f n = new Vector3f(u).cross(v).normalize();
		for (int i = 0; i < seg; i++) {
			float a0 = start + sweep * i / seg, a1 = start + sweep * (i + 1) / seg;
			Vector3f d0 = new Vector3f(u).mul(Mth.cos(a0)).add(new Vector3f(v).mul(Mth.sin(a0)));
			Vector3f d1 = new Vector3f(u).mul(Mth.cos(a1)).add(new Vector3f(v).mul(Mth.sin(a1)));
			Vector3f p0 = new Vector3f(c).add(new Vector3f(d0).mul(r)), p1 = new Vector3f(c).add(new Vector3f(d1).mul(r));
			quad(vc, m, new Vector3f(p0).add(new Vector3f(d0).mul(-w)), new Vector3f(p0).add(new Vector3f(d0).mul(w)),
					new Vector3f(p1).add(new Vector3f(d1).mul(w)), new Vector3f(p1).add(new Vector3f(d1).mul(-w)), col, a);
			quad(vc, m, new Vector3f(p0).add(new Vector3f(n).mul(-w)), new Vector3f(p0).add(new Vector3f(n).mul(w)),
					new Vector3f(p1).add(new Vector3f(n).mul(w)), new Vector3f(p1).add(new Vector3f(n).mul(-w)), col, a * 0.7f);
		}
	}

	/** A bone of light from {@code a} to {@code b}: two crossed quads. */
	private static void beam(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, float w, float[] col, float al) {
		Vector3f d = new Vector3f(b).sub(a);
		if (d.lengthSquared() < 1.0e-6f) {
			return;
		}
		d.normalize();
		Vector3f u = perp(d).mul(w), v = new Vector3f(d).cross(perp(d)).normalize().mul(w);
		quad(vc, m, new Vector3f(a).sub(u), new Vector3f(a).add(u), new Vector3f(b).add(u), new Vector3f(b).sub(u), col, al);
		quad(vc, m, new Vector3f(a).sub(v), new Vector3f(a).add(v), new Vector3f(b).add(v), new Vector3f(b).sub(v), col, al);
	}

	/** A bright point: three crossed squares. */
	private static void star(VertexConsumer vc, Matrix4f m, Vector3f c, float s, float[] col, float a) {
		Vector3f[][] axes = { { X, Y }, { X, Z }, { Y, Z } };
		for (Vector3f[] ax : axes) {
			Vector3f u = new Vector3f(ax[0]).mul(s), v = new Vector3f(ax[1]).mul(s);
			quad(vc, m, new Vector3f(c).sub(u).sub(v), new Vector3f(c).add(u).sub(v), new Vector3f(c).add(u).add(v), new Vector3f(c).sub(u).add(v),
					col, a);
		}
	}

	private static void quad(VertexConsumer vc, Matrix4f m, Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4, float[] col, float a) {
		float al = Mth.clamp(a, 0f, 1f);
		Vector3f[] ps = { p1, p2, p3, p4, p4, p3, p2, p1 };
		for (Vector3f p : ps) {
			vc.addVertex(m, p.x, p.y, p.z).setColor(col[0], col[1], col[2], al);
		}
	}

	/** Any unit vector at right angles to {@code d}. */
	private static Vector3f perp(Vector3f d) {
		Vector3f ref = Math.abs(d.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
		return new Vector3f(d).cross(ref).normalize();
	}

	private static Vector3f lerp(Vector3f a, Vector3f b, float t) {
		return new Vector3f(a).lerp(b, t);
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return 1f - (1f - t) * (1f - t) * (1f - t);
	}

	private static float[] mix(float[] a, float[] b, float t) {
		return new float[] { Mth.lerp(t, a[0], b[0]), Mth.lerp(t, a[1], b[1]), Mth.lerp(t, a[2], b[2]) };
	}
}
