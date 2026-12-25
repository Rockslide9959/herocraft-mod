package com.projecthero.mod.client.ironman.hulkbuster1;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.HulkbusterParts;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11 (user: "dont show the players arm, make sure that this is the case for every armour piece"): what a lost arm or leg leaves on the
 * Hulkbuster I -- a closed metal socket (backing plate, bolted steel ring, a sheared drive shaft, three torn cables, a fault light), never the
 * pilot. Under a lost leg the socket is a small jet that holds the suit up. {@link #plug} is the other half, on the limb itself.
 *
 * <p>Everything is drawn in a joint's own space: model pixels, +Y straight out of the socket.
 */
public final class HulkbusterSocket {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_1_build.png");
	/** Atlas spots (texels): machinery, bare steel, gold, the pod's lamps. */
	private static final int[] DARK = { 0, 192, 60 }, STEEL = { 64, 192, 60 }, GOLD = { 200, 86, 2 }, LAMP = { 413, 8, 3 };
	private static final float PX = 1f / 16f;
	/** Out of the chest's side (px from the middle) and out of its underside (px from the ground). */
	private static final float SIDE = 6.6f, SHOULDER_Y = 31.6f, UNDER = 17.4f, HIP_X = 3.35f;
	/** How far (degrees) he leans onto the leg he still has. */
	private static final float LEAN = 6f;

	private HulkbusterSocket() {
	}

	/** Every socket showing on a body whose chest bone is drawn with {@code chest}. {@code jet} 0..1 = the hip jet's thrust. */
	public static void sockets(Matrix4f chest, int missing, MultiBufferSource buffers, int light, float time, float jet) {
		if ((missing & (1 << HulkbusterParts.RARM | 1 << HulkbusterParts.LARM | 1 << HulkbusterParts.RLEG | 1 << HulkbusterParts.LLEG)) == 0) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS));
		for (int part : new int[] { HulkbusterParts.RARM, HulkbusterParts.LARM, HulkbusterParts.RLEG, HulkbusterParts.LLEG }) {
			if ((missing & 1 << part) != 0) {
				socket(joint(chest, part), vc, light, time + part * 17f, leg(part), jet);
			}
		}
		if (jet <= 0.01f) {
			return;
		}
		VertexConsumer fire = buffers.getBuffer(RenderType.lightning());
		for (int part : new int[] { HulkbusterParts.RLEG, HulkbusterParts.LLEG }) {
			if ((missing & 1 << part) != 0) {
				flame(joint(chest, part), fire, time + part * 5f, jet);
			}
		}
	}

	private static boolean leg(int part) {
		return part == HulkbusterParts.RLEG || part == HulkbusterParts.LLEG;
	}

	private static boolean right(int part) {
		return part == HulkbusterParts.RARM || part == HulkbusterParts.RLEG;
	}

	/** The joint's space on the body: GeckoLib mirrors the model's x, so the right side is +x. */
	private static Matrix4f joint(Matrix4f body, int part) {
		float s = right(part) ? 1f : -1f;
		Matrix4f m = new Matrix4f(body);
		if (leg(part)) {
			m.translate(s * HIP_X * PX, UNDER * PX, 0f).rotateX(Mth.PI);
		} else {
			m.translate(s * SIDE * PX, SHOULDER_Y * PX, 0f).rotateZ(-s * Mth.HALF_PI);
		}
		return m.scale(PX);
	}

	/** One closed socket. */
	public static void socket(Matrix4f joint, VertexConsumer vc, int light, float time, boolean hip, float jet) {
		float r = hip ? 2.95f : 3.1f;
		box(vc, joint, -r, 0f, -r, r, 0.45f, r, DARK, 0.9f, light);
		for (int k = 0; k < 8; k++) {
			Matrix4f m = new Matrix4f(joint).rotateY(k * Mth.PI / 4f);
			float w = r * 0.415f;
			box(vc, m, r - 0.95f, 0.45f, -w, r, 1.45f, w, STEEL, k % 2 == 0 ? 0.82f : 0.7f, light);
			box(vc, m, r - 1.35f, 0.45f, -w * 0.62f, r - 0.95f, 0.95f, w * 0.62f, STEEL, 0.38f, light);
			box(vc, m, r - 0.72f, 1.45f, -0.26f, r - 0.2f, 1.75f, 0.26f, STEEL, 1.35f, light);
		}
		if (hip) {
			for (int k = 0; k < 4; k++) { // the emergency jet's bell
				Matrix4f m = new Matrix4f(joint).rotateY(k * Mth.HALF_PI + 0.4f);
				box(vc, m, 0.95f, 0.45f, -1.3f, 1.3f, 2.2f, 1.3f, STEEL, 0.55f, light);
			}
			box(vc, joint, -0.8f, 0.45f, -0.8f, 0.8f, 0.75f, 0.8f, LAMP, 0.35f + 0.65f * jet, LightTexture.FULL_BRIGHT);
		} else {
			Matrix4f m = new Matrix4f(joint).rotateY(0.4f); // the sheared shaft
			box(vc, m, -1.05f, 0.45f, -1.05f, 1.05f, 0.9f, 1.05f, STEEL, 0.5f, light);
			box(vc, m, -0.65f, 0.9f, -0.65f, 0.65f, 1.7f, 0.65f, STEEL, 0.95f, light);
			box(vc, m, -0.65f, 1.7f, -0.65f, 0.1f, 2.15f, 0.3f, STEEL, 0.75f, light);
		}
		Vector3f down = new Matrix4f(joint).invert().transformDirection(new Vector3f(0f, -1f, 0f)).normalize();
		cable(vc, joint, light, time, 0.6f, r - 1.5f, 5, down, STEEL, 0.28f);
		cable(vc, joint, light, time + 9f, 2.9f, r - 1.4f, 4, down, GOLD, 0.45f);
		cable(vc, joint, light, time + 21f, 4.7f, r - 1.5f, 3, down, STEEL, 0.36f);
		// the fault light: two slow blinks, then a rest
		float beat = Mth.positiveModulo(time, 34f);
		boolean lit = beat < 5f || beat > 9f && beat < 14f;
		Matrix4f lamp = new Matrix4f(joint).rotateY(Mth.PI / 8f);
		box(vc, lamp, r - 0.62f, 1.45f, -0.4f, r - 0.1f, 1.62f, 0.4f, LAMP, lit ? 1f : 0.22f, lit ? LightTexture.FULL_BRIGHT : light);
	}

	/** The limb's own end: a steel collar with four clamps and the hole the shaft goes in. */
	public static void plug(Matrix4f body, int part, MultiBufferSource buffers, int light) {
		float s = right(part) ? 1f : -1f;
		Matrix4f m = new Matrix4f(body);
		if (leg(part)) {
			m.translate(s * HIP_X * PX, 18.3f * PX, 0f);
		} else {
			m.translate(s * 5.4f * PX, SHOULDER_Y * PX, 0f).rotateZ(s * Mth.HALF_PI);
		}
		m.scale(PX);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS));
		box(vc, m, -2f, 0f, -2f, 2f, 0.3f, 2f, DARK, 0.9f, light);
		for (int k = 0; k < 8; k++) {
			Matrix4f a = new Matrix4f(m).rotateY(k * Mth.PI / 4f);
			box(vc, a, 1.55f, 0f, -0.92f, 2.2f, 0.75f, 0.92f, STEEL, k % 2 == 0 ? 0.85f : 0.68f, light);
			if (k % 2 == 0) {
				box(vc, a, 1.7f, 0.75f, -0.35f, 2.1f, 1.15f, 0.35f, STEEL, 1.2f, light);
			}
		}
		box(vc, m, -0.7f, 0.3f, -0.7f, 0.7f, 0.42f, 0.7f, STEEL, 0.2f, light);
	}

	private static void cable(VertexConsumer vc, Matrix4f joint, int light, float time, float angle, float from, int links, Vector3f down, int[] tile,
			float shade) {
		Vector3f p = new Vector3f(Mth.cos(angle) * from, 0.6f, Mth.sin(angle) * from);
		for (int i = 0; i < links; i++) {
			float k = (i + 0.4f) / links;
			Vector3f d = new Vector3f(Mth.cos(angle) * 0.35f, 1f, Mth.sin(angle) * 0.35f).normalize().lerp(down, k * 0.9f);
			d.add(0.12f * k * Mth.sin(time * 0.11f + i), 0f, 0.12f * k * Mth.cos(time * 0.09f + i)).normalize();
			Vector3f side = Math.abs(d.y) > 0.9f ? new Vector3f(1f, 0f, 0f) : new Vector3f(0f, 1f, 0f);
			Vector3f x = side.cross(d, new Vector3f()).normalize(), z = new Vector3f(x).cross(d).normalize();
			Matrix4f m = new Matrix4f(joint).mul(new Matrix4f(x.x, x.y, x.z, 0f, d.x, d.y, d.z, 0f, z.x, z.y, z.z, 0f, p.x, p.y, p.z, 1f));
			box(vc, m, -0.22f, -0.05f, -0.22f, 0.22f, 0.85f, 0.22f, tile, shade, light);
			if (i == links - 1) {
				box(vc, m, -0.12f, 0.85f, -0.12f, 0.12f, 1.2f, 0.12f, GOLD, 1.1f, light);
			}
			p.add(d.mul(0.8f));
		}
	}

	private static void flame(Matrix4f joint, VertexConsumer vc, float time, float jet) {
		float f = 0.9f + 0.1f * Mth.sin(time * 2.3f) * Mth.cos(time * 1.7f);
		taper(vc, joint, 1.15f, 0.2f, 0.9f, 12.5f * jet * f, 60, 150, 255, 90);
		taper(vc, joint, 0.75f, 0.1f, 0.9f, 8.5f * jet * f, 170, 235, 255, 200);
	}

	/** A four-sided flame from {@code y0}, {@code len} long, fading to nothing. */
	private static void taper(VertexConsumer vc, Matrix4f m, float a, float b, float y0, float len, int r, int g, int bl, int alpha) {
		float[][] c = { { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };
		for (int k = 0; k < 4; k++) {
			float[] p = c[k], q = c[(k + 1) % 4];
			vc.addVertex(m, p[0] * a, y0, p[1] * a).setColor(r, g, bl, alpha);
			vc.addVertex(m, q[0] * a, y0, q[1] * a).setColor(r, g, bl, alpha);
			vc.addVertex(m, q[0] * b, y0 + len, q[1] * b).setColor(r, g, bl, 0);
			vc.addVertex(m, p[0] * b, y0 + len, p[1] * b).setColor(r, g, bl, 0);
			vc.addVertex(m, p[0] * b, y0 + len, p[1] * b).setColor(r, g, bl, 0); // and from inside (one of the two is culled)
			vc.addVertex(m, q[0] * b, y0 + len, q[1] * b).setColor(r, g, bl, 0);
			vc.addVertex(m, q[0] * a, y0, q[1] * a).setColor(r, g, bl, alpha);
			vc.addVertex(m, p[0] * a, y0, p[1] * a).setColor(r, g, bl, alpha);
		}
	}

	/** Lean the body ({@code pose} in its own frame, feet at 0) onto the leg it has left. */
	public static void lean(PoseStack pose, int missing, float amount) {
		boolean r = (missing & 1 << HulkbusterParts.RLEG) != 0, l = (missing & 1 << HulkbusterParts.LLEG) != 0;
		if (r == l || amount <= 0f) {
			return;
		}
		float s = r ? 1f : -1f, foot = -s * HIP_X * PX;
		pose.translate(foot, 0f, 0f);
		pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(s * LEAN * amount));
		pose.translate(-foot, 0f, 0f);
	}

	private static final int[][] FACES = { { 0, 1, 2, 3, 0, 0, -1 }, { 5, 4, 7, 6, 0, 0, 1 }, { 4, 0, 3, 7, -1, 0, 0 }, { 1, 5, 6, 2, 1, 0, 0 }, { 3, 2, 6, 7, 0, 1, 0 },
			{ 4, 5, 1, 0, 0, -1, 0 } };

	/** A box in {@code m}'s space, its faces cut from an atlas spot. */
	static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int[] tile, float shade, int light) {
		int c = Mth.clamp(Math.round(shade * 255f), 0, 255), hi = Mth.clamp(Math.round((shade - 1f) * 255f), 0, 90);
		int col = Math.min(255, c + hi);
		Vector3f n = new Vector3f(), v = new Vector3f();
		float spread = Math.abs(x0 * 7.3f + z0 * 3.1f + y0 * 5.7f) % Math.max(1f, tile[2] - 16f);
		for (int[] f : FACES) {
			m.transformDirection(f[4], f[5], f[6], n).normalize();
			for (int k = 0; k < 4; k++) {
				int i = f[k];
				float x = (i & 3) == 1 || (i & 3) == 2 ? x1 : x0, y = (i & 3) >= 2 ? y1 : y0, z = i >= 4 ? z1 : z0;
				m.transformPosition(x, y, z, v);
				float a = f[4] != 0 ? z - z0 : x - x0, b = f[5] != 0 ? z - z0 : y - y0;
				float u = tile[0] + Math.min(tile[2], spread + a * 2f), w = tile[1] + Math.min(tile[2] == 60 ? 60 : 1f, (tile[2] == 60 ? spread : 0f) + b * 2f);
				vc.addVertex(v.x, v.y, v.z).setColor(col, col, col, 255).setUv(u / 512f, w / 256f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(n.x, n.y, n.z);
			}
		}
	}
}
