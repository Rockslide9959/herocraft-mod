package com.projecthero.mod.client.saiyan.kit;

import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.G;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.S;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.b;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.g;
import static com.projecthero.mod.client.saiyan.kit.SaiyanKitDraw.r;

import java.util.function.DoubleFunction;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.2: a long eastern dragon flying along a path -- Super Saiyan 3's golden Dragon Fist and Mastered Ultra Instinct's Silver
 * Dragon Flash. A solid, hand-shaded body (banded scales, a pale belly, a red fin down the spine), clawed legs, and a head with an
 * open jaw, fangs, horns, a mane and trailing whiskers, inside a soft glow.
 */
final class SaiyanDragon {
	/** Back, flank, belly, fin, mane, eye. */
	record Palette(int back, int flank, int belly, int fin, int mane, int eye, int glow) {
	}

	static final Palette GOLD = new Palette(0xD98A12, 0xFFC02E, 0xFFF0B0, 0xE8481E, 0xFF7A1E, 0xFF1E10, 0xFFB428);
	static final Palette SILVER = new Palette(0x8FA0BC, 0xD2DCEC, 0xFFFFFF, 0x9DB8E8, 0xF2F6FF, 0x58B4FF, 0xC8DCFF);

	private static final int SIDES = 10;

	private SaiyanDragon() {
	}

	private static Vector3f v(Vec3 a) {
		return new Vector3f((float) a.x, (float) a.y, (float) a.z);
	}

	/** Forward, up and right at a point of the path. */
	private static Vector3f[] frame(DoubleFunction<Vec3> path, double s) {
		Vector3f fwd = v(path.apply(s + 0.05).subtract(path.apply(s - 0.05)));
		if (fwd.lengthSquared() < 1.0e-9f) {
			fwd.set(0, 0, 1);
		}
		fwd.normalize();
		Vector3f right = new Vector3f(fwd).cross(Math.abs(fwd.y) > 0.97f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
		return new Vector3f[] { fwd, new Vector3f(right).cross(fwd).normalize(), right };
	}

	/**
	 * @param path   world position at a distance along the flight, in blocks
	 * @param head   where the head is along it
	 * @param length how much body follows (what is still behind distance 0 hasn't come out yet)
	 * @param size   the body's half-width
	 * @param fade   1 = solid; as it drops the body thins and only the glow is left
	 */
	static void draw(PoseStack pose, Vec3 cam, DoubleFunction<Vec3> path, double head, double length, float size, Palette c, float fade, float t) {
		float body = Mth.clamp(fade, 0f, 1f);
		if (body <= 0.01f) {
			return;
		}
		Vec3 at = path.apply(head);
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		double tail = Math.max(0.0, head - length);
		int segs = Mth.clamp((int) ((head - tail) * 5), 4, 90);
		Vector3f[][] rings = new Vector3f[segs + 1][];
		Vector3f[][] frames = new Vector3f[segs + 1][];
		Vector3f[] mid = new Vector3f[segs + 1];
		float[] rad = new float[segs + 1];
		for (int i = 0; i <= segs; i++) {
			double s = Mth.lerp(i / (double) segs, head - size * 0.5, tail);
			float back = (float) ((head - s) / length);
			rad[i] = size * thick(back) * body;
			frames[i] = frame(path, s);
			Vec3 centre = path.apply(s);
			rad[i] = Math.min(rad[i], 0.5f * (float) centre.distanceTo(cam)); // slim by the camera: first person never looks out from inside it
			mid[i] = v(centre.subtract(at));
			rings[i] = new Vector3f[SIDES];
			for (int k = 0; k < SIDES; k++) {
				float a = Mth.TWO_PI * k / SIDES;
				rings[i][k] = new Vector3f(mid[i]).add(new Vector3f(frames[i][1]).mul(Mth.cos(a) * rad[i])).add(new Vector3f(frames[i][2]).mul(Mth.sin(a) * rad[i]));
			}
		}
		VertexConsumer solid = S();
		for (int i = 0; i < segs; i++) {
			float band = i % 2 == 0 ? 1f : 0.86f;
			for (int k = 0; k < SIDES; k++) {
				int n = (k + 1) % SIDES;
				float down = -Mth.cos(Mth.TWO_PI * (k + 0.5f) / SIDES); // -1 the back, 1 the belly
				int rgb = down > 0.55f ? c.belly() : down > -0.4f ? c.flank() : c.back();
				face(solid, m, rings[i][k], rings[i][n], rings[i + 1][n], rings[i + 1][k], rgb, down > 0.55f ? (band + 1f) / 2f : band);
			}
			if (i % 2 == 0 && i + 1 < segs && rad[i] > size * 0.08f) {
				// the fin: one blade every other band, leaning back
				Vector3f up = frames[i][1];
				Vector3f base = new Vector3f(mid[i]).add(new Vector3f(up).mul(rad[i] * 0.9f));
				Vector3f base2 = new Vector3f(mid[i + 1]).add(new Vector3f(up).mul(rad[i + 1] * 0.9f));
				Vector3f tip = new Vector3f(base2).add(new Vector3f(up).mul(rad[i] * 0.85f)).sub(new Vector3f(frames[i][0]).mul(rad[i] * 0.5f));
				face(solid, m, base, base2, tip, tip, c.fin(), 1f);
			}
		}
		for (float back : new float[] { 0.2f, 0.58f }) {
			int i = Math.round((float) (back * length / Math.max(0.1, head - tail)) * segs);
			if (i < segs) {
				legs(solid, m, mid[i], frames[i], rad[i], c, t + back * 9f);
			}
		}
		head(solid, m, new Vector3f(), frame(path, head), size * 1.25f * body, c, t);
		VertexConsumer glow = G();
		for (int i = 0; i < segs; i++) {
			for (int k = 0; k < SIDES; k++) {
				int n = (k + 1) % SIDES;
				SaiyanKitDraw.quad(glow, m, swell(mid[i], rings[i][k]), swell(mid[i], rings[i][n]), swell(mid[i + 1], rings[i + 1][n]), swell(mid[i + 1], rings[i + 1][k]),
						r(c.glow()), g(c.glow()), b(c.glow()), 0.1f * fade);
			}
		}
		pose.popPose();
		SaiyanKitDraw.glow(pose, cam, at.subtract(path.apply(head + 0.1).subtract(at).normalize().scale(size)), size * 3.4f, c.glow(), 0.22f * fade);
	}

	/** The body's half-width along it: a slim neck, a full chest, a long taper to the tail. */
	private static float thick(float back) {
		float neck = Mth.lerp(Mth.clamp(back / 0.16f, 0f, 1f), 0.62f, 1f);
		return back > 1f ? 0f : neck * (float) Math.pow(Math.max(0f, 1f - Math.max(0f, back - 0.25f) / 0.75f), 0.75);
	}

	private static Vector3f swell(Vector3f mid, Vector3f p) {
		return new Vector3f(p).sub(mid).mul(1.75f).add(mid);
	}

	private static void face(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b0, Vector3f c, Vector3f d, int rgb, float shade) {
		SaiyanKitDraw.quad(vc, m, a, b0, c, d, r(rgb) * shade, g(rgb) * shade, b(rgb) * shade, 1f);
	}

	/** A four-sided spike from {@code base} to {@code tip}. */
	private static void spike(VertexConsumer vc, Matrix4f m, Vector3f base, Vector3f tip, float w, int rgb) {
		Vector3f d = new Vector3f(tip).sub(base);
		if (d.lengthSquared() < 1.0e-8f) {
			return;
		}
		Vector3f u = SaiyanKitDraw.perp(new Vector3f(d).normalize()).mul(w);
		Vector3f n = new Vector3f(d).normalize().cross(u, new Vector3f());
		Vector3f[] c = { new Vector3f(base).add(u), new Vector3f(base).add(n), new Vector3f(base).sub(u), new Vector3f(base).sub(n) };
		for (int i = 0; i < 4; i++) {
			face(vc, m, c[i], c[(i + 1) % 4], tip, tip, rgb, 1f - 0.12f * (i % 2));
		}
	}

	private static Vector3f local(Vector3f o, Vector3f[] f, float s, float x, float y, float z) {
		return new Vector3f(o).add(new Vector3f(f[2]).mul(x * s)).add(new Vector3f(f[1]).mul(y * s)).add(new Vector3f(f[0]).mul(z * s));
	}

	private static void legs(VertexConsumer vc, Matrix4f m, Vector3f o, Vector3f[] f, float s, Palette c, float t) {
		for (int side = -1; side <= 1; side += 2) {
			float swing = 0.35f * Mth.sin(t * 0.6f + side);
			Vector3f knee = local(o, f, s, side * 1.5f, -0.9f, -0.6f + swing);
			spike(vc, m, local(o, f, s, side * 0.6f, -0.4f, 0), knee, 0.34f * s, c.flank());
			Vector3f paw = local(o, f, s, side * 1.7f, -1.5f, 0.35f + swing);
			spike(vc, m, paw, knee, 0.22f * s, c.back());
			for (int claw = -1; claw <= 1; claw++) {
				spike(vc, m, paw, local(o, f, s, side * 1.7f + claw * 0.4f, -1.75f, 1.0f + swing), 0.1f * s, c.belly());
			}
		}
	}

	/** A box between two cross-sections: {@code {z, half-width, y low, y high}} each. */
	private static void block(VertexConsumer vc, Matrix4f m, Vector3f o, Vector3f[] f, float s, float[] p, float[] q, int top, int side, int under) {
		Vector3f[] a = { local(o, f, s, -p[1], p[2], p[0]), local(o, f, s, p[1], p[2], p[0]), local(o, f, s, p[1] * 0.8f, p[3], p[0]), local(o, f, s, -p[1] * 0.8f, p[3], p[0]) };
		Vector3f[] z = { local(o, f, s, -q[1], q[2], q[0]), local(o, f, s, q[1], q[2], q[0]), local(o, f, s, q[1] * 0.8f, q[3], q[0]), local(o, f, s, -q[1] * 0.8f, q[3], q[0]) };
		face(vc, m, a[3], a[2], z[2], z[3], top, 1f);
		face(vc, m, a[0], a[1], z[1], z[0], under, 0.8f);
		face(vc, m, a[1], a[2], z[2], z[1], side, 0.95f);
		face(vc, m, a[0], a[3], z[3], z[0], side, 0.95f);
		face(vc, m, z[0], z[1], z[2], z[3], side, 0.9f);
		face(vc, m, a[0], a[1], a[2], a[3], side, 0.7f);
	}

	private static void head(VertexConsumer vc, Matrix4f m, Vector3f o, Vector3f[] f, float s, Palette c, float t) {
		float gape = 0.16f + 0.05f * Mth.sin(t * 0.9f);
		block(vc, m, o, f, s, new float[] { -0.75f, 0.5f, -0.42f, 0.42f }, new float[] { 0.35f, 0.56f, -0.2f, 0.5f }, c.back(), c.flank(), c.belly()); // the skull
		block(vc, m, o, f, s, new float[] { 0.35f, 0.5f, -0.1f, 0.4f }, new float[] { 1.45f, 0.3f, 0f, 0.26f }, c.back(), c.flank(), 0xB02818); // the snout
		block(vc, m, o, f, s, new float[] { 1.2f, 0.34f, 0.1f, 0.4f }, new float[] { 1.55f, 0.3f, 0.04f, 0.3f }, c.flank(), c.flank(), c.flank()); // the nose
		block(vc, m, o, f, s, new float[] { -0.2f, 0.46f, -0.52f, -0.26f }, new float[] { 1.2f, 0.24f, -0.62f - gape, -0.44f - gape }, 0xB02818, c.flank(), c.belly()); // the jaw
		for (int side = -1; side <= 1; side += 2) {
			// brow, eye, horns, fangs, whiskers
			spike(vc, m, local(o, f, s, side * 0.36f, 0.48f, 0.62f), local(o, f, s, side * 0.62f, 0.82f, -0.15f), 0.13f * s, c.fin());
			spike(vc, m, local(o, f, s, side * 0.44f, 0.3f, 0.3f), local(o, f, s, side * 0.5f, 0.34f, 0.62f), 0.13f * s, c.eye());
			Vector3f fork = local(o, f, s, side * 0.62f, 1.1f, -1.1f);
			spike(vc, m, local(o, f, s, side * 0.3f, 0.4f, -0.1f), fork, 0.15f * s, c.belly());
			spike(vc, m, local(o, f, s, side * 0.46f, 0.78f, -0.62f), local(o, f, s, side * 0.95f, 1.35f, -0.9f), 0.09f * s, c.belly());
			spike(vc, m, local(o, f, s, side * 0.26f, 0.04f, 1.3f), local(o, f, s, side * 0.28f, -0.36f, 1.34f), 0.07f * s, 0xFFFFFF);
			spike(vc, m, local(o, f, s, side * 0.36f, 0f, 0.8f), local(o, f, s, side * 0.38f, -0.24f, 0.82f), 0.06f * s, 0xFFFFFF);
			spike(vc, m, local(o, f, s, side * 0.2f, -0.46f - gape, 1.05f), local(o, f, s, side * 0.22f, -0.14f - gape, 1.1f), 0.06f * s, 0xFFFFFF);
			Vector3f prev = local(o, f, s, side * 0.3f, 0.16f, 1.45f);
			for (int i = 1; i <= 7; i++) {
				float k = i / 7f;
				Vector3f next = local(o, f, s, side * (0.3f + 1.1f * Mth.sin(k * 2.2f)), 0.16f + 0.3f * Mth.sin(t * 0.7f + k * 4f) * k, 1.45f - 2.9f * k);
				strand(vc, m, prev, next, 0.05f * s * (1.1f - k), c.mane());
				prev = next;
			}
		}
		for (int i = 0; i < 11; i++) {
			// the mane, flaring back off the neck
			float a = Mth.TWO_PI * i / 11f, w = 0.12f * Mth.sin(t * 0.8f + i * 1.7f);
			float x = Mth.sin(a), y = Mth.cos(a);
			spike(vc, m, local(o, f, s, x * 0.42f, y * 0.42f, -0.5f), local(o, f, s, x * (1.0f + w), y * (1.0f + w) + 0.1f, -1.6f - 0.3f * y), 0.2f * s, c.mane());
		}
		spike(vc, m, local(o, f, s, 0, -0.6f - gape, 0.9f), local(o, f, s, 0, -1.15f - gape, 0.5f), 0.12f * s, c.mane()); // the beard
	}

	private static void strand(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f z, float w, int rgb) {
		Vector3f d = new Vector3f(z).sub(a);
		if (d.lengthSquared() < 1.0e-8f) {
			return;
		}
		Vector3f dir = new Vector3f(d).normalize();
		Vector3f u = SaiyanKitDraw.perp(dir);
		SaiyanKitDraw.tube(vc, new Matrix4f(m).translate(a), dir, u, new Vector3f(dir).cross(u), d.length(), w, 4, r(rgb), g(rgb), b(rgb), 1f);
	}
}
