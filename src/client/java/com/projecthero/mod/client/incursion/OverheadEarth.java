package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.smooth;

import java.util.concurrent.CompletableFuture;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;

/**
 * v0.18.11 (user): the last day of the Incursion, "the player should look up and see the earth above them as like a flat ground". One Earth seen
 * from below: sea, hills, his City, clouds and lights. No chunks: three meshes made once in the background and drawn with one call each.
 *
 * <p>Everything is measured in its own blocks. {@link Look#ball} is how big the ball is it belongs to: small, and it hangs there as an orb; huge,
 * and it is the ground overhead. That way the orb really turns into the ground. {@link Look#away} is how far it is over us: smaller = it sinks.
 *
 * <p>Drawn after the sky and before the world, with the depth cleared behind it, so hills, houses, clouds and rain all lie in front of it at any
 * render distance, and scaled down to fit in front of the far plane. Towards the horizon it fades into the colour of the fog.
 */
final class OverheadEarth {
	/** What it looks like this frame. */
	static final class Look {
		/** Radius of the ball, and how far its nearest point is from us. */
		float ball = BALL, away = 408;
		/** Which way: heading in radians, height over the horizon in radians. */
		double yaw, up = Math.PI / 2;
		/** 0 only the ball, 1 the ground with all its hills; the haze at the horizon comes with it. */
		float ground;
		float alpha = 1, shiftX, shiftZ;
		/** The crash: 0 to 1. */
		float burn;
	}

	/** As a ball it is this big. */
	static final float BALL = 330;
	/** How far out the ground is made, how much of it is painted for the ball, and the grid of one ring. */
	private static final int REACH = 1024, PAINT = 512, GRID = 64, RINGS = 5;
	private static final OverheadEarth[] ALL = new OverheadEarth[2];

	private final boolean other;
	private CompletableFuture<Made> making;
	private VertexBuffer land, lights, clouds, fire;
	private DynamicTexture map;
	private boolean ready;

	private record Made(MeshData land, MeshData lights, MeshData clouds, MeshData fire, ByteBufferBuilder[] memory, NativeImage map) {
	}

	private OverheadEarth(boolean other) {
		this.other = other;
	}

	/** Ours, as one sees it from the other one, or the other one. Starts to be made when it is first asked for. */
	static OverheadEarth of(boolean other) {
		int i = other ? 1 : 0;
		if (ALL[i] == null) {
			ALL[i] = new OverheadEarth(other);
			ALL[i].making = CompletableFuture.supplyAsync(ALL[i]::make);
		}
		return ALL[i];
	}

	/** The Incursion is over: give the memory back. */
	static void drop() {
		for (int i = 0; i < 2; i++) {
			OverheadEarth e = ALL[i];
			ALL[i] = null;
			if (e == null) {
				continue;
			}
			if (!e.ready) {
				e.making.thenAccept(m -> RenderSystem.recordRenderCall(() -> free(m)));
				continue;
			}
			for (VertexBuffer b : new VertexBuffer[] { e.land, e.lights, e.clouds, e.fire }) {
				if (b != null) {
					b.close();
				}
			}
			e.map.close();
		}
	}

	private static void free(Made m) {
		for (MeshData d : new MeshData[] { m.land, m.lights, m.clouds, m.fire }) {
			if (d != null) {
				d.close();
			}
		}
		for (ByteBufferBuilder b : m.memory) {
			b.close();
		}
		m.map.close();
	}

	boolean ready() {
		if (!ready && making.isDone()) {
			if (making.isCompletedExceptionally()) {
				return false;
			}
			Made m = making.join();
			land = load(m.land);
			lights = load(m.lights);
			clouds = load(m.clouds);
			fire = load(m.fire);
			for (ByteBufferBuilder b : m.memory) {
				b.close();
			}
			map = new DynamicTexture(m.map);
			ready = true;
		}
		return ready;
	}

	private static VertexBuffer load(MeshData d) {
		if (d == null) {
			return null;
		}
		VertexBuffer b = new VertexBuffer(VertexBuffer.Usage.STATIC);
		b.bind();
		b.upload(d);
		VertexBuffer.unbind();
		return b;
	}

	// ================================================================ what it is made of

	private static double n(double x, double z) {
		return Hex.noise2(x, z);
	}

	/** How high the land is; under 0.5 is sea. */
	private double land(double x, double z) {
		double o = other ? 340 : 71, r = (x * x + z * z) / (230.0 * 230.0);
		return n(x / 260 + o, z / 260 + 17) * .52 + n(x / 90 + o, z / 90 + 5) * .28 + n(x / 30 + 9, z / 30 + o) * .14 + n(x / 11 + o, z / 11) * .06 + .13 * Math.exp(-r) - .02;
	}

	/** One place: how far it comes down towards us, its colour, how much it shines at night. */
	private static final class Spot {
		float h, r, g, b, lit;

		void is(double r, double g, double b) {
			this.r = (float) r;
			this.g = (float) g;
			this.b = (float) b;
		}
	}

	private void spot(int x, int z, Spot s) {
		double e = land(x, z);
		float q = hash(x, z, 5);
		s.lit = 0;
		if (e < .5) {
			double d = clamp((float) (e - .38) * 8);
			s.h = 0;
			s.is(Mth.lerp(d, .09, .16), Mth.lerp(d, .22, .42), Mth.lerp(d, .5, .68));
			return;
		}
		double up = e - .5, dry = n(x / 130.0 + 40, z / 130.0 + (other ? 3 : 60)), rough = Math.max(0, n(x / 45.0 + 80, z / 45.0) - .52);
		s.h = 1 + (float) Math.floor(up * 30 + rough * up * 420);
		if (up < .012) {
			s.is(.78, .72, .5);
		} else if (s.h > 15) {
			s.is(.86, .88, .92);
		} else if (s.h > 9) {
			s.is(.46, .45, .45);
		} else if (dry > .6) {
			s.is(.62, .55, .32);
		} else if (dry > .42) {
			s.is(.32, .5, .2);
		} else {
			s.is(.17, .36, .15);
			s.h += q > .75f ? 1 : 0;
		}
		double r = Math.sqrt(x * (double) x + z * (double) z), edge = 74 + 60 * n(x / 40.0 + 3, z / 40.0 + 8);
		boolean town = n(x / 38.0 + 200, z / 38.0 + (other ? 90 : 10)) > (other ? .66 : .76) && up > .015 && s.h < 9;
		if (other && r < edge) { // his City
			if (Math.floorMod(x, 10) < 2 || Math.floorMod(z, 10) < 2) {
				s.h = 1;
				s.is(.24, .25, .28);
				s.lit = q < .4f ? 1 : 0;
			} else {
				int a = Math.floorDiv(x, 10), b = Math.floorDiv(z, 10);
				float t = hash(a, b, 9), half = Math.floorMod(x, 10) < 6 ? hash(a, b, 12) : hash(a, b, 13);
				boolean park = t < .12f;
				s.h = park ? 1 : 2 + (float) Math.floor((2 + 15 * t * half) * (1.15 - r / 150));
				float k = .42f + .3f * hash(a, b, 21);
				if (park) {
					s.is(.24, .44, .2);
				} else {
					s.is(k, k, k * 1.06);
					s.lit = q < .07f ? .8f : 0;
				}
			}
		} else if (town) {
			boolean street = Math.floorMod(x, 7) < 1 || Math.floorMod(z, 7) < 1;
			s.lit = q < (street ? .35f : .12f) ? .9f : 0;
			if (!street && q > .35f) {
				s.h += 1 + (float) Math.floor(q * 2.5);
				if (other) {
					s.is(.5, .5, .54);
				} else {
					s.is(.6, .47, .33);
				}
			}
		}
	}

	private Made make() {
		ByteBufferBuilder[] memory = { new ByteBufferBuilder(1 << 22), new ByteBufferBuilder(1 << 20), new ByteBufferBuilder(1 << 20), new ByteBufferBuilder(1 << 20) };
		BufferBuilder[] to = new BufferBuilder[4];
		for (int i = 0; i < 4; i++) {
			to[i] = new BufferBuilder(memory[i], VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		}
		int w = GRID * 2 + 2;
		Spot[] spots = new Spot[w * w];
		for (int ring = 0; ring < RINGS; ring++) {
			int step = 1 << ring;
			for (int i = 0; i < spots.length; i++) {
				spots[i] = spots[i] == null ? new Spot() : spots[i];
				spot((i % w - GRID - 1) * step + step / 2, (i / w - GRID - 1) * step + step / 2, spots[i]);
			}
			for (int j = -GRID; j < GRID; j++) {
				for (int i = -GRID; i < GRID; i++) {
					if (ring > 0 && i >= -GRID / 2 && i < GRID / 2 && j >= -GRID / 2 && j < GRID / 2) {
						continue; // the finer ring lies there
					}
					cell(to, spots, w, (j + GRID + 1) * w + i + GRID + 1, i * step, j * step, step, ring > 0 && (Math.abs(i + .5) < GRID / 2 + 1 && Math.abs(j + .5) < GRID / 2 + 1) || i == -GRID || j == -GRID || i == GRID - 1 || j == GRID - 1);
				}
			}
		}
		for (int j = -90; j < 90; j++) { // clouds, in flat blocks of eight
			for (int i = -90; i < 90; i++) {
				double x = i * 8, z = j * 8;
				if (n(x / 95 + 500, z / 60 + 40) * .7 + n(x / 26, z / 20 + 77) * .3 > .6) {
					flat(to[2], (float) x, (float) z, 8, -24, .93f, .95f, .98f, .82f);
				}
			}
		}
		NativeImage img = new NativeImage(PAINT, PAINT, false);
		Spot s = new Spot(), t = new Spot();
		int px = REACH * 2 / PAINT;
		for (int j = 0; j < PAINT; j++) {
			for (int i = 0; i < PAINT; i++) {
				int x = i * px - REACH, z = j * px - REACH;
				spot(x, z, s);
				spot(x - px, z - px, t);
				float k = shade(x, z) * (1 + Mth.clamp((s.h - t.h) * .035f, -.25f, .25f));
				double cloud = n(x / 95.0 + 500, z / 60.0 + 40) * .7 + n(x / 26.0, z / 20.0 + 77) * .3;
				float c = cloud > .6 ? .72f : 0, glow = s.lit * .5f;
				img.setPixelRGBA(i, j, 0xFF000000 | b8(Mth.lerp(c, s.b * k + glow * .3f, .98f)) << 16 | b8(Mth.lerp(c, s.g * k + glow * .7f, .95f)) << 8 | b8(Mth.lerp(c, s.r * k + glow, .93f)));
			}
		}
		return new Made(to[0].build(), to[1].build(), to[2].build(), to[3].build(), memory, img);
	}

	private static int b8(float v) {
		return Mth.clamp((int) (v * 255), 0, 255);
	}

	private static float shade(int x, int z) {
		return .93f + .14f * hash(x, z, 2);
	}

	private void cell(BufferBuilder[] to, Spot[] all, int w, int at, float x, float z, int step, boolean rim) {
		Spot s = all[at];
		float k = shade((int) x, (int) z), h = -s.h;
		flat(to[0], x, z, step, h, s.r * k, s.g * k, s.b * k, 1);
		if (s.lit > 0) {
			flat(to[1], x, z, step, h - .02f, 1, .74f, .4f, s.lit);
		}
		double vein = Math.abs(n(x / 60 + 900, z / 60 + 11) - .5);
		if (vein < .022 && step <= 8 && s.h > 0) { // where it breaks in the end
			flat(to[3], x, z, step, h - .04f, 1, .42f, .1f, 1 - (float) (vein / .03));
		}
		int[] by = { at - 1, at + 1, at - w, at + w };
		for (int i = 0; i < 4; i++) {
			float n = rim ? 2 : -all[by[i]].h; // a rim closes the gap between two rings
			if (n <= h) {
				continue;
			}
			float d = i < 2 ? i == 0 ? .7f : .82f : i == 2 ? .6f : .74f;
			side(to[0], x, z, step, i, h, n, s.r * k * d, s.g * k * d, s.b * k * d, 1);
			if (other && s.h > 3 && s.r == s.g && hash((int) x + i * 31, (int) z, 6) < .3f) { // lit windows
				side(to[1], x, z, step + .03f, i, h + .3f, Math.min(n, -1) - .3f, 1, .72f, .4f, .5f);
			}
		}
	}

	private static void flat(BufferBuilder b, float x, float z, float step, float y, float r, float g, float bl, float a) {
		b.addVertex(x, y, z).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x + step, y, z).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x + step, y, z + step).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x, y, z + step).setColor(clamp(r), clamp(g), clamp(bl), a);
	}

	private static void side(BufferBuilder b, float x, float z, float step, int side, float low, float high, float r, float g, float bl, float a) {
		if (high <= low) {
			return;
		}
		float x0 = side == 1 ? x + step : x, x1 = side == 0 ? x : x + step, z0 = side == 3 ? z + step : z, z1 = side == 2 ? z : z + step;
		b.addVertex(x0, low, z0).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x1, low, z1).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x1, high, z1).setColor(clamp(r), clamp(g), clamp(bl), a);
		b.addVertex(x0, high, z0).setColor(clamp(r), clamp(g), clamp(bl), a);
	}

	// ================================================================ one frame

	/** {@code day}: 0 deep night, 1 noon. {@code fog}: the colour of the horizon. False: it isn't made yet. */
	boolean draw(WorldRenderContext ctx, Look l, float day, float[] fog, float rain, float time) {
		if (!ready() || l.alpha <= 0) {
			return ready;
		}
		float far = Math.max(64, Minecraft.getInstance().gameRenderer.getDepthFar()) * .9f, fit = far / (REACH * 1.5f + 420);
		Vector3f h = new Vector3f((float) Math.cos(l.yaw), 0, (float) Math.sin(l.yaw)), sky = new Vector3f(0, 1, 0);
		float cu = (float) Math.cos(l.up), su = (float) Math.sin(l.up);
		Vector3f n = new Vector3f(h).mul(cu).add(0, su, 0), y = new Vector3f(h).mul(-su).add(0, cu, 0), x = new Vector3f(h).cross(sky);
		var view = RenderSystem.getModelViewStack();
		view.pushMatrix();
		view.set(ctx.positionMatrix());
		RenderSystem.applyModelViewMatrix();
		Matrix4f was = RenderSystem.getProjectionMatrix();
		RenderSystem.setProjectionMatrix(ctx.projectionMatrix(), RenderSystem.getVertexSorting());
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		float r = Mth.lerp(day, .2f, .8f), g = Mth.lerp(day, .25f, .84f), b = Mth.lerp(day, .4f, .9f);
		r = Mth.lerp(l.burn, r, .75f);
		g = Mth.lerp(l.burn, g, .32f);
		b = Mth.lerp(l.burn, b, .22f);
		if (l.ground < 1) {
			ball(l, n, x, y, fit, r, g, b);
		}
		if (l.ground > 0) {
			// its middle straight over us, x and z of the mesh along the ball's own directions
			Matrix4f m = new Matrix4f(view).mul(new Matrix4f(x.x * fit, x.y * fit, x.z * fit, 0, n.x * fit, n.y * fit, n.z * fit, 0, y.x * fit, y.y * fit, y.z * fit, 0, n.x * l.away * fit, n.y * l.away * fit, n.z * l.away * fit, 1))
					.translate(-l.shiftX, 0, -l.shiftZ);
			Matrix4f p = ctx.projectionMatrix();
			RenderSystem.enableDepthTest();
			RenderSystem.depthFunc(GL11.GL_LEQUAL);
			RenderSystem.depthMask(true);
			mesh(land, m, p, r, g, b, l.ground * l.alpha);
			RenderSystem.depthMask(false);
			mesh(clouds, new Matrix4f(m).translate(Mth.sin(time * .00012f) * 120, 0, 0), p, r * 1.1f, g * 1.1f, b * 1.08f, l.ground * l.alpha);
			RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
			mesh(lights, m, p, 1, 1, 1, l.ground * l.alpha * Math.max(1 - day * 1.05f, l.burn * .5f));
			if (l.burn > 0) {
				mesh(fire, m, p, 1.5f, 1.2f, 1, l.ground * l.alpha * l.burn);
			}
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableDepthTest();
			haze(l.ground * l.alpha, fog, rain);
		}
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.depthMask(true);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.setProjectionMatrix(was, RenderSystem.getVertexSorting());
		view.popMatrix();
		RenderSystem.applyModelViewMatrix();
		return true;
	}

	private static void mesh(VertexBuffer b, Matrix4f m, Matrix4f p, float r, float g, float bl, float a) {
		if (b == null || a <= .004f) {
			return;
		}
		RenderSystem.setShaderColor(r, g, bl, a);
		b.bind();
		b.drawWithShader(m, p, GameRenderer.getPositionColorShader());
		VertexBuffer.unbind();
	}

	/** The side of the ball that looks at us, with the painted map on it. */
	private void ball(Look l, Vector3f n, Vector3f x, Vector3f y, float fit, float r, float g, float b) {
		float wide = Math.min((float) Math.acos(l.ball / (l.ball + l.away)), REACH * 1.38f / l.ball);
		int round = 72, out = 20;
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, map.getId());
		RenderSystem.setShaderColor(1, 1, 1, 1);
		BufferBuilder q = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int j = 0; j < out; j++) {
			for (int i = 0; i < round; i++) {
				for (int c = 0; c < 4; c++) {
					float f = wide * (j + (c == 1 || c == 2 ? 1 : 0)) / out, a = Mth.TWO_PI * (i + (c > 1 ? 1 : 0)) / round;
					float s = Mth.sin(f) * l.ball, up = l.away + l.ball * (1 - Mth.cos(f)), u = Mth.cos(a), v = Mth.sin(a), arc = f * l.ball / REACH;
					float rim = .55f + .45f * smooth(1, .8f, f / wide * (1 - l.ground)), k = l.ball < 4000 ? rim : 1;
					// sized to the far plane whatever the ball is
					float px = n.x * up + (x.x * u + y.x * v) * s, py = n.y * up + (x.y * u + y.y * v) * s, pz = n.z * up + (x.z * u + y.z * v) * s, sc = 60 / Mth.sqrt(px * px + py * py + pz * pz);
					q.addVertex(px * sc, py * sc, pz * sc).setUv(.5f + Mth.clamp(u * arc, -.998f, .998f) / 2 + l.shiftX / REACH / 2, .5f + Mth.clamp(v * arc, -.998f, .998f) / 2 + l.shiftZ / REACH / 2)
							.setColor(clamp(r * 1.12f * k), clamp(g * 1.12f * k), clamp(b * 1.12f * k), clamp(l.alpha));
				}
			}
		}
		draw(q);
	}

	/** The air between: thick at the horizon, thin overhead. */
	private static void haze(float alpha, float[] fog, float rain) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		BufferBuilder q = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int round = 32;
		float[] up = { -.5f, .08f, .13f, .2f, .3f, .45f, .7f, 1.1f, Mth.HALF_PI };
		for (int j = 0; j < up.length - 1; j++) {
			for (int i = 0; i < round; i++) {
				for (int c = 0; c < 4; c++) {
					float e = up[j + (c == 1 || c == 2 ? 1 : 0)], a = Mth.TWO_PI * (i + (c > 1 ? 1 : 0)) / round;
					float thick = e <= .08f ? 1 : 1 - (float) Math.exp(-(.055f + rain * .13f) / Math.max(.02f, Mth.sin(e) - .07f));
					q.addVertex(Mth.cos(a) * Mth.cos(e) * 50, Mth.sin(e) * 50, Mth.sin(a) * Mth.cos(e) * 50).setColor(fog[0], fog[1], fog[2], clamp(thick) * alpha);
				}
			}
		}
		draw(q);
	}

	private static void draw(BufferBuilder b) {
		MeshData d = b.build();
		if (d != null) {
			BufferUploader.drawWithShader(d);
		}
	}
}
