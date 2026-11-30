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
 * planets draw the same stars, sun and spheres -- which is what makes the Earth -> space hand-off seamless: both sides call
 * {@link #drawSpaceView} with the same camera position in the space frame ({@link SpaceMath#overworldToSpaceFrame}).
 *
 * <p>Everything is drawn on a sky shell {@link #D} blocks out (inside the far plane at the lowest render distance): a body at
 * distance d with radius R becomes a sphere of radius R*D/d at D, so it grows as you fly at it. Painter's order (far first), no
 * depth writes, back faces skipped per quad. Cheap: a few hundred quads a frame plus two static star buffers.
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

	/** The Earth: a lit sphere with city lights on the night side, turning clouds and a blue atmosphere rim. */
	private static void earth(Matrix4f view, Vec3 cam, float time, Vector3f sun, float alpha) {
		Vec3 d = SpaceMath.EARTH_CENTRE.subtract(cam);
		double dist = d.length();
		if (dist < SpaceMath.EARTH_RADIUS * 1.003) {
			return;
		}
		float k = (float) (D / dist);
		Vector3f c = new Vector3f((float) d.x, (float) d.y, (float) d.z).mul(k);
		float r = (float) (SpaceMath.EARTH_RADIUS * k);
		Vector3f axis = new Vector3f(1f, 0.12f, 0.3f).normalize(); // the equator faces up: the view down is lands and seas, not the ice cap
		float spin = time * 0.00002f;
		// the rim glow behind it
		additive();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.GLOW);
		billboard(view, c, r * 1.22f, 110, 170, 255, (int) (150 * alpha));
		RenderSystem.defaultBlendFunc();
		sphere(view, c, r, SpaceTextures.EARTH, axis, spin, sun, alpha, 48, 24, true);
		additive();
		nightLights(view, c, r, axis, spin, sun, alpha, 48, 24);
		RenderSystem.defaultBlendFunc();
		sphere(view, c, r * 1.004f, SpaceTextures.CLOUDS, axis, spin * 1.6f, sun, alpha * 0.85f, 48, 24, true);
	}

	/** The planets, far to near; a body too small to see as a sphere shows as a coloured point of light. */
	private static void planets(Matrix4f view, Vec3 cam, float time, Vector3f sun, float alpha) {
		long t = (long) time;
		List<SpaceBodies.Body> order = new ArrayList<>(SpaceBodies.ALL);
		order.sort(Comparator.comparingDouble((SpaceBodies.Body b) -> -b.centre(t).distanceToSqr(cam)));
		for (SpaceBodies.Body b : order) {
			Vec3 d = b.centre(t).subtract(cam);
			double dist = d.length();
			if (dist < b.radius() * 1.01) {
				continue;
			}
			float k = (float) (D / dist);
			Vector3f c = new Vector3f((float) d.x, (float) d.y, (float) d.z).mul(k);
			float r = (float) (b.radius() * k);
			ResourceLocation tex = switch (b.kind()) {
				case MOON -> SpaceTextures.MOON;
				case MARS -> SpaceTextures.MARS;
				case GIANT -> SpaceTextures.GIANT;
				case ICY_MOON -> SpaceTextures.ICY;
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
			Vector3f axis = b.kind() == SpaceBodies.Kind.GIANT ? new Vector3f(0, 1, 0) : new Vector3f(0.15f, 1f, 0.05f).normalize();
			float spin = time * (b.kind() == SpaceBodies.Kind.GIANT ? 0.00006f : 0.00002f);
			if (b.kind() == SpaceBodies.Kind.GIANT) {
				float in = (float) (SpaceBodies.RING_INNER * 0.87 * k), out = (float) (SpaceBodies.RING_OUTER * 1.05 * k);
				ring(view, c, in, out, axis, sun, alpha, true);
				sphere(view, c, r, tex, axis, spin, sun, alpha, 40, 20, true);
				ring(view, c, in, out, axis, sun, alpha, false);
			} else {
				sphere(view, c, r, tex, axis, spin, sun, alpha, 32, 16, true);
			}
		}
	}

	// ---------------------------------------------------------------- the planet skies (fixed-direction bodies)

	/** A body hanging in a surface sky in direction {@code dir} with angular radius {@code angle} (radians). */
	public static void fixedBody(Matrix4f view, Vector3f dir, float angle, ResourceLocation tex, Vector3f axis, float spin, Vector3f sun,
			float alpha, boolean earthLights, boolean rings) {
		Vector3f c = new Vector3f(dir).normalize().mul(D);
		float r = (float) (D * Math.sin(angle));
		if (rings) {
			ring(view, c, r * 1.45f, r * 2.25f, axis, sun, alpha, true);
		}
		if (earthLights) {
			additive();
			RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
			RenderSystem.setShaderTexture(0, SpaceTextures.GLOW);
			billboard(view, c, r * 1.25f, 110, 170, 255, (int) (110 * alpha));
			RenderSystem.defaultBlendFunc();
		}
		sphere(view, c, r, tex, axis, spin, sun, alpha, 40, 20, true);
		if (earthLights) {
			additive();
			nightLights(view, c, r, axis, spin, sun, alpha, 40, 20);
			RenderSystem.defaultBlendFunc();
			sphere(view, c, r * 1.006f, SpaceTextures.CLOUDS, axis, spin * 1.6f, sun, alpha * 0.85f, 40, 20, true);
		}
		if (rings) {
			ring(view, c, r * 1.45f, r * 2.25f, axis, sun, alpha, false);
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

	private static Vector3f normal(Vector3f[] b, float u, float v) {
		float th = u * Mth.TWO_PI, ph = v * Mth.PI;
		float sx = Mth.sin(ph) * Mth.cos(th), sy = Mth.cos(ph), sz = Mth.sin(ph) * Mth.sin(th);
		return new Vector3f(b[0]).mul(sx).add(new Vector3f(b[1]).mul(sy)).add(new Vector3f(b[2]).mul(sz));
	}

	private static float light(Vector3f n, Vector3f sun) {
		return Mth.clamp(0.05f + 1.05f * Math.max(0f, n.dot(sun) + 0.08f), 0.05f, 1f);
	}

	/** A textured sphere lit by {@code sun}, front faces only. */
	public static void sphere(Matrix4f view, Vector3f c, float radius, ResourceLocation tex, Vector3f axis, float spin, Vector3f sun, float alpha,
			int lon, int lat, boolean lit) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, tex);
		Vector3f[] b = basis(axis);
		int al = (int) (Mth.clamp(alpha, 0f, 1f) * 255);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		float[][] q = new float[4][2];
		for (int i = 0; i < lon; i++) {
			for (int j = 0; j < lat; j++) {
				Vector3f nc = normal(b, (i + 0.5f) / lon, (j + 0.5f) / lat);
				Vector3f pc = new Vector3f(nc).mul(radius).add(c);
				if (nc.dot(pc) > 0) {
					continue; // faces away
				}
				q[0][0] = i; q[0][1] = j; q[1][0] = i + 1; q[1][1] = j; q[2][0] = i + 1; q[2][1] = j + 1; q[3][0] = i; q[3][1] = j + 1;
				for (float[] v : q) {
					Vector3f n = normal(b, v[0] / lon, v[1] / lat);
					int s = lit ? (int) (light(n, sun) * 255) : 255;
					bb.addVertex(view, c.x + n.x * radius, c.y + n.y * radius, c.z + n.z * radius).setUv(v[0] / lon + spin, v[1] / lat).setColor(s, s, s, al);
				}
			}
		}
		draw(bb);
	}

	/** The Earth's city lights, strongest where the surface is darkest (drawn additively). */
	private static void nightLights(Matrix4f view, Vector3f c, float radius, Vector3f axis, float spin, Vector3f sun, float alpha, int lon, int lat) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, SpaceTextures.EARTH_NIGHT);
		Vector3f[] b = basis(axis);
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int i = 0; i < lon; i++) {
			for (int j = 0; j < lat; j++) {
				Vector3f nc = normal(b, (i + 0.5f) / lon, (j + 0.5f) / lat);
				Vector3f pc = new Vector3f(nc).mul(radius).add(c);
				if (nc.dot(pc) > 0 || nc.dot(sun) > 0.25f) {
					continue;
				}
				float[][] q = { { i, j }, { i + 1, j }, { i + 1, j + 1 }, { i, j + 1 } };
				for (float[] v : q) {
					Vector3f n = normal(b, v[0] / lon, v[1] / lat);
					float dark = Mth.clamp(-n.dot(sun) * 3f + 0.2f, 0f, 1f);
					int a = (int) (dark * alpha * 255);
					bb.addVertex(view, c.x + n.x * radius * 1.001f, c.y + n.y * radius * 1.001f, c.z + n.z * radius * 1.001f)
							.setUv(v[0] / lon + spin, v[1] / lat).setColor(255, 255, 255, a);
				}
			}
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
