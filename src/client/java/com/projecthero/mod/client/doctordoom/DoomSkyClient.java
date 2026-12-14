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
		Matrix4f view = new Matrix4f(ctx.positionMatrix());

		float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
		RenderSystem.setShaderFogStart(1.0e6f);
		RenderSystem.setShaderFogEnd(2.0e6f);
		RenderSystem.depthMask(false);
		RenderSystem.enableDepthTest();
		RenderSystem.enableBlend();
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
