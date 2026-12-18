package com.projecthero.mod.client.space;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceMath;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.17.7 space travel: the one sky renderer every space view shares, so the overworld above Y 320, space itself and the three
 * planets draw the same stars, sun and cubes -- which is what makes the Earth -> space hand-off seamless: both sides call
 * {@link #drawSpaceView} with the same camera position in the space frame ({@link SpaceMath#overworldToSpaceFrame}).
 *
 * <p>Everything is drawn on a sky shell {@link #D} blocks out (inside the far plane at the lowest render distance): a body at
 * distance d with half-size R becomes a cube of half-size R*D/d at D, so it grows as you fly at it. Painter's order (far first),
 * no depth writes, back faces skipped per face. Cheap: a few dozen quads a frame plus two static star buffers.
 *
 * <p>v0.17.7 (user: "make the planets cubes please"): every body is a Minecraft-style cube -- pixel-textured faces from a 3 x 2
 * atlas ({@link SpaceTextures#FACES}), each face lit flat by the sun (day side, night side, block-style face shading), turning
 * slowly about the vertical axis with the same spin the server uses for the landing cubes ({@link SpaceBodies#spin}). The Earth
 * keeps its city lights on night faces, blocky clouds drifting over a slightly bigger cube and a cube-shaped atmosphere glow; the
 * giant keeps its flat ring.
 */
public final class SpaceSky {
	/** The sky shell's radius. */
	public static final float D = 60f;
	private static VertexBuffer stars, brightStars;

	/** The layers' strengths (0..1) and the dome colour. */
	public record Layers(float dome, float r, float g, float b, float stars, float milkyWay, float sun, float earth, float planets) {
		public static final Layers SPACE = new Layers(1, 0, 0, 0.004f, 1, 1, 1, 1, 1);
	}

	private SpaceSky() {
	}

	/** The sun's direction for a vanilla time of day (0 = noon overhead), the same path vanilla's sun takes. */
	public static Vector3f sunDir(float timeOfDay) {
		float a = timeOfDay * Mth.TWO_PI;
		return new Vector3f(-Mth.sin(a), Mth.cos(a), 0.05f).normalize();
	}

	// ---------------------------------------------------------------- state

	public static void begin() {
		SpaceTextures.ensure();
		ensureStars();
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
	}

	public static void end() {
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}

	private static void additive() {
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
	}

	private static void draw(BufferBuilder bb) {
		MeshData data = bb.build();
		if (data != null) {
			BufferUploader.drawWithShader(data);
		}
	}

	// ---------------------------------------------------------------- the space view

	/**
	 * The whole space sky for a camera at {@code cam} (space frame): dome, Milky Way, stars, sun, the Earth below and the planets,
	 * each layer at its strength in {@code l}. {@code time} = game time + partial tick (the Moon's orbit, spins).
	 */
	public static void drawSpaceView(Matrix4f view, Matrix4f proj, Vec3 cam, float time, Vector3f sun, Layers l) {
		begin();
		if (l.dome > 0.001f) {
			dome(view, l.r, l.g, l.b, l.dome, l.r, l.g, l.b, l.dome);
		}
		backdrop(view, proj, time, l.stars, l.milkyWay);
		if (l.sun > 0.001f) {
			sun(view, sun, 7f, 26f, 1f, 1f, 1f, l.sun);
		}
		if (l.earth > 0.001f) {
			earth(view, cam, time, sun, l.earth);
		}
		if (l.planets > 0.001f) {
			planets(view, cam, time, sun, l.planets);
		}
		end();
	}

	/** The Milky Way and the stars at their strengths (already inside begin/end). */
	public static void backdrop(Matrix4f view, Matrix4f proj, float time, float starAlpha, float milky) {
		if (milky > 0.001f) {
			additive();
			RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
			RenderSystem.setShaderTexture(0, SpaceTextures.MILKY_WAY);
			band(view, new Vector3f(0.42f, 0.35f, 0.84f).normalize(), 16f, milky * 0.28f);
			RenderSystem.defaultBlendFunc();
		}
		if (starAlpha > 0.001f) {
			RenderSystem.setShaderColor(1f, 1f, 1f, starAlpha);
			stars.bind();
			stars.drawWithShader(view, proj, GameRenderer.getPositionColorShader());
			RenderSystem.setShaderColor(1f, 1f, 1f, starAlpha * (0.75f + 0.25f * Mth.sin(time * 0.05f)));
			brightStars.bind();
			brightStars.drawWithShader(view, proj, GameRenderer.getPositionColorShader());
			VertexBuffer.unbind();
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		}
	}

/** The Earth: a lit cube with city lights on its night faces, drifting clouds and a blue glow shell round its edges. */
	private static void earth(Matrix4f view, Vec3 cam, float time, Vector3f sun, float alpha) {
		Vec3 d = SpaceMath.EARTH_CENTRE.subtract(cam);
		double ang = (time % SpaceMath.EARTH_SPIN_PERIOD) / SpaceMath.EARTH_SPIN_PERIOD * Math.PI * 2;
		if (SpaceBodies.cubeNorm(SpaceBodies.local(d.scale(-1), ang)) < SpaceMath.EARTH_HALF * GLOW_SCALE) {
			return; // inside the glow shell: only ever below the overworld's sky band, where the Earth layer is off anyway
		}
		float k = (float) (D / d.length());
		Box b = upright(new Vector3f((float) d.x, (float) d.y, (float) d.z).mul(k), (float) (SpaceMath.EARTH_HALF * k), ang);
		additive();
		glowShell(view, b, 110, 170, 255, alpha * 0.8f);
		RenderSystem.defaultBlendFunc();
		cube(view, b, SpaceTextures.EARTH, sun, alpha);
		additive();
		nightLights(view, b, sun, alpha);
		RenderSystem.defaultBlendFunc();
		clouds(view, b, sun, (time % 200_000f) * 0.00003f, alpha * 0.85f);
	}

	/** The planets, far to near; a body too small to see as a cube shows as a coloured point of light. */
	private static void planets(Matrix4f view, Vec3 cam, float time, Vector3f sun, float alpha) {
		long t = (long) time;
		List<SpaceBodies.Body> order = new ArrayList<>(SpaceBodies.present()); // v0.18.7 ReleaseGate
		order.sort(Comparator.comparingDouble((SpaceBodies.Body b) -> -b.centre(t).distanceToSqr(cam)));
		for (SpaceBodies.Body b : order) {
			Vec3 d = b.centre(t).subtract(cam);
			double ang = SpaceBodies.spin(b.kind(), time);
			if (SpaceBodies.cubeNorm(SpaceBodies.local(d.scale(-1), ang)) < b.radius() * 1.01) {
				continue;
			}
			double dist = d.length();
			float k = (float) (D / dist);
			Vector3f c = new Vector3f((float) d.x, (float) d.y, (float) d.z).mul(k);
			float r = (float) (b.radius() * k);
			ResourceLocation tex = switch (b.kind()) {
				case MOON -> SpaceTextures.MOON;
				case MARS -> SpaceTextures.MARS;
				case GIANT -> SpaceTextures.GIANT;
				case ICY_MOON -> SpaceTextures.ICY;
				case VILTRUM -> SpaceTextures.VILTRUM;
			};
			if (r < 0.35f) {
				int col = b.colour();
				additive();
				RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
				RenderSystem.setShaderTexture(0, SpaceTextures.GLOW);
				billboard(view, c, 0.9f, col >> 16 & 255, col >> 8 & 255, col & 255, (int) (230 * alpha));
				RenderSystem.defaultBlendFunc();
				continue;
			}
			Box box = upright(c, r, ang);
			if (b.kind() == SpaceBodies.Kind.GIANT) {
				// the cube's corners reach r * 1.41 in the ring plane, inside the drawn ring's inner edge (630 vs 594)
				float in = (float) (SpaceBodies.RING_INNER * 0.9 * k), out = (float) (SpaceBodies.RING_OUTER * 1.05 * k);
				ring(view, c, in, out, box.ey, sun, alpha, true);
				cube(view, box, tex, sun, alpha);
				ring(view, c, in, out, box.ey, sun, alpha, false);
			} else {
				cube(view, box, tex, sun, alpha);
			}
		}
	}

	// ---------------------------------------------------------------- the planet skies (fixed-direction bodies)

/**
	 * A body hanging in a surface sky in direction {@code dir} with angular size {@code angle} (radians): a cube whose top is
	 * tipped toward you so you see its top and the sides turning past (the day/night line between lit and dark faces is the
	 * phase). {@code spin} is in turns about its up axis.
	 */
	public static void fixedBody(Matrix4f view, Vector3f dir, float angle, ResourceLocation tex, float spin, Vector3f sun, float alpha,
			boolean earthLights, boolean rings) {
		float h = (float) (D * Math.sin(angle)) * 0.82f; // a cube reads bigger than a ball of the same width
		Box b = tipped(dir, D, h, spin);
		Vector3f c = b.c(), ey = b.ey();
		if (rings) {
			ring(view, c, h * 1.55f, h * 2.35f, ey, sun, alpha, true);
		}
		if (earthLights) {
			additive();
			glowShell(view, b, 110, 170, 255, alpha * 0.7f);
			RenderSystem.defaultBlendFunc();
		}
		cube(view, b, tex, sun, alpha);
		if (earthLights) {
			additive();
			nightLights(view, b, sun, alpha);
			RenderSystem.defaultBlendFunc();
			clouds(view, b, sun, spin * 3f, alpha * 0.85f);
		}
		if (rings) {
			ring(view, c, h * 1.55f, h * 2.35f, ey, sun, alpha, false);
		}
	}

	/** The sun: a hard disc of {@code size} and a glare halo of {@code halo}, tinted. */
	public static void sun(Matrix4f view, Vector3f dir, float size, float halo, float r, float g, float b, float alpha) {
		Vector3f c = new Vector3f(dir).normalize().mul(D);
		additive();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.GLOW);
		billboard(view, c, halo, (int) (255 * r), (int) (240 * g), (int) (215 * b), (int) (170 * alpha));
		billboard(view, c, size * 1.8f, 255, 255, 255, (int) (200 * alpha));
		RenderSystem.setShaderTexture(0, SpaceTextures.DISC);
		billboard(view, c, size * 0.5f, 255, 255, 255, (int) (255 * alpha));
		RenderSystem.defaultBlendFunc();
	}

	/** A sky dome: {@code top} colour overhead, {@code horizon} colour round the horizon and below. */
	public static void dome(Matrix4f view, float tr, float tg, float tb, float ta, float hr, float hg, float hb, float ha) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		int n = 32;
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
		bb.addVertex(view, 0, D, 0).setColor(tr, tg, tb, ta);
		for (int i = 0; i <= n; i++) {
			float a = -i * Mth.TWO_PI / n;
			bb.addVertex(view, Mth.cos(a) * D, 0, Mth.sin(a) * D).setColor(hr, hg, hb, ha);
		}
		draw(bb);
		bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
		bb.addVertex(view, 0, -D, 0).setColor(hr, hg, hb, ha);
		for (int i = 0; i <= n; i++) {
			float a = i * Mth.TWO_PI / n;
			bb.addVertex(view, Mth.cos(a) * D, 0, Mth.sin(a) * D).setColor(hr, hg, hb, ha);
		}
		draw(bb);
	}

	// ---------------------------------------------------------------- primitives

	/** A great-circle band round the sky, perpendicular to {@code normal}, {@code width} tall at the shell. */
	private static void band(Matrix4f view, Vector3f normal, float width, float alpha) {
		Vector3f e1 = new Vector3f(normal).cross(new Vector3f(0, 1, 0));
		if (e1.lengthSquared() < 1e-4f) {
			e1.set(1, 0, 0);
		}
		e1.normalize();
		Vector3f e2 = new Vector3f(normal).cross(e1).normalize();
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		int seg = 48;
		int a = (int) (alpha * 255);
		for (int i = 0; i < seg; i++) {
			float t0 = i * Mth.TWO_PI / seg, t1 = (i + 1) * Mth.TWO_PI / seg;
			Vector3f p0 = new Vector3f(e1).mul(Mth.cos(t0)).add(new Vector3f(e2).mul(Mth.sin(t0))).mul(D);
			Vector3f p1 = new Vector3f(e1).mul(Mth.cos(t1)).add(new Vector3f(e2).mul(Mth.sin(t1))).mul(D);
			Vector3f off = new Vector3f(normal).mul(width);
			float u0 = i / (float) seg, u1 = (i + 1) / (float) seg;
			bb.addVertex(view, p0.x - off.x, p0.y - off.y, p0.z - off.z).setUv(u0 * 2, 0).setColor(255, 255, 255, a);
			bb.addVertex(view, p1.x - off.x, p1.y - off.y, p1.z - off.z).setUv(u1 * 2, 0).setColor(255, 255, 255, a);
			bb.addVertex(view, p1.x + off.x, p1.y + off.y, p1.z + off.z).setUv(u1 * 2, 1).setColor(255, 255, 255, a);
			bb.addVertex(view, p0.x + off.x, p0.y + off.y, p0.z + off.z).setUv(u0 * 2, 1).setColor(255, 255, 255, a);
		}
		draw(bb);
	}

	/** A camera-facing square of half-size {@code size} centred at {@code c}. */
	public static void billboard(Matrix4f view, Vector3f c, float size, int r, int g, int b, int a) {
		Vector3f dir = new Vector3f(c).normalize();
		Vector3f up = Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f right = new Vector3f(dir).cross(up).normalize().mul(size);
		Vector3f up2 = new Vector3f(right).cross(dir).normalize().mul(size);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		bb.addVertex(view, c.x - right.x - up2.x, c.y - right.y - up2.y, c.z - right.z - up2.z).setUv(0, 0).setColor(r, g, b, Mth.clamp(a, 0, 255));
		bb.addVertex(view, c.x + right.x - up2.x, c.y + right.y - up2.y, c.z + right.z - up2.z).setUv(1, 0).setColor(r, g, b, Mth.clamp(a, 0, 255));
		bb.addVertex(view, c.x + right.x + up2.x, c.y + right.y + up2.y, c.z + right.z + up2.z).setUv(1, 1).setColor(r, g, b, Mth.clamp(a, 0, 255));
		bb.addVertex(view, c.x - right.x + up2.x, c.y - right.y + up2.y, c.z - right.z + up2.z).setUv(0, 1).setColor(r, g, b, Mth.clamp(a, 0, 255));
		draw(bb);
	}

private static Vector3f[] basis(Vector3f axis) {
		Vector3f ax = new Vector3f(axis).normalize();
		Vector3f ref = Math.abs(ax.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
		Vector3f e1 = new Vector3f(ax).cross(ref).normalize();
		Vector3f e2 = new Vector3f(ax).cross(e1).normalize();
		return new Vector3f[] { e1, ax, e2 };
	}

	// ---------------------------------------------------------------- cubes

	/** The atmosphere glow shell's size against its planet (matches {@code SpaceTextures.frame}). */
	private static final float GLOW_SCALE = 1.15f;
	/** Block-style face shading in the cube's frame, {@link SpaceTextures#FACES} order: sides 0.6 / 0.8, top 1, bottom 0.5. */
	private static final float[] FACE_SHADE = { 0.6f, 0.6f, 1f, 0.5f, 0.8f, 0.8f };
	/** Keeps nearest-filtered atlas faces from picking up their neighbours' edge texels. */
	private static final float INSET = 0.002f;

	/**
	 * A cube {@code dist} out along {@code dir} with half-size {@code h}, its top tipped toward the viewer so the top and the
	 * sides show, turned {@code spin} turns about its up axis. Also the Galactus orbit's Earth.
	 */
	public static Box tipped(Vector3f dir, float dist, float h, float spin) {
		Vector3f n = new Vector3f(dir).normalize();
		Vector3f c = new Vector3f(n).mul(dist);
		Vector3f up = new Vector3f(0, 1, 0).sub(new Vector3f(n).mul(n.y));
		if (up.lengthSquared() < 1e-4f) {
			up.set(1, 0, 0);
		}
		Vector3f ey = up.normalize().add(new Vector3f(n).mul(-0.6f)).normalize();
		Vector3f ex0 = new Vector3f(n).cross(ey).normalize();
		Vector3f ez0 = new Vector3f(ex0).cross(ey).normalize();
		float a = (spin % 1f) * Mth.TWO_PI, co = Mth.cos(a), si = Mth.sin(a);
		Vector3f ex = new Vector3f(ex0).mul(co).add(new Vector3f(ez0).mul(si));
		Vector3f ez = new Vector3f(ez0).mul(co).sub(new Vector3f(ex0).mul(si));
		return new Box(c, h, ex, ey, ez);
	}

	/** A cube on the sky shell: centre, half-size and its three unit axes in view space. */
	public record Box(Vector3f c, float h, Vector3f ex, Vector3f ey, Vector3f ez) {
		Vector3f axis(int[] f, int o) {
			return new Vector3f(ex).mul(f[o]).add(new Vector3f(ey).mul(f[o + 1])).add(new Vector3f(ez).mul(f[o + 2]));
		}

		/** Whether the face with outward normal {@code n} faces the camera (at the origin). */
		boolean shows(Vector3f n) {
			return n.dot(new Vector3f(n).mul(h).add(c)) < 0;
		}
	}

	/** A cube upright in space and turned {@code angle} about Y -- the axes {@link SpaceBodies#local} uses. */
	private static Box upright(Vector3f c, float h, double angle) {
		float co = (float) Math.cos(angle), si = (float) Math.sin(angle);
		return new Box(c, h, new Vector3f(co, 0, -si), new Vector3f(0, 1, 0), new Vector3f(si, 0, co));
	}

	/** A face's brightness: sunlit or night side (flat over the face), times the block-style face shade. */
	private static float faceLight(int f, Vector3f n, Vector3f sun) {
		float lit = Mth.clamp(0.17f + 0.9f * Math.max(0f, n.dot(sun) + 0.1f), 0.17f, 1f); // night faces keep a dim glow so the texture still reads
		return lit * (0.72f + 0.28f * FACE_SHADE[f]);
	}

	/** One face of {@code b} as a quad, grown by {@code scale}; uv rectangle (u0, v0)-(u1, v1) with v0 along the face's top. */
	private static void face(BufferBuilder bb, Matrix4f view, Box b, Vector3f n, Vector3f u, Vector3f v, float scale, float u0, float v0,
			float u1, float v1, int r, int g, int bl, int a) {
		float h = b.h * scale;
		corner(bb, view, b, n, u, v, h, -1, -1).setUv(u0, v1).setColor(r, g, bl, a);
		corner(bb, view, b, n, u, v, h, 1, -1).setUv(u1, v1).setColor(r, g, bl, a);
		corner(bb, view, b, n, u, v, h, 1, 1).setUv(u1, v0).setColor(r, g, bl, a);
		corner(bb, view, b, n, u, v, h, -1, 1).setUv(u0, v0).setColor(r, g, bl, a);
	}

	private static com.mojang.blaze3d.vertex.VertexConsumer corner(BufferBuilder bb, Matrix4f view, Box b, Vector3f n, Vector3f u, Vector3f v,
			float h, float s, float t) {
		return bb.addVertex(view, b.c.x + (n.x + s * u.x + t * v.x) * h, b.c.y + (n.y + s * u.y + t * v.y) * h,
				b.c.z + (n.z + s * u.z + t * v.z) * h);
	}

	/** The atlas rectangle of face {@code f}: {u0, v0, u1, v1}. */
	private static float[] atlasRect(int f) {
		float u0 = (f % 3) / 3f, v0 = (f / 3) / 2f;
		return new float[] { u0 + INSET, v0 + INSET, u0 + 1 / 3f - INSET, v0 + 0.5f - INSET };
	}

	/** A pixel-textured cube (an atlas in {@link SpaceTextures#FACES} order), each face lit flat by {@code sun}, front faces only. */
	public static void cube(Matrix4f view, Box b, ResourceLocation atlas, Vector3f sun, float alpha) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, atlas);
		int al = (int) (Mth.clamp(alpha, 0f, 1f) * 255);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int f = 0; f < 6; f++) {
			int[] F = SpaceTextures.FACES[f];
			Vector3f n = b.axis(F, 0);
			if (!b.shows(n)) {
				continue;
			}
			float[] uv = atlasRect(f);
			int s = (int) (faceLight(f, n, sun) * 255);
			face(bb, view, b, n, b.axis(F, 3), b.axis(F, 6), 1f, uv[0], uv[1], uv[2], uv[3], s, s, s, al);
		}
		draw(bb);
	}

	/** The Earth's city lights on its night faces (drawn additively), strongest on the faces turned furthest from the sun. */
	private static void nightLights(Matrix4f view, Box b, Vector3f sun, float alpha) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.EARTH_NIGHT);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int f = 0; f < 6; f++) {
			int[] F = SpaceTextures.FACES[f];
			Vector3f n = b.axis(F, 0);
			float dark = Mth.clamp(-n.dot(sun) * 3f + 0.2f, 0f, 1f);
			if (!b.shows(n) || dark < 0.01f) {
				continue;
			}
			float[] uv = atlasRect(f);
			face(bb, view, b, n, b.axis(F, 3), b.axis(F, 6), 1.0005f, uv[0], uv[1], uv[2], uv[3], 255, 255, 255, (int) (dark * alpha * 255));
		}
		draw(bb);
	}

	/** Blocky clouds over a slightly bigger cube, the tile drifting across every face by {@code scroll}. */
	public static void clouds(Matrix4f view, Box b, Vector3f sun, float scroll, float alpha) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.CLOUDS);
		int al = (int) (Mth.clamp(alpha, 0f, 1f) * 255);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int f = 0; f < 6; f++) {
			int[] F = SpaceTextures.FACES[f];
			Vector3f n = b.axis(F, 0);
			if (!b.shows(n)) {
				continue;
			}
			int s = (int) (Math.max(0.1f, faceLight(f, n, sun)) * 255);
			float off = f * 0.37f; // each face starts at a different spot in the tile
			face(bb, view, b, n, b.axis(F, 3), b.axis(F, 6), 1.004f, scroll + off, off, scroll + off + 2, off + 2, s, s, s, al);
		}
		draw(bb);
	}

	/** The cube-shaped atmosphere: a bigger shell whose faces glow along the planet's edges (all faces, drawn additively, behind). */
	public static void glowShell(Matrix4f view, Box b, int r, int g, int bl, float alpha) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.FRAME);
		int al = (int) (Mth.clamp(alpha, 0f, 1f) * 255);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int f = 0; f < 6; f++) {
			int[] F = SpaceTextures.FACES[f];
			face(bb, view, b, b.axis(F, 0), b.axis(F, 3), b.axis(F, 6), GLOW_SCALE, 0, 0, 1, 1, r, g, bl, al);
		}
		draw(bb);
	}

	/** A ring disc round {@code c} in the plane normal to {@code axis}: the half behind the planet ({@code far}) or in front. */
	private static void ring(Matrix4f view, Vector3f c, float inner, float outer, Vector3f axis, Vector3f sun, float alpha, boolean far) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.RING);
		Vector3f[] b = basis(axis);
		int seg = 64;
		float lightSide = Mth.clamp(0.35f + 0.65f * Math.abs(new Vector3f(b[1]).dot(sun)), 0.3f, 1f);
		int s = (int) (lightSide * 255);
		int al = (int) (alpha * 255);
		float cd = c.length();
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int i = 0; i < seg; i++) {
			float t0 = i * Mth.TWO_PI / seg, t1 = (i + 1) * Mth.TWO_PI / seg, tm = (t0 + t1) / 2;
			Vector3f mid = new Vector3f(b[0]).mul(Mth.cos(tm)).add(new Vector3f(b[2]).mul(Mth.sin(tm))).mul((inner + outer) / 2).add(c);
			boolean isFar = mid.length() > cd;
			if (isFar != far) {
				continue;
			}
			Vector3f d0 = new Vector3f(b[0]).mul(Mth.cos(t0)).add(new Vector3f(b[2]).mul(Mth.sin(t0)));
			Vector3f d1 = new Vector3f(b[0]).mul(Mth.cos(t1)).add(new Vector3f(b[2]).mul(Mth.sin(t1)));
			bb.addVertex(view, c.x + d0.x * inner, c.y + d0.y * inner, c.z + d0.z * inner).setUv(0, 0).setColor(s, s, s, al);
			bb.addVertex(view, c.x + d0.x * outer, c.y + d0.y * outer, c.z + d0.z * outer).setUv(1, 0).setColor(s, s, s, al);
			bb.addVertex(view, c.x + d1.x * outer, c.y + d1.y * outer, c.z + d1.z * outer).setUv(1, 1).setColor(s, s, s, al);
			bb.addVertex(view, c.x + d1.x * inner, c.y + d1.y * inner, c.z + d1.z * inner).setUv(0, 1).setColor(s, s, s, al);
		}
		draw(bb);
	}

	// ---------------------------------------------------------------- stars

	private static void ensureStars() {
		if (stars != null) {
			return;
		}
		stars = starBuffer(5200, 0.035f, 0.1f, 7071L, false);
		brightStars = starBuffer(320, 0.09f, 0.16f, 7072L, true);
	}

	private static VertexBuffer starBuffer(int count, float minSize, float maxSize, long seed, boolean bright) {
		RandomSource r = RandomSource.create(seed);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		Vector3f mw = new Vector3f(0.42f, 0.35f, 0.84f).normalize();
		for (int i = 0; i < count; i++) {
			float x = r.nextFloat() * 2 - 1, y = r.nextFloat() * 2 - 1, z = r.nextFloat() * 2 - 1;
			float l = x * x + y * y + z * z;
			if (l < 0.01f || l > 1f) {
				i--;
				continue;
			}
			Vector3f d = new Vector3f(x, y, z).normalize();
			// denser along the Milky Way
			if (!bright && Math.abs(d.dot(mw)) > 0.3f && r.nextFloat() < 0.45f) {
				continue;
			}
			float s = minSize + r.nextFloat() * (maxSize - minSize);
			Vector3f c = new Vector3f(d).mul(D - 1);
			Vector3f up = Math.abs(d.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
			Vector3f a = new Vector3f(d).cross(up).normalize().mul(s);
			Vector3f b = new Vector3f(a).cross(d).normalize().mul(s);
			float tint = r.nextFloat();
			int cr = 240, cg = 240, cb = 255;
			if (tint < 0.15f) {
				cr = 170; cg = 200; cb = 255;
			} else if (tint < 0.27f) {
				cr = 255; cg = 214; cb = 170;
			}
			int al = bright ? 255 : 110 + r.nextInt(145);
			bb.addVertex(c.x - a.x - b.x, c.y - a.y - b.y, c.z - a.z - b.z).setColor(cr, cg, cb, al);
			bb.addVertex(c.x + a.x - b.x, c.y + a.y - b.y, c.z + a.z - b.z).setColor(cr, cg, cb, al);
			bb.addVertex(c.x + a.x + b.x, c.y + a.y + b.y, c.z + a.z + b.z).setColor(cr, cg, cb, al);
			bb.addVertex(c.x - a.x + b.x, c.y - a.y + b.y, c.z - a.z + b.z).setColor(cr, cg, cb, al);
		}
		VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
		vb.bind();
		vb.upload(bb.buildOrThrow());
		VertexBuffer.unbind();
		return vb;
	}
}
