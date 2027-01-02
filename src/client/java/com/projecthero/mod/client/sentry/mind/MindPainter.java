package com.projecthero.mod.client.sentry.mind;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.projecthero.mod.sentry.mind.FaceRoom;
import com.projecthero.mod.sentry.mind.FloorRoom;
import com.projecthero.mod.sentry.mind.MazeRoom;
import com.projecthero.mod.sentry.mind.MindLevel;
import com.projecthero.mod.sentry.mind.SunClimb;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * v0.18.12: draws the Sentry's mind ({@link MindScene}) with its own camera over the finished world picture. Block textures straight from the atlas, lit
 * per corner on the CPU by a handful of lamps (his own Light, the lights to catch, the sun) and lost in the dark beyond them; the darkness itself
 * (the Void, its hands, the tide) is plain colour with a violet edge, and everything that glows is added on top.
 */
final class MindPainter {
	private static final int GOLD = 0xFFC83A, VIOLET = 0x8A3FE0;
	/** How big it stands in the last room. */
	private static final double FACE = 1.45;
	private static final Map<Integer, TextureAtlasSprite[]> SKINS = new HashMap<>();
	private static final float[] LAMPS = new float[8 * 12];
	private static int lamps;
	private static double cx, cy, cz;
	private static float rx, rz, ux, uy, uz, fx, fy, fz;
	private static float time, far;
	private static BufferBuilder bb;

	private MindPainter() {
	}

	static void begin() {
		SKINS.clear(); // (a resource reload may have moved them)
	}

	/** Side, top of a skin. */
	private static TextureAtlasSprite[] skin(int id) {
		return SKINS.computeIfAbsent(id, k -> switch (k) {
			case SunClimb.LAB -> two("iron_block", "smooth_stone");
			case SunClimb.HOME -> two("bookshelf", "oak_planks");
			case SunClimb.SKY -> two("quartz_block_side", "quartz_block_top");
			case SunClimb.LAST, 12 -> two("gold_block", "gold_block");
			case 10 -> two("dark_oak_planks", "dark_oak_planks");
			case 11 -> two("blue_terracotta", "black_concrete");
			case 13 -> two("spruce_planks", "spruce_planks"); // the boarding along the maze's walls
			case 20 -> two("oak_planks", "oak_planks");
			case 21 -> two("spruce_planks", "spruce_planks");
			default -> two("polished_blackstone_bricks", "polished_blackstone_bricks");
		});
	}

	private static TextureAtlasSprite[] two(String side, String top) {
		var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
		return new TextureAtlasSprite[] { atlas.apply(MindScene.block(side)), atlas.apply(MindScene.block(top)) };
	}

	private static void lamp(double x, double y, double z, float reach, float power, int rgb) {
		if (lamps >= 12) {
			return;
		}
		int o = lamps++ * 8;
		LAMPS[o] = (float) x;
		LAMPS[o + 1] = (float) y;
		LAMPS[o + 2] = (float) z;
		LAMPS[o + 3] = reach;
		LAMPS[o + 4] = power * (rgb >> 16 & 255) / 255f;
		LAMPS[o + 5] = power * (rgb >> 8 & 255) / 255f;
		LAMPS[o + 6] = power * (rgb & 255) / 255f;
	}

	static void paint(Minecraft mc, MindLevel l, float partial, float yaw, float pitch) {
		RenderTarget main = mc.getMainRenderTarget();
		int w = main.width, h = main.height;
		if (w <= 0 || h <= 0) {
			return;
		}
		partial = l.state == MindLevel.State.RUNNING ? partial : 1f;
		time = Util.getMillis() % 1_000_000L / 1000f;
		cx = Mth.lerp(partial, l.px, l.x);
		cy = Mth.lerp(partial, l.py, l.y) + MindLevel.EYE;
		cz = Mth.lerp(partial, l.pz, l.z);
		float shake = Math.max(0f, 1f - l.sinceHurt / 10f);
		float cpitch = pitch + shake * 2.5f * Mth.sin(time * 60f), cyaw = yaw + shake * 2f * Mth.sin(time * 47f);
		float yr = cyaw * Mth.DEG_TO_RAD, pr = cpitch * Mth.DEG_TO_RAD;
		fx = -Mth.sin(yr) * Mth.cos(pr);
		fy = -Mth.sin(pr);
		fz = Mth.cos(yr) * Mth.cos(pr);
		rx = -Mth.cos(yr);
		rz = -Mth.sin(yr);
		ux = -rz * fy;
		uy = rz * fx - rx * fz;
		uz = rx * fy;

		Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
		VertexSorting savedSort = RenderSystem.getVertexSorting();
		Matrix4fStack mv = RenderSystem.getModelViewStack();
		mv.pushMatrix();
		mv.identity();
		mv.rotateX(cpitch * Mth.DEG_TO_RAD);
		mv.rotateY((cyaw + 180f) * Mth.DEG_TO_RAD);
		RenderSystem.applyModelViewMatrix();
		float fov = Mth.clamp(mc.options.fov().get(), 50, 100);
		RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective(fov * Mth.DEG_TO_RAD, w / (float) h, 0.05f, 400f), VertexSorting.DISTANCE_TO_ORIGIN);
		main.bindWrite(true);
		RenderSystem.clearColor(0f, 0f, 0f, 1f);
		RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.disableCull();

		// the lamps: his own Light first
		lamps = 0;
		float own = 0.35f + 0.65f * Mth.clamp(l.light / 100f, 0f, 1f);
		lamp(cx, cy, cz, 7f + 8f * own, 0.6f + 0.4f * own, 0xFFE2B0);
		for (MindLevel.Spark s : l.sparks) {
			if (!s.taken && lamps < 9) {
				lamp(s.x, s.y + 0.6, s.z, 7f, 0.9f, GOLD);
			}
		}
		far = 30f;
		if (l instanceof SunClimb c) {
			far = 60f;
			lamp(c.sunX, c.sunY + 1, c.sunZ, 46f, 1.3f, 0xFFD070);
		} else if (l instanceof MazeRoom m) {
			if (m.doorOpen) {
				lamp(m.doorX, 1.6, m.doorZ, 9f, 1.2f, 0xFFF0C0);
			}
			float fl = Math.max(0f, 1f - (m.age - m.flareAt) / 14f);
			if (fl > 0) {
				lamp(cx, cy, cz, 18f, 1.6f * fl, 0xFFF0C0);
			}
		} else if (l instanceof FaceRoom f) {
			lamp(0, 7, 0, 26f, 0.55f, 0x9A78D8);
			if (f.open()) {
				lamp(f.voidX, 2.5, f.voidZ, 14f, 1.1f, GOLD);
			}
		} else {
			lamp(FloorRoom.N, 7, FloorRoom.N, 26f, 0.45f, 0xB0A0E0);
		}

		sky(l);

		// 1. what is solid
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (MindLevel.Box b : l.boxes) {
			if (b.gone < 1f) {
				box(b, partial);
			}
		}
		draw();

		// 2. the darkness
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		dark(l, partial);
		draw();

		// 3. everything that glows
		RenderSystem.depthMask(false);
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		glows(l, partial);
		draw();
		// his Light, in his hand
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float sw = MindScene.swingAge + partial, punch = sw < 8 ? Mth.sin(sw / 8f * Mth.PI) : 0f;
		double d = 0.75 + 0.35 * punch, side = 0.56 - 0.42 * punch, low = -0.36 + 0.12 * punch + 0.012 * Mth.sin(time * 2f);
		double hx = cx + fx * d + rx * side + ux * low, hy = cy + fy * d + uy * low, hz = cz + fz * d + rz * side + uz * low;
		glow(hx, hy, hz, 0.2f * own + 0.3f * punch, GOLD, 0.45f * own + 0.3f * punch);
		glow(hx, hy, hz, 0.055f * own + 0.1f * punch, 0xFFF6D8, 1f);
		draw();

		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		mv.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.setProjectionMatrix(savedProj, savedSort);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	private static void draw() {
		MeshData data = bb.build();
		if (data != null) {
			BufferUploader.drawWithShader(data);
		}
		bb = null;
	}

	// ---------------------------------------------------------------- backdrop

	/** All round him: black below, a breath of violet, and over the climb the gold of the sun above. */
	private static void sky(MindLevel l) {
		RenderSystem.depthMask(false);
		RenderSystem.disableBlend();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float near = l instanceof SunClimb c ? (float) Mth.clamp(cy / c.sunY, 0.0, 1.0) : 0f;
		int low = 0x030106, mid = mix(0x0C0618, 0x2A1838, near), top = l instanceof SunClimb ? mix(0x1E1020, 0xB87A30, near) : 0x07040E;
		int n = 16;
		double r = 300;
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
			double ax = Math.cos(a) * r, az = Math.sin(a) * r, bx = Math.cos(b) * r, bz = Math.sin(b) * r;
			sky(ax, -200, az, low);
			sky(bx, -200, bz, low);
			sky(bx, 10, bz, mid);
			sky(ax, 10, az, mid);
			sky(ax, 10, az, mid);
			sky(bx, 10, bz, mid);
			sky(bx * 0.1, 260, bz * 0.1, top);
			sky(ax * 0.1, 260, az * 0.1, top);
		}
		draw();
	}

	private static void sky(double x, double y, double z, int rgb) {
		bb.addVertex((float) x, (float) y, (float) z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255);
	}

	private static int mix(int a, int b, float k) {
		return Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)) << 16 | Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255)) << 8
				| Math.round(Mth.lerp(k, a & 255, b & 255));
	}

	// ---------------------------------------------------------------- blocks

	private static void box(MindLevel.Box b, float partial) {
		double ox = Mth.lerp(partial, b.pox, b.ox), oy = Mth.lerp(partial, b.poy, b.oy), oz = Mth.lerp(partial, b.poz, b.oz);
		if (b.crack > 0f && b.gone == 0f) { // trembling
			ox += 0.03 * b.crack * Mth.sin(time * 50f + (float) b.x0);
			oz += 0.03 * b.crack * Mth.sin(time * 57f + (float) b.z0);
		}
		double x0 = b.x0 + ox, x1 = b.x1 + ox, y0 = b.y0 + oy, y1 = b.y1 + oy, z0 = b.z0 + oz, z1 = b.z1 + oz;
		float shade = (1f - b.gone) * (1f - 0.75f * b.crack);
		TextureAtlasSprite[] s = skin(b.skin);
		if (cy > y1) {
			face(0, x0, x1, z0, z1, y1, 1, s[1], shade);
		}
		if (cy < y0) {
			face(0, x0, x1, z0, z1, y0, -1, s[1], shade * 0.7f);
		}
		boolean wall = b.skin == 11;
		double m = wall ? y0 + 1 : y0;
		for (int part = wall ? 0 : 1; part < 2; part++) { // a wall: boarding below, paper above
			double lo = part == 0 ? y0 : m, hi = part == 0 ? m : y1;
			TextureAtlasSprite t = part == 0 ? skin(13)[0] : s[0];
			if (cx < x0) {
				face(1, z0, z1, lo, hi, x0, -1, t, shade);
			}
			if (cx > x1) {
				face(1, z0, z1, lo, hi, x1, 1, t, shade);
			}
			if (cz < z0) {
				face(2, x0, x1, lo, hi, z0, -1, t, shade);
			}
			if (cz > z1) {
				face(2, x0, x1, lo, hi, z1, 1, t, shade);
			}
		}
	}

	/** One side, a block at a time so the texture tiles and the light falls off: {@code axis} 0 flat (x, z), 1 across x (z, y), 2 across z (x, y). */
	private static void face(int axis, double a0, double a1, double b0, double b1, double at, int n, TextureAtlasSprite s, float shade) {
		for (double a = a0; a < a1 - 1.0e-4; a += 1) {
			double ae = Math.min(a1, a + 1);
			for (double b = b0; b < b1 - 1.0e-4; b += 1) {
				double be = Math.min(b1, b + 1);
				double mx = axis == 1 ? at : (a + ae) / 2, my = axis == 0 ? at : (b + be) / 2, mz = axis == 0 ? (b + be) / 2 : axis == 1 ? (a + ae) / 2 : at;
				double dx = mx - cx, dy = my - cy, dz = mz - cz;
				if (dx * dx + dy * dy + dz * dz > far * far || dx * fx + dy * fy + dz * fz < -1.2) {
					continue;
				}
				float u1 = (float) (ae - a), v1 = (float) (be - b);
				corner(axis, a, b, at, n, s, 0, axis == 0 ? 0 : v1, shade);
				corner(axis, ae, b, at, n, s, u1, axis == 0 ? 0 : v1, shade);
				corner(axis, ae, be, at, n, s, u1, axis == 0 ? v1 : 0, shade);
				corner(axis, a, be, at, n, s, 0, axis == 0 ? v1 : 0, shade);
			}
		}
	}

	private static void corner(int axis, double a, double b, double at, int n, TextureAtlasSprite s, float u, float v, float shade) {
		double x = axis == 1 ? at : a, y = axis == 0 ? at : b, z = axis == 0 ? b : axis == 1 ? a : at;
		float r = 0.065f, g = 0.055f, bl = 0.085f;
		for (int i = 0; i < lamps; i++) {
			int o = i * 8;
			double dx = LAMPS[o] - x, dy = LAMPS[o + 1] - y, dz = LAMPS[o + 2] - z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			float reach = LAMPS[o + 3];
			if (d >= reach) {
				continue;
			}
			float k = (float) (1 - d / reach);
			double facing = (axis == 0 ? dy : axis == 1 ? dx : dz) * n / Math.max(0.2, d);
			k = k * k * (float) (0.35 + 0.65 * Math.max(0, facing));
			r += LAMPS[o + 4] * k;
			g += LAMPS[o + 5] * k;
			bl += LAMPS[o + 6] * k;
		}
		shade *= (float) Mth.clamp(1.3 - Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz)) / far, 0, 1);
		bb.addVertex((float) (x - cx), (float) (y - cy), (float) (z - cz)).setUv(s.getU(u * 0.998f + 0.001f), s.getV(v * 0.998f + 0.001f)).setColor(c(r * shade), c(g * shade),
				c(bl * shade), 255);
	}

	private static int c(float v) {
		return Math.round(Mth.clamp(v, 0f, 1f) * 255f);
	}

	// ---------------------------------------------------------------- plain colour

	private static void v(double x, double y, double z, int rgb, float a) {
		bb.addVertex((float) (x - cx), (float) (y - cy), (float) (z - cz)).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, c(a));
	}

	/** A box turned round its own middle: {@code (x, y, z)} the middle of the bottom. */
	private static void cube(double x, double y, double z, double hw, double tall, double hd, float yawDeg, double lx, double ly, double lz, int rgb) {
		float s = Mth.sin(yawDeg * Mth.DEG_TO_RAD), k = Mth.cos(yawDeg * Mth.DEG_TO_RAD);
		double[][] p = new double[8][];
		for (int i = 0; i < 8; i++) {
			double px = lx + ((i & 1) == 0 ? -hw : hw), py = ly + ((i & 2) == 0 ? 0 : tall), pz = lz + ((i & 4) == 0 ? -hd : hd);
			p[i] = new double[] { x + px * k - pz * s, y + py, z + px * s + pz * k };
		}
		int[][] f = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 4, 6, 2 }, { 1, 5, 7, 3 }, { 2, 3, 7, 6 }, { 0, 1, 5, 4 } };
		float[] sh = { 0.8f, 1f, 0.6f, 0.6f, 1.5f, 0.5f };
		for (int i = 0; i < 6; i++) {
			int q = mix(0, rgb, Math.min(1f, sh[i] / 1.5f));
			for (int j : f[i]) {
				v(p[j][0], p[j][1], p[j][2], q, 1f);
			}
		}
	}

	/** The Void in his shape, all black: {@code walk} swings the limbs, {@code arms} 0 down .. 1 thrown wide. */
	private static void figure(double x, double y, double z, double k, float walk, float arms) {
		float yaw = (float) Math.toDegrees(Math.atan2(-(cx - x), cz - z));
		int ink = 0x1A1026;
		double sw = Mth.sin(walk) * 0.28 * k;
		cube(x, y, z, 0.12 * k, 0.75 * k, 0.12 * k, yaw, -0.13 * k, 0, sw, ink);
		cube(x, y, z, 0.12 * k, 0.75 * k, 0.12 * k, yaw, 0.13 * k, 0, -sw, ink);
		cube(x, y, z, 0.25 * k, 0.75 * k, 0.13 * k, yaw, 0, 0.75 * k, 0, ink);
		cube(x, y, z, 0.25 * k, 0.5 * k, 0.25 * k, yaw, 0, 1.5 * k, 0, ink);
		for (int s = -1; s <= 1; s += 2) { // the arms, in three pieces so they can lift
			for (int i = 0; i < 3; i++) {
				double t = i / 3.0, out = (0.36 + arms * 0.62 * t) * k, up = (1.27 - 0.25 * i * (1 - arms) + 0.16 * i * arms) * k;
				cube(x, y, z, 0.11 * k, 0.26 * k, 0.11 * k, yaw, s * out, up, -s * sw * t, ink);
			}
		}
		// rags of it trailing from the shoulders
		double dx = x - cx, dz = z - cz, d = Math.max(0.1, Math.hypot(dx, dz));
		dx /= d;
		dz /= d;
		for (int i = -2; i <= 2; i++) { // (behind him, seen from here)
			tendril(x + dx * 0.22 * k - dz * i * 0.16 * k, y + 1.4 * k, z + dz * 0.22 * k + dx * i * 0.16 * k,
					-1.5 * k, 0.07 * k, i * 1.3f, 0.25, 0x120A1C);
		}
	}

	/** A hand, a tentacle, a rag: {@code tall} up (or down), thinning to a point and swaying. */
	private static void tendril(double x, double y, double z, double tall, double thick, float phase, double sway, int rgb) {
		int n = 6;
		double lx = x, lz = z, ly = y, lw = thick;
		for (int i = 1; i <= n; i++) {
			double t = i / (double) n, nx = x + Mth.sin(time * 3f + phase + (float) t * 3f) * sway * t, nz = z + Mth.cos(time * 2.6f + phase * 1.7f + (float) t * 3f) * sway * t;
			double ny = y + tall * t, nw = thick * (1 - t * 0.9);
			int q = mix(rgb, VIOLET, (float) t * 0.25f);
			for (int s = 0; s < 4; s++) {
				double a = s * Math.PI / 2 + 0.78, b = a + Math.PI / 2;
				v(lx + Math.cos(a) * lw, ly, lz + Math.sin(a) * lw, q, 1f);
				v(lx + Math.cos(b) * lw, ly, lz + Math.sin(b) * lw, q, 1f);
				v(nx + Math.cos(b) * nw, ny, nz + Math.sin(b) * nw, q, 1f);
				v(nx + Math.cos(a) * nw, ny, nz + Math.sin(a) * nw, q, 1f);
			}
			lx = nx;
			ly = ny;
			lz = nz;
			lw = nw;
		}
	}

	private static void disc(double x, double y, double z, double r, int rgb, float mid, float rim) {
		int n = 20;
		for (int i = 0; i < n; i += 2) {
			double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n, e = (i + 2) * Math.PI * 2 / n;
			v(x, y, z, rgb, mid);
			v(x + Math.cos(a) * r, y, z + Math.sin(a) * r, rgb, rim);
			v(x + Math.cos(b) * r, y, z + Math.sin(b) * r, rgb, rim);
			v(x + Math.cos(e) * r, y, z + Math.sin(e) * r, rgb, rim);
		}
	}

	private static void ring(double x, double y, double z, double r0, double r1, int rgb, float a0, float a1) {
		int n = 40;
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
			v(x + Math.cos(a) * r0, y, z + Math.sin(a) * r0, rgb, a0);
			v(x + Math.cos(b) * r0, y, z + Math.sin(b) * r0, rgb, a0);
			v(x + Math.cos(b) * r1, y, z + Math.sin(b) * r1, rgb, a1);
			v(x + Math.cos(a) * r1, y, z + Math.sin(a) * r1, rgb, a1);
		}
	}

	/** A soft round light facing him. */
	private static void glow(double x, double y, double z, float size, int rgb, float a) {
		int n = 16;
		for (int i = 0; i < n; i += 2) {
			double[] q = new double[6];
			for (int j = 0; j < 3; j++) {
				double t = (i + j) * Math.PI * 2 / n;
				q[j * 2] = Math.cos(t) * size;
				q[j * 2 + 1] = Math.sin(t) * size;
			}
			v(x, y, z, rgb, a);
			for (int j = 0; j < 3; j++) {
				v(x + rx * q[j * 2] + ux * q[j * 2 + 1], y + uy * q[j * 2 + 1], z + rz * q[j * 2] + uz * q[j * 2 + 1], rgb, 0f);
			}
		}
	}

	/** A pillar of light from {@code y} up, facing him. */
	private static void pillar(double x, double y, double z, double wide, double tall, int rgb, float a) {
		double dx = x - cx, dz = z - cz, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz)), sx = -dz / d * wide, sz = dx / d * wide;
		for (int s = -1; s <= 1; s += 2) {
			v(x, y, z, rgb, a);
			v(x + sx * s, y, z + sz * s, rgb, 0f);
			v(x + sx * s, y + tall, z + sz * s, rgb, 0f);
			v(x, y + tall, z, rgb, 0f);
		}
	}

	// ---------------------------------------------------------------- the darkness, level by level

	private static void dark(MindLevel l, float partial) {
		float t = l.age + partial;
		if (l instanceof SunClimb c) {
			// the tide: a black sea breathing, and arms reaching out of it
			double y = c.tide, step = 3;
			int n = 11;
			double bx = Math.floor(cx / step) * step, bz = Math.floor(cz / step) * step;
			for (int i = -n; i < n; i++) {
				for (int j = -n; j < n; j++) {
					double x0 = bx + i * step, z0 = bz + j * step;
					sea(x0, y, z0);
					sea(x0 + step, y, z0);
					sea(x0 + step, y, z0 + step);
					sea(x0, y, z0 + step);
				}
			}
			if (cy - y < 26) {
				for (int i = 0; i < 16; i++) {
					double a = i * 2.4, r = 3 + i * 0.75;
					tendril(Math.cos(a) * r, y - 0.5, Math.sin(a) * r, 2.5 + 1.6 * Mth.sin(time * 0.8f + i), 0.35, i, 0.9, 0x0C0616);
				}
			}
			if (c.handAge >= 0) {
				float k = Mth.clamp((c.handAge + partial) / SunClimb.HAND_WARN, 0f, 1f);
				disc(c.handX, c.handY + 0.02, c.handZ, 1.0 * k, 0x08020E, 0.95f, 0.8f);
				float up = Mth.clamp((c.handAge + partial - SunClimb.HAND_WARN) / 3f, 0f, 1f) * Mth.clamp((SunClimb.HAND_LIFE - c.handAge - partial) / 6f, 0f, 1f);
				if (up > 0) {
					for (int i = 0; i < 5; i++) {
						double a = i * 1.257;
						tendril(c.handX + Math.cos(a) * 0.6, c.handY, c.handZ + Math.sin(a) * 0.6, 1.9 * up, 0.16, i * 2, 0.35, 0x140A20);
					}
				}
			}
		} else if (l instanceof MazeRoom m) {
			double x = Mth.lerp(partial, m.pvoidX, m.voidX), z = Mth.lerp(partial, m.pvoidZ, m.voidZ);
			if (Math.hypot(x - m.pvoidX, z - m.pvoidZ) < 2) {
				disc(x, 0.02, z, 1.5, 0x050108, 0.95f, 0f);
				figure(x, 0, z, 1.45, t * 0.35f, m.age < m.heldUntil ? 1f : 0.35f);
			}
		} else if (l instanceof FloorRoom f) {
			for (int i = 0; i < f.tiles.length; i++) {
				float d = f.danger(i);
				MindLevel.Box b = f.tiles[i];
				if (d > 0f && b.gone < 1f) {
					double y = b.top() + 0.015, e = 1 - d;
					int q = 0x0A0312;
					// it runs in from the edges
					flat(b.x0, b.z0, b.x1, b.z1, y, q, 0.25f + 0.6f * d);
					flat(b.x0 + 0.06, b.z0 + 0.06, b.x1 - 0.06, b.z0 + 0.06 + (1 - e) * 0.9, y + 0.005, q, 0.9f);
					flat(b.x0 + 0.06, b.z1 - 0.06 - (1 - e) * 0.9, b.x1 - 0.06, b.z1 - 0.06, y + 0.005, q, 0.9f);
				}
			}
		} else if (l instanceof FaceRoom f) {
			double x = Mth.lerp(partial, f.pvoidX, f.voidX), z = Mth.lerp(partial, f.pvoidZ, f.voidZ);
			double up = f.open() ? 0.05 : 0.5 + 0.15 * Mth.sin(time * 1.5f);
			disc(x, 0.02, z, 2.2, 0x050108, 0.9f, 0f);
			figure(x, up, z, FACE, 0, f.open() ? 0.15f : f.phase == 1 ? 1f : 0.6f);
			for (FaceRoom.Burst b : f.bursts) {
				float k = Mth.clamp((b.age + partial) / b.warn, 0f, 1f);
				disc(b.x, 0.03, b.z, FaceRoom.BURST_R * (0.4 + 0.6 * k), 0x08020E, 0.95f, 0.85f);
				float u = Mth.clamp((b.age + partial - b.warn) / 2.5f, 0f, 1f) * Mth.clamp((b.warn + 16 - b.age - partial) / 8f, 0f, 1f);
				if (u > 0) {
					for (int i = 0; i < 7; i++) {
						double a = i * 0.9, r = i == 0 ? 0 : 0.95;
						tendril(b.x + Math.cos(a) * r, 0, b.z + Math.sin(a) * r, (i == 0 ? 4.2 : 2.7) * u, 0.2, i * 2 + (float) b.x, 0.45, 0x140A20);
					}
				}
			}
			for (FaceRoom.Wave w : f.waves) {
				double r = w.r + w.speed * (partial - 1);
				int n = 48;
				for (int i = 0; i < n; i++) {
					double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
					double ha = 0.55 + 0.12 * Mth.sin(i * 1.9f + time * 9), hb = 0.55 + 0.12 * Mth.sin((i + 1) % n * 1.9f + time * 9);
					double ax = x + Math.cos(a) * r, az = z + Math.sin(a) * r, bx = x + Math.cos(b) * r, bz = z + Math.sin(b) * r;
					if (Math.hypot(ax, az) > FaceRoom.R + 0.5) {
						continue;
					}
					v(ax, 0, az, 0x0A0412, 1f);
					v(bx, 0, bz, 0x0A0412, 1f);
					v(bx, hb, bz, 0x5A2A9A, 1f);
					v(ax, ha, az, 0x5A2A9A, 1f);
				}
			}
			for (FaceRoom.Wall w : f.walls) {
				double at = w.at + w.speed * (partial - 1);
				side(w, at, -FaceRoom.R - 2, w.gap - FaceRoom.GAP);
				side(w, at, w.gap + FaceRoom.GAP, FaceRoom.R + 2);
			}
		}
	}

	private static void side(FaceRoom.Wall w, double at, double a, double b) {
		for (double p = a; p < b; p += 1) {
			double q = Math.min(b, p + 1);
			double hp = 4.2 + 0.7 * Mth.sin((float) p * 2f + time * 4), hq = 4.2 + 0.7 * Mth.sin((float) q * 2f + time * 4);
			v(w.dx * at - w.dz * p, 0, w.dz * at + w.dx * p, 0x2A1248, 0.97f);
			v(w.dx * at - w.dz * q, 0, w.dz * at + w.dx * q, 0x2A1248, 0.97f);
			v(w.dx * at - w.dz * q, hq, w.dz * at + w.dx * q, 0x0A0412, 0.9f);
			v(w.dx * at - w.dz * p, hp, w.dz * at + w.dx * p, 0x0A0412, 0.9f);
		}
	}

	private static void flat(double x0, double z0, double x1, double z1, double y, int rgb, float a) {
		v(x0, y, z0, rgb, a);
		v(x1, y, z0, rgb, a);
		v(x1, y, z1, rgb, a);
		v(x0, y, z1, rgb, a);
	}

	private static void sea(double x, double y, double z) {
		float s = Mth.sin((float) x * 0.7f + time * 1.1f) * Mth.cos((float) z * 0.6f - time * 0.9f);
		v(x, y + s * 0.45, z, mix(0x06020C, 0x351A5E, Math.max(0f, s) * 0.9f), 1f);
	}

	// ---------------------------------------------------------------- the light

	private static void glows(MindLevel l, float partial) {
		float pulse = 0.85f + 0.15f * Mth.sin(time * 4f);
		for (MindLevel.Spark s : l.sparks) {
			if (s.taken) {
				continue;
			}
			float k = s.left < 0 ? 1f : Mth.clamp(s.left / 40f, 0.25f, 1f) * (s.left < 40 && s.left / 4 % 2 == 0 ? 0.5f : 1f);
			double y = s.y + 0.12 * Mth.sin(time * 2f + (float) s.x);
			glow(s.x, y, s.z, 1.3f * pulse, GOLD, 0.45f * k);
			glow(s.x, y, s.z, 0.4f, 0xFFF4C8, k);
			if (!(l instanceof SunClimb)) {
				pillar(s.x, 0, s.z, 0.55, l instanceof MazeRoom ? 34 : 9, GOLD, 0.5f * k);
			}
		}
		if (l instanceof SunClimb c) {
			double d = Math.sqrt((c.sunX - cx) * (c.sunX - cx) + (c.sunY - cy) * (c.sunY - cy) + (c.sunZ - cz) * (c.sunZ - cz));
			float big = (float) Mth.clamp(d / 12, 1, 3);
			glow(c.sunX, c.sunY + 1.5, c.sunZ, 11f * big, 0xE08A20, 0.32f);
			glow(c.sunX, c.sunY + 1.5, c.sunZ, 4.5f * big, GOLD, 0.6f * pulse);
			glow(c.sunX, c.sunY + 1.5, c.sunZ, 2.2f * (0.6f + 0.4f * big), 0xFFF6D8, 1f);
			// the next piece to jump to, faintly
			int next = Math.min(SunClimb.PIECES - 1, (c.standing == null ? c.best : c.path.indexOf(c.standing)) + 1);
			MindLevel.Box b = c.path.get(next);
			disc(b.cx(), b.top() + 0.03, b.cz(), 0.9, GOLD, 0.22f * pulse, 0.02f);
			for (int i = 0; i < SunClimb.PIECES; i++) {
				if (c.breaks(i) && c.path.get(i).gone < 1f) { // the ones that won't hold
					MindLevel.Box q = c.path.get(i);
					edge(q, VIOLET, 0.35f + 0.5f * q.crack);
				}
			}
			if (c.handAge >= 0) {
				float k = Mth.clamp((c.handAge + partial) / SunClimb.HAND_WARN, 0f, 1f);
				ring(c.handX, c.handY + 0.04, c.handZ, 0.8 * k, 1.05 * k, VIOLET, 0.2f, 0.9f);
			}
			ring(0, c.tide + 0.4, 0, 2, 30, VIOLET, 0.10f, 0f);
		} else if (l instanceof MazeRoom m) {
			double x = Mth.lerp(partial, m.pvoidX, m.voidX), z = Mth.lerp(partial, m.pvoidZ, m.voidZ);
			if (Math.hypot(x - m.pvoidX, z - m.pvoidZ) < 2) {
				boolean held = m.age < m.heldUntil;
				halo(x, 1.6, z, 2.3f, held ? GOLD : VIOLET, held ? 0.5f : 0.4f);
				eyes(x, 1.75 * 1.45, z, 1.45);
			}
			if (m.doorOpen) {
				pillar(m.doorX, 0, m.doorZ - 0.3, 1.6, 40, 0xFFF0C0, 0.7f);
				glow(m.doorX, 1.6, m.doorZ - 0.3, 3f, 0xFFF0C0, 0.7f * pulse);
			}
			float fl = (m.age + partial - m.flareAt) / 12f;
			if (fl < 1f) {
				ring(cx, 0.5, cz, MazeRoom.FLARE_RANGE * fl * 0.8, MazeRoom.FLARE_RANGE * fl, GOLD, 0f, 0.8f * (1 - fl));
			}
		} else if (l instanceof FloorRoom f) {
			for (int i = 0; i < f.tiles.length; i++) {
				float d = f.danger(i);
				if (d > 0f && f.tiles[i].gone < 1f) {
					edge(f.tiles[i], VIOLET, 0.25f + 0.65f * d);
				}
			}
			// the Void under the floor, looking up at him
			double mx = FloorRoom.N, my = -13, e = 1.9;
			double tx = mx + (cx - mx) * 0.5, tz = mx + (cz - mx) * 0.5;
			ring(tx, my, tz, 2, 13, VIOLET, 0.30f, 0f);
			for (int s = -1; s <= 1; s += 2) {
				glow(tx + s * e, my + 0.5, tz, 1.7f, 0xB088FF, 0.8f * pulse);
				glow(tx + s * e, my + 0.6, tz, 0.6f, 0xFFFFFF, 1f);
			}
		} else if (l instanceof FaceRoom f) {
			double x = Mth.lerp(partial, f.pvoidX, f.voidX), z = Mth.lerp(partial, f.pvoidZ, f.voidZ);
			double up = f.open() ? 0.05 : 0.5 + 0.15 * Mth.sin(time * 1.5f);
			float hit = Math.max(0f, 1f - (f.age - f.struckAt) / 9f);
			halo(x, up + 1.6, z, 2.9f, f.open() ? GOLD : VIOLET, 0.45f);
			eyes(x, up + 1.75 * FACE, z, FACE);
			if (f.open() || hit > 0) { // the crack in its chest
				double dx = cx - x, dz = cz - z, d = Math.max(0.1, Math.hypot(dx, dz)), q = 0.26;
				glow(x + dx / d * q, up + 1.15 * FACE, z + dz / d * q, 0.95f + 1.8f * hit, GOLD, 0.85f);
				glow(x + dx / d * q, up + 1.15 * FACE, z + dz / d * q, 0.35f + 0.5f * hit, 0xFFF6D8, 1f);
				if (f.open()) {
					ring(x, 0.05, z, FaceRoom.REACH - 0.25, FaceRoom.REACH, GOLD, 0f, 0.5f * pulse);
				}
			}
			for (FaceRoom.Burst b : f.bursts) {
				if (b.age < b.warn) {
					double r = FaceRoom.BURST_R * (0.4 + 0.6 * Math.min(1f, (b.age + partial) / b.warn));
					ring(b.x, 0.05, b.z, r * 0.82, r, VIOLET, 0.1f, 0.95f);
				}
			}
			for (FaceRoom.Wall w : f.walls) { // the gap's two edges, so it reads from across the floor
				double at = w.at + w.speed * (partial - 1);
				for (int s = -1; s <= 1; s += 2) {
					double p = w.gap + s * FaceRoom.GAP;
					pillar(w.dx * at - w.dz * p, 0, w.dz * at + w.dx * p, 0.35, 5, 0xC090FF, 0.95f);
				}
			}
			ring(0, 0.03, 0, FaceRoom.R - 0.6, FaceRoom.R, VIOLET, 0f, 0.35f);
		}
		// motes of it in the air
		for (int i = 0; i < 90; i++) {
			double a = i * 2.399, r = 1.5 + i % 13 * 0.9;
			double x = cx + Math.cos(a + time * 0.05) * r, z = cz + Math.sin(a + time * 0.05) * r, y = cy - 4 + (i * 0.37 + time * 0.3) % 8;
			glow(x, y, z, 0.035f, i % 3 == 0 ? GOLD : VIOLET, 0.55f);
		}
	}

	/** Behind it, seen from him, so the black shape stands out. */
	private static void halo(double x, double y, double z, float size, int rgb, float a) {
		double dx = x - cx, dz = z - cz, d = Math.max(0.1, Math.hypot(dx, dz));
		glow(x + dx / d * 0.7, y, z + dz / d * 0.7, size, rgb, a);
	}

	private static void eyes(double x, double y, double z, double k) {
		double dx = cx - x, dz = cz - z, d = Math.max(0.1, Math.hypot(dx, dz)), q = 0.27 * k;
		for (int s = -1; s <= 1; s += 2) {
			double ex = x + dx / d * q - dz / d * s * 0.11 * k, ez = z + dz / d * q + dx / d * s * 0.11 * k;
			glow(ex, y, ez, 0.16f * (float) k, 0xC0A0FF, 0.9f);
			glow(ex, y, ez, 0.06f * (float) k, 0xFFFFFF, 1f);
		}
	}

	private static void edge(MindLevel.Box b, int rgb, float a) {
		double x0 = b.x0 + b.ox, x1 = b.x1 + b.ox, z0 = b.z0 + b.oz, z1 = b.z1 + b.oz, y = b.top() + 0.03, e = 0.12;
		flat(x0, z0, x1, z0 + e, y, rgb, a);
		flat(x0, z1 - e, x1, z1, y, rgb, a);
		flat(x0, z0 + e, x0 + e, z1 - e, y, rgb, a);
		flat(x1 - e, z0 + e, x1, z1 - e, y, rgb, a);
	}
}
