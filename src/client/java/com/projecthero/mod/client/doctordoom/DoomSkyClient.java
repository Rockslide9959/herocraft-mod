package com.projecthero.mod.client.doctordoom;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.doctordoom.DoomSkyPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: the Doomsday Clock's cracked sky -- glowing green fractures across the Overworld sky (the multiverse tearing), more and
 * brighter as the clock runs down; at zero (the finale) they turn violet and spread. Drawn on a dome around the camera, behind the
 * terrain, without fog (so they read even on the lowest render distance), additive.
 */
public final class DoomSkyClient {
	private static final float DIST = 80f;
	private static volatile DoomSkyPayload state;
	private static float shown;
	private static List<float[][]> cracks;
	private static int builtFor = -1;

	private DoomSkyClient() {
	}

	public static void accept(DoomSkyPayload p) {
		state = p.active() ? p : null;
	}

	public static void reset() {
		state = null;
		shown = 0f;
		earthShown = 0f;
	}

	private static float earthShown;
	private static final int RINGS = 9, SEGS = 36;
	/** Which cells of the other Earth are land (seeded, so it's the same world every frame). */
	private static final boolean[][] LAND = new boolean[RINGS][SEGS];
	static {
		Random rnd = new Random(0xEA27L);
		double[] blobs = new double[18];
		for (int i = 0; i < blobs.length; i++) {
			blobs[i] = rnd.nextDouble();
		}
		for (int r = 0; r < RINGS; r++) {
			for (int k = 0; k < SEGS; k++) {
				double x = Math.cos(Math.PI * 2 * k / SEGS) * (r + 0.5) / RINGS, y = Math.sin(Math.PI * 2 * k / SEGS) * (r + 0.5) / RINGS;
				double v = 0;
				for (int i = 0; i < blobs.length; i += 3) {
					double bx = blobs[i] * 1.6 - 0.8, by = blobs[i + 1] * 1.6 - 0.8, br = 0.18 + blobs[i + 2] * 0.25;
					v += Math.max(0, 1 - Math.hypot(x - bx, y - by) / br);
				}
				LAND[r][k] = v > 0.35;
			}
		}
	}

	/**
	 * The other Earth: a disc on the dome (yaw 35, 28 degrees up) -- oceans and continents with a dark limb, a violet rim (the
	 * incursion's edge), slowly turning.
	 */
	private static void earth(BufferBuilder bb, Matrix4f view, float radius, float time, float bright) {
		float[] cd = dir(Math.toRadians(35), Math.toRadians(28));
		Vector3f c = new Vector3f(cd[0], cd[1], cd[2]).mul(DIST);
		Vector3f n = new Vector3f(c).normalize();
		Vector3f u = new Vector3f(n).cross(0, 1, 0).normalize();
		Vector3f v = new Vector3f(u).cross(n).normalize();
		float spin = time * 0.0008f;
		for (int r = 0; r < RINGS; r++) {
			float r0 = radius * r / RINGS, r1 = radius * (r + 1) / RINGS;
			float limb = 1f - 0.55f * (float) Math.pow((r + 0.5f) / RINGS, 2);
			for (int k = 0; k < SEGS; k++) {
				double a0 = Math.PI * 2 * k / SEGS, a1 = Math.PI * 2 * (k + 1) / SEGS;
				int cell = Math.floorMod(k + (int) (spin * SEGS / (Math.PI * 2)), SEGS);
				boolean land = LAND[r][cell];
				int cr = (int) ((land ? 70 : 24) * limb * bright), cg = (int) ((land ? 140 : 70) * limb * bright),
						cb = (int) ((land ? 60 : 170) * limb * bright);
				quad(bb, view, c, u, v, r0, r1, a0, a1, cr, cg, cb, 235);
			}
		}
		// the violet rim
		for (int k = 0; k < SEGS * 2; k++) {
			double a0 = Math.PI * 2 * k / (SEGS * 2), a1 = Math.PI * 2 * (k + 1) / (SEGS * 2);
			float w = 1f + 0.25f * Mth.sin(time * 0.2f + k);
			quad(bb, view, c, u, v, radius, radius + w, a0, a1, 190, 100, 255, 200);
		}
	}

	/** One cell of the disc: inner radius {@code r0} to outer {@code r1}, angle {@code a0} to {@code a1}. */
	private static void quad(BufferBuilder bb, Matrix4f view, Vector3f c, Vector3f u, Vector3f v, float r0, float r1, double a0, double a1, int r,
			int g, int b, int a) {
		pt(bb, view, c, u, v, r0, a0, r, g, b, a);
		pt(bb, view, c, u, v, r0, a1, r, g, b, a);
		pt(bb, view, c, u, v, r1, a1, r, g, b, a);
		pt(bb, view, c, u, v, r1, a0, r, g, b, a);
	}

	private static void pt(BufferBuilder bb, Matrix4f view, Vector3f c, Vector3f u, Vector3f v, float rad, double ang, int r, int g, int b, int a) {
		float x = c.x + (u.x * (float) Math.cos(ang) + v.x * (float) Math.sin(ang)) * rad;
		float y = c.y + (u.y * (float) Math.cos(ang) + v.y * (float) Math.sin(ang)) * rad;
		float z = c.z + (u.z * (float) Math.cos(ang) + v.z * (float) Math.sin(ang)) * rad;
		bb.addVertex(view, x, y, z).setColor(r, g, b, a);
	}

	public static boolean active() {
		return state != null;
	}

	public static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		DoomSkyPayload s = state;
		float target = s != null && mc.level != null && mc.level.dimension() == Level.OVERWORLD ? s.intensity() : 0f;
		shown += (target - shown) * 0.02f;
		if (shown < 0.01f || mc.level == null) {
			return;
		}
		int stage = s == null ? 0 : s.stage();
		int count = 6 + (int) (shown * 16) + (stage == 1 ? 10 : 0);
		if (cracks == null || builtFor != count) {
			cracks = build(count);
			builtFor = count;
		}
		float time = mc.level.getGameTime() + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		// v0.18.8: identity -- after the entities the model-view already holds the camera turn (positionMatrix() again turned the
		// cracks twice, so they swam as you looked round, and the other Earth landed off-screen)
		Matrix4f view = new Matrix4f();

		float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
		RenderSystem.setShaderFogStart(1.0e6f);
		RenderSystem.setShaderFogEnd(2.0e6f);
		RenderSystem.depthMask(false);
		RenderSystem.enableDepthTest();
		RenderSystem.enableBlend();
		// v0.18.8: the other Earth -- after the clock's first strike another world hangs in the sky, bigger every strike (and huge
		// in the finale, when it's on top of us)
		int strikes = s == null ? 0 : s.stage() >= 1 ? 5 : s.strikes();
		earthShown += ((strikes > 0 ? 4f + strikes * 3.2f : 0f) - earthShown) * 0.02f;
		if (earthShown > 0.3f) {
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableCull();
			RenderSystem.setShader(GameRenderer::getPositionColorShader);
			BufferBuilder eb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
			earth(eb, view, earthShown, time, Mth.clamp(shown * 1.5f, 0.35f, 1f));
			MeshData ed = eb.build();
			if (ed != null) {
				BufferUploader.drawWithShader(ed);
			}
		}
		RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int r = stage == 1 ? 190 : 70, g = stage == 1 ? 90 : 255, b = stage == 1 ? 255 : 120;
		for (int i = 0; i < cracks.size(); i++) {
			float[][] c = cracks.get(i);
			float flick = 0.75f + 0.25f * Mth.sin(time * 0.13f + i * 1.9f);
			float a = Mth.clamp(shown * 1.2f, 0f, 1f) * flick;
			strip(bb, view, c, 1.9f, r, g, b, (int) (a * 60));
			strip(bb, view, c, 0.7f, r, g, b, (int) (a * 150));
			strip(bb, view, c, 0.22f, 230, 255, 235, (int) (a * 230));
		}
		MeshData data = bb.build();
		if (data != null) {
			BufferUploader.drawWithShader(data);
		}
		RenderSystem.enableCull();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.setShaderFogStart(fogStart);
		RenderSystem.setShaderFogEnd(fogEnd);
	}

	/** A jagged polyline on the unit sphere (with a branch), points in {x, y, z}. Seeded: the sky looks the same frame to frame. */
	private static List<float[][]> build(int count) {
		Random rnd = new Random(0xD00DL);
		List<float[][]> out = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			double yaw = rnd.nextDouble() * Math.PI * 2, el = Math.toRadians(22 + rnd.nextDouble() * 55);
			double heading = rnd.nextDouble() * Math.PI * 2;
			int n = 6 + rnd.nextInt(4);
			float[][] pts = new float[n][];
			double y = yaw, e = el;
			for (int k = 0; k < n; k++) {
				pts[k] = dir(y, e);
				heading += (rnd.nextDouble() - 0.5) * 1.6;
				double step = 0.05 + rnd.nextDouble() * 0.05;
				y += Math.cos(heading) * step / Math.max(0.3, Math.cos(e));
				e = Mth.clamp(e + Math.sin(heading) * step, Math.toRadians(12), Math.toRadians(85));
			}
			out.add(pts);
			// a branch off the middle
			int from = n / 2;
			double by = yaw, be = el;
			for (int k = 0; k < from; k++) {
				by = Math.atan2(pts[from][2], pts[from][0]);
				be = Math.asin(pts[from][1]);
			}
			float[][] br = new float[4][];
			double bh = heading + (rnd.nextBoolean() ? 1.2 : -1.2);
			for (int k = 0; k < 4; k++) {
				br[k] = dir(by, be);
				bh += (rnd.nextDouble() - 0.5) * 1.2;
				by += Math.cos(bh) * 0.04 / Math.max(0.3, Math.cos(be));
				be = Mth.clamp(be + Math.sin(bh) * 0.04, Math.toRadians(12), Math.toRadians(85));
			}
			out.add(br);
		}
		return out;
	}

	private static float[] dir(double yaw, double el) {
		return new float[] { (float) (Math.cos(yaw) * Math.cos(el)), (float) Math.sin(el), (float) (Math.sin(yaw) * Math.cos(el)) };
	}

	private static void strip(BufferBuilder bb, Matrix4f view, float[][] pts, float width, int r, int g, int b, int a) {
		for (int k = 0; k < pts.length - 1; k++) {
			Vector3f p0 = new Vector3f(pts[k][0], pts[k][1], pts[k][2]).mul(DIST);
			Vector3f p1 = new Vector3f(pts[k + 1][0], pts[k + 1][1], pts[k + 1][2]).mul(DIST);
			Vector3f seg = new Vector3f(p1).sub(p0);
			Vector3f side = new Vector3f(seg).cross(p0).normalize();
			// tapering toward the ends
			float w0 = width * (k == 0 ? 0.3f : 1f), w1 = width * (k + 1 == pts.length - 1 ? 0.3f : 1f);
			bb.addVertex(view, p0.x - side.x * w0, p0.y - side.y * w0, p0.z - side.z * w0).setColor(r, g, b, a);
			bb.addVertex(view, p0.x + side.x * w0, p0.y + side.y * w0, p0.z + side.z * w0).setColor(r, g, b, a);
			bb.addVertex(view, p1.x + side.x * w1, p1.y + side.y * w1, p1.z + side.z * w1).setColor(r, g, b, a);
			bb.addVertex(view, p1.x - side.x * w1, p1.y - side.y * w1, p1.z - side.z * w1).setColor(r, g, b, a);
		}
	}
}
