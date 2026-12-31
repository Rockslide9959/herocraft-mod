package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.hold.HoldPayloads;
import com.projecthero.mod.shangchi.RingSky;
import com.projecthero.mod.shangchi.rings.RingPaths;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): Shang-Chi's Ten Rings as gigantic circles against the other Earth: five from each arm, turning in opposite directions, faster the
 * harder it pushes back. The only place where they are wider than a block (his own exception).
 *
 * <p>Drawn with the sky, right after the ground overhead and measured like it: so high over whoever looks, but over the place where he stands. Hills,
 * houses and clouds lie in front, no render distance cuts them off, and everybody in his world is told of them ({@link HoldPayloads.Sky}), however
 * far away. Four small meshes made once; a ring is two of them, about thirty draw calls for all.
 */
public final class SkyRings {
	private static final int N = 10, SEG = 96;
	/** Ticks they take to grow. */
	private static final float GROWS = 36;
	private static final ResourceLocation METAL = ProjectHeroMod.id("textures/entity/shangchi/ring_metal.png");

	private static final class Up {
		Vec3 at;
		int colour;
		long since;
		float want, push, grown;
		/** Game time at which they were let go, or -1; and how big they were then. */
		double end = -1, last = -1;
		float endGrown;
		double heard;
		final double[] turn = new double[N];
	}

	private static final Map<UUID, Up> UPS = new HashMap<>();
	private static ClientLevel in;
	private static VertexBuffer metal, glow, disc, wave;

	private SkyRings() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(HoldPayloads.Sky.TYPE, (m, c) -> c.client().execute(() -> accept(m)));
	}

	static void clear() {
		UPS.clear();
		in = null;
	}

	private static void accept(HoldPayloads.Sky m) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		if (in != level) {
			UPS.clear();
			in = level;
		}
		Up u = UPS.get(m.who());
		if (!m.up()) {
			if (u != null && u.end < 0) {
				u.end = level.getGameTime();
				u.endGrown = u.grown;
			}
			return;
		}
		if (u == null || u.end >= 0 || u.since != m.since() && Math.abs(u.since - m.since()) > 40) {
			u = new Up();
			u.push = m.push();
			UPS.put(m.who(), u);
		}
		u.since = u.last < 0 ? m.since() : u.since;
		u.at = m.at();
		u.colour = m.colour();
		u.want = m.push();
		u.heard = level.getGameTime();
	}

	/** How hard the other Earth pushes back on him, 0 to 1: his arms shake with it. */
	static float push(Player p) {
		Up u = UPS.get(p.getUUID());
		return u == null ? 0 : u.push;
	}

	private static float ease(float k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	// ================================================================ one frame

	/** {@code away}: how high the ground overhead hangs over the eye. {@code day}: 0 deep night, 1 noon. */
	public static void draw(WorldRenderContext ctx, float away, float day, float rain, float partial) {
		ClientLevel level = ctx.world();
		if (UPS.isEmpty() || level == null) {
			return;
		}
		if (level != in) {
			clear();
			return;
		}
		if (metal == null) {
			make();
		}
		double now = level.getGameTime() + (double) partial;
		Vec3 eye = ctx.camera().getPosition();
		away = Mth.clamp(away, 20, 150);
		var view = RenderSystem.getModelViewStack();
		view.pushMatrix();
		view.set(ctx.positionMatrix());
		RenderSystem.applyModelViewMatrix();
		Matrix4f was = RenderSystem.getProjectionMatrix();
		RenderSystem.setProjectionMatrix(ctx.projectionMatrix(), RenderSystem.getVertexSorting());
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		for (Iterator<Map.Entry<UUID, Up>> it = UPS.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Up u = e.getValue();
			if (u.end >= 0 && now - u.end > RingSky.SHRINK || now - u.heard > 120) {
				it.remove();
				continue;
			}
			one(ctx, new Matrix4f(view), level.getPlayerByUUID(e.getKey()), u, eye, now, away, day, rain, partial);
		}
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.defaultBlendFunc();
		RenderSystem.depthMask(true);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX); // the world lies in front of all of it
		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.setProjectionMatrix(was, RenderSystem.getVertexSorting());
		view.popMatrix();
		RenderSystem.applyModelViewMatrix();
	}

	private static void one(WorldRenderContext ctx, Matrix4f view, Player p, Up u, Vec3 eye, double now, float away, float day, float rain, float partial) {
		float dt = u.last < 0 ? 0 : (float) Mth.clamp(now - u.last, 0, 5);
		u.last = now;
		u.push += (u.want - u.push) * (1 - (float) Math.exp(-dt * .06f));
		float age = (float) (now - u.since), k;
		if (u.end >= 0) {
			k = u.endGrown * (1 - ease((float) (now - u.end) / RingSky.SHRINK));
		} else {
			k = u.grown = ease((age - RingSky.GROW + 1) / GROWS);
		}
		float push = u.push, big = 34 + .25f * away, top = away - Math.min(22, away * .38f), low = (float) (u.at.y + RingSky.UP - eye.y);
		float x = (float) (u.at.x - eye.x), z = (float) (u.at.z - eye.z), dist = Mth.sqrt(x * x + z * z + top * top);
		float seen = (float) Math.exp(-dist / 600) * (1 - rain * .35f), fit = Math.min(1, Math.max(64, Minecraft.getInstance().gameRenderer.getDepthFar()) * .9f / (dist + big * 1.3f));
		Matrix4f proj = ctx.projectionMatrix();
		RingInk ink = RingInk.of(u.colour);
		float full = Mth.clamp((k - .72f) / .28f, 0, 1), beat = .5f + .5f * Mth.sin((float) now * (.35f + push * .5f));

		// the light they throw on the ground overhead, and the pressure going up to it
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.depthMask(false);
		if (full > 0) {
			tint(ink, .55f, full * seen * (.42f + .22f * push + .12f * beat * push));
			mesh(disc, place(view, x, away - 1.5f, z, fit).scale(big * 1.3f), proj, GameRenderer.getPositionColorShader());
			for (int j = 0; j < 3; j++) {
				float f = (float) Mth.frac(now * (.014 + .02 * push) + j / 3.0);
				tint(ink, .75f, full * seen * Mth.sin(Mth.PI * f) * (.4f + .4f * push));
				mesh(wave, place(view, x, Mth.lerp(f, top + 1, away - 2), z, fit).scale(big * (.45f + .62f * f)), proj, GameRenderer.getPositionColorShader());
			}
		}
		// dull metal by day, never quite dark: they glow
		float lit = Math.max(.42f, Mth.lerp(day, .34f, .95f)), warm = .1f + .3f * push;
		int hot = ink.at(.62f, 1);
		float mr = Mth.lerp(warm, lit, (hot >> 16 & 255) / 255f), mg = Mth.lerp(warm, lit, (hot >> 8 & 255) / 255f), mb = Mth.lerp(warm, lit, (hot & 255) / 255f);
		ShaderInstance textured = GameRenderer.getPositionTexColorShader();
		Matrix4f[] at = new Matrix4f[N];
		for (int i = 0; i < N && k > .001f; i++) {
			float part = i / (N - 1f), wide = big * (.28f + .72f * part);
			boolean right = i % 2 == 0;
			u.turn[i] += dt * (right ? 1 : -1) * (.02 + .09 * push) * (1.35 - .07 * i);
			// each grows out of its own little ring
			Vec3 small = RingPaths.sky(Vec3.ZERO, i);
			float r = (float) Math.exp(Mth.lerp(k, Math.log(.4f), Math.log(wide))), home = 1 - ease(k * 2.2f), up = (float) Math.pow(k, 1.4);
			float shake = (.004f + .022f * push) * full, t = (float) now;
			float y = Mth.lerp(up, low, top - (1 - part) * big * .17f) + full * push * .5f * Mth.sin(t * 1.9f + i * 2.1f);
			at[i] = place(view, x + (float) small.x * home, y, z + (float) small.z * home, fit).rotateX(shake * Mth.sin(t * .9f + i * 1.7f) + .03f * Mth.sin(t * .05f + i))
					.rotateZ(shake * Mth.sin(t * 1.1f + i * 2.9f) + .03f * Mth.cos(t * .043f + i)).rotateY((float) u.turn[i]).scale(right ? r : -r, r, r);
		}
		RenderSystem.defaultBlendFunc();
		RenderSystem.depthMask(true);
		RenderSystem.setShaderTexture(0, RingTexture.ensure(METAL));
		RenderSystem.setShaderColor(mr, mg, mb, seen);
		for (Matrix4f m : at) {
			if (m != null) {
				mesh(metal, m, proj, textured);
			}
		}
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.depthMask(false);
		tint(ink, .5f + .25f * push, seen * (.62f + .3f * push + .08f * beat));
		for (Matrix4f m : at) {
			if (m != null) {
				mesh(glow, m, proj, GameRenderer.getPositionColorShader());
			}
		}
		strands(ink, p, u, eye, partial, x, z, low, top, big, k, push, (float) now, fit, seen);
	}

	private static Matrix4f place(Matrix4f view, float x, float y, float z, float fit) {
		return new Matrix4f(view).scale(fit).translate(x, y, z);
	}

	private static void tint(RingInk ink, float heat, float alpha) {
		int c = ink.at(heat, 1);
		RenderSystem.setShaderColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, Mth.clamp(alpha, 0, 1));
	}

	private static void mesh(VertexBuffer b, Matrix4f m, Matrix4f p, ShaderInstance s) {
		b.bind();
		b.drawWithShader(m, p, s);
		VertexBuffer.unbind();
	}

	/** From each of his hands up to the two innermost circles: what holds them up there. */
	private static void strands(RingInk ink, Player p, Up u, Vec3 eye, float partial, float x, float z, float low, float top, float big, float k, float push, float now, float fit, float seen) {
		float on = Mth.clamp((k - .05f) * 4, 0, 1) * seen;
		if (on <= .01f) {
			return;
		}
		RingFlight.Track t = p == null ? null : RingFlight.peek(p);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (int side = 0; side < 2; side++) {
			Vec3 hand = t != null ? t.hand(p, side == 0, partial).subtract(eye) : new Vec3(x, u.at.y + 2.2 - eye.y, z);
			float a = (float) u.turn[side] * (side == 0 ? 1 : 1) + (side == 0 ? 0 : Mth.PI), r = big * (.28f + .08f * side) * ease(k);
			Vec3 end = new Vec3(x + Mth.cos(a) * r, Mth.lerp((float) Math.pow(k, 1.4), low, top - big * .16f), z - Mth.sin(a) * r), last = null, lastSide = null;
			float lastWide = 0, lastA = 0;
			for (int j = 0; j <= 18; j++) {
				float f = j / 18f, bow = Mth.sin(Mth.PI * f), w = (.10f + 1.1f * f * f) * (1 + .25f * push * Mth.sin(now * 1.7f + j));
				Vec3 at = hand.lerp(end, f).add(bow * .35 * Mth.sin(now * .31f + j * .9f + side * 2), 0, bow * .35 * Mth.cos(now * .27f + j * .8f + side));
				Vec3 out = end.subtract(hand).cross(at).normalize();
				float alpha = on * (.75f - .35f * f) * (.8f + .2f * Mth.sin(now * .9f - j * 1.3f));
				if (last != null) {
					band(b, last, lastSide, lastWide * 2.6f, at, out, w * 2.6f, fit, ink.at(.4f, lastA * .32f), ink.at(.4f, alpha * .32f), ink.at(.35f, 0));
					band(b, last, lastSide, lastWide * .55f, at, out, w * .55f, fit, ink.at(.9f, lastA), ink.at(.9f, alpha), ink.at(.55f, 0));
				}
				last = at;
				lastSide = out;
				lastWide = w;
				lastA = alpha;
			}
		}
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		MeshData d = b.build();
		if (d != null) {
			BufferUploader.drawWithShader(d);
		}
	}

	/** Bright along its middle, nothing at both edges. */
	private static void band(BufferBuilder b, Vec3 p, Vec3 ps, float pw, Vec3 q, Vec3 qs, float qw, float fit, int pc, int qc, int edge) {
		for (int s = -1; s <= 1; s += 2) {
			v(b, p, fit, pc);
			v(b, p.add(ps.scale(pw * s)), fit, edge);
			v(b, q.add(qs.scale(qw * s)), fit, edge);
			v(b, q, fit, qc);
		}
	}

	private static void v(BufferBuilder b, Vec3 at, float fit, int colour) {
		b.addVertex((float) at.x * fit, (float) at.y * fit, (float) at.z * fit).setColor(colour);
	}

	// ================================================================ what they are made of (radius 1, round the Y axis)

	private static final float IN = .95f, OUT = 1.05f, HALF = .042f;

	private static void make() {
		Tesselator tess = Tesselator.getInstance();
		BufferBuilder b = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		float e = .012f, h = HALF;
		float[][] cut = { // from (radius, y) to (radius, y), rows of the texture, brightness
				{ IN, -h + e, IN + e, -h, 20, 24, 1 }, { IN + e, -h, OUT - e, -h, 0, 20, .96f }, { OUT - e, -h, OUT, -h + e, 20, 24, 1 },
				{ OUT, -h + e, OUT, h, 0, 20, .8f }, { OUT, h, IN, h, 24, 32, .6f }, { IN, h, IN, -h + e, 24, 32, .72f } };
		for (int i = 0; i < SEG; i++) {
			for (float[] c : cut) {
				for (int q = 0; q < 4; q++) {
					int s = i + (q == 1 || q == 2 ? 1 : 0);
					boolean far = q > 1;
					float a = Mth.TWO_PI * s / SEG, r = far ? c[2] : c[0];
					b.addVertex(Mth.cos(a) * r, far ? c[3] : c[1], Mth.sin(a) * r).setUv(s / 4f, (far ? c[5] : c[4]) / 32f).setColor(c[6], c[6], c[6], 1);
				}
			}
		}
		metal = load(b);

		b = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float y = -h - .004f;
		flat(b, 0, SEG, .78f, 0, 0, IN, .34f, .34f, y);
		flat(b, 0, SEG, IN, .34f, .34f, OUT, .34f, .34f, y);
		flat(b, 0, SEG, OUT, .34f, .34f, 1.24f, 0, 0, y);
		for (int i = 0; i < SEG; i++) { // the same light seen from the side
			wall(b, i, -.17f, 0, 0, .3f);
			wall(b, i, 0, .3f, .17f, 0);
		}
		for (int i = 0; i < SEG; i++) { // the engraving
			if (i % 4 < 2) {
				flat(b, i, i + 1, .984f, .95f, .95f, 1.016f, .95f, .95f, y - .002f);
				float a0 = Mth.TWO_PI * i / SEG, a1 = Mth.TWO_PI * (i + 1) / SEG, r = OUT + .003f;
				p(b, a0, r, -.012f, .8f);
				p(b, a1, r, -.012f, .8f);
				p(b, a1, r, .014f, .8f);
				p(b, a0, r, .014f, .8f);
			}
		}
		for (int c = 0; c < 3; c++) { // three bright heads with a tail each: one sees how fast it turns
			int from = c * SEG / 3;
			for (int i = 0; i < 20; i++) {
				float a = i / 20f, n = (i + 1) / 20f;
				flat(b, from + i, from + i + 1, .9f, 0, 0, 1, a * a * .9f, n * n * .9f, y - .004f);
				flat(b, from + i, from + i + 1, 1, a * a * .9f, n * n * .9f, 1.1f, 0, 0, y - .004f);
			}
		}
		glow = load(b);

		b = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		flat(b, 0, SEG, 0, .9f, .9f, .45f, .5f, .5f, 0);
		flat(b, 0, SEG, .45f, .5f, .5f, .78f, .2f, .2f, 0);
		flat(b, 0, SEG, .78f, .2f, .2f, 1, 0, 0, 0);
		disc = load(b);

		b = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		flat(b, 0, SEG, .86f, 0, 0, 1, .8f, .8f, 0);
		flat(b, 0, SEG, 1, .8f, .8f, 1.03f, 0, 0, 0);
		wave = load(b);
	}

	/** A flat band from segment {@code from} to {@code to}: its inner edge {@code a0}..{@code a1} bright from one end to the other, its outer one {@code b0}..{@code b1}. */
	private static void flat(BufferBuilder b, int from, int to, float in, float a0, float a1, float out, float b0, float b1, float y) {
		for (int i = from; i < to; i++) {
			float s = Mth.TWO_PI * i / SEG, e = Mth.TWO_PI * (i + 1) / SEG;
			p(b, s, in, y, a0);
			p(b, e, in, y, a1);
			p(b, e, out, y, b1);
			p(b, s, out, y, b0);
		}
	}

	private static void wall(BufferBuilder b, int i, float y0, float a0, float y1, float a1) {
		float s = Mth.TWO_PI * i / SEG, e = Mth.TWO_PI * (i + 1) / SEG;
		p(b, s, OUT + .002f, y0, a0);
		p(b, e, OUT + .002f, y0, a0);
		p(b, e, OUT + .002f, y1, a1);
		p(b, s, OUT + .002f, y1, a1);
	}

	private static void p(BufferBuilder b, float angle, float r, float y, float alpha) {
		b.addVertex(Mth.cos(angle) * r, y, Mth.sin(angle) * r).setColor(1f, 1f, 1f, alpha);
	}

	private static VertexBuffer load(BufferBuilder b) {
		VertexBuffer v = new VertexBuffer(VertexBuffer.Usage.STATIC);
		v.bind();
		v.upload(b.buildOrThrow());
		VertexBuffer.unbind();
		return v;
	}
}
