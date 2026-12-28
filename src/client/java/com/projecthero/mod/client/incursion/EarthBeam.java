package com.projecthero.mod.client.incursion;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.incursion.machines.MachineEntity;
import com.projecthero.mod.incursion.other.OtherEarth;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the other earth makes it so you cant see the beam properly"): the beams of Doom's two machines once both run. Ours lands on the side
 * of the other Earth that looks at us and spreads over it as a shell; theirs comes back from there and breaks on a shield over our machine.
 *
 * <p>The Earth hangs in the sky and goes with the camera, so the beam has to end where it is seen, not in a fixed direction from the machine.
 */
final class EarthBeam {
	private static final float[] MID = MachineClient.BLUE.mid(), HOT = MachineClient.BLUE.hot(), DEEP = { .03f, .16f, .5f };
	private static final Vec3 UP = new Vec3(0, 1, 0);
	/** How far round the ball a wave runs, in radians, and how many pieces the shell has. */
	private static final float ROUND = 1.75f;
	private static final int RINGS = 26, SIDES = 40;
	/** How high over our machine theirs ends. */
	private static final double SHIELD = 46;
	private static final Hex HEX = new Hex();
	/** Where this dimension's machine was last seen: its beam also shows from where the machine itself is too far off. */
	private static Vec3 seen;
	private static Level seenIn;

	/** The Earth over us as one sees it: a ball round {@code c}, or ({@code flat}) ground overhead, its nearest place {@code c}. */
	record Ball(Vec3 c, double r, boolean flat) {
		/** Where our beam lands: the side that looks at us, a little towards the ground it comes from. */
		Vec3 hit(Vec3 eye) {
			return flat ? c : on(normal(eye));
		}

		Vec3 normal(Vec3 eye) {
			return flat ? UP.scale(-1) : c.scale(-1).add(eye).normalize().add(down(eye).scale(.3)).normalize();
		}

		private Vec3 down(Vec3 eye) {
			Vec3 n = c.subtract(eye).normalize(), d = UP.subtract(n.scale(n.y)).scale(-1);
			return d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
		}

		/** Where theirs comes from: beside it. */
		Vec3 from(Vec3 eye) {
			if (flat) {
				double away = Math.max(8, c.y - eye.y);
				return c.add(away * .55, 0, away * .3);
			}
			Vec3 n = c.subtract(eye).normalize(), d = down(eye), right = n.cross(d).normalize();
			return on(n.scale(-1).add(right.scale(.62)).add(d.scale(-.12)).normalize());
		}

		Vec3 on(Vec3 normal) {
			return c.add(normal.scale(r * 1.03));
		}
	}

	private EarthBeam() {
	}

	/** Every frame outside the scenes. */
	static void world(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.matrixStack() == null || !MachineClient.running() || CinematicClient.active()) {
			return;
		}
		boolean there = mc.level.dimension() == OtherEarth.DIMENSION;
		if (!there && mc.level.dimension() != Level.OVERWORLD) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false), t = (mc.level.getGameTime() % 72000 + partial) / 20;
		float[] on = { 1 };
		Vec3 o = machine(mc.level, partial, on), eye = ctx.camera().getPosition();
		Ball ball = IncursionClient.ball(partial, eye, o);
		if (ball == null) {
			return;
		}
		HEX.begin(eye, ctx.camera().getLeftVector(), ctx.camera().getUpVector(), t);
		draw(HEX, MachineClient.top(o), o, ball, eye, on[0], 1, t, mc.level.getSkyDarken(partial));
		HEX.flush(ctx.matrixStack(), mc.renderBuffers().bufferSource());
	}

	/** Its foot. {@code on[0]}: how strong it is. */
	private static Vec3 machine(ClientLevel level, float partial, float[] on) {
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof MachineEntity m && m.work() == MachineEntity.RUNS) {
				float t = (m.tickCount + partial) / 20, bad = m.breaks() / 100f;
				on[0] = Mth.lerp(partial, m.onO, m.on) * (bad > 0 && Hex.hash((int) (t * 24), 4, 4) < bad * .6f ? .35f : 1);
				seenIn = level;
				return seen = m.getPosition(partial);
			}
		}
		return seen != null && seenIn == level ? seen : Vec3.atBottomCenterOf(level.getSharedSpawnPos());
	}

	static void forget() {
		seen = null;
		seenIn = null;
	}

	/** {@code k}: how strong, {@code g}: how far ours has come (0..1), {@code day}: 1 noon, so that it also shows on a bright sky. */
	static void draw(Hex h, Vec3 top, Vec3 foot, Ball ball, Vec3 eye, float k, float g, float t, float day) {
		if (k <= .01f || g <= 0) {
			return;
		}
		Vec3 hit = ball.hit(eye);
		cover(h, top, top.lerp(hit, g), .9f, eye, day * .5f * k);
		MachineClient.beam(h, top, hit, k, g, .34f, 2.2f, t);
		for (int i = 0; i < 7; i++) { // pulses run up
			float u = (t * .55f + i / 7f) % 1, at = u * u * g;
			Vec3 p = top.lerp(hit, at);
			h.glow(p, wide(p, eye, 1.1f, .013f), HOT, .9f * k, (1 - u) * .5f + .4f);
		}
		if (g < .98f) {
			return;
		}
		shell(h, ball, eye, k, t, day);
		float beat = .85f + .15f * Mth.sin(t * 9) + .1f * Mth.sin(t * 23);
		float big = ball.flat ? (float) Math.max(10, hit.distanceTo(eye) * .16f) : (float) ball.r * .42f;
		Vec3 n = ball.normal(eye), out = hit.add(n.scale(big * .12));
		h.glow(out, big * beat, MID, 1.1f * k, .9f);
		h.glow(out, big * .42f * beat, HOT, 1.8f * k, 1);
		for (int i = 0; i < 9; i++) { // what splashes off it
			float u = (t * .9f + Hex.hash(i, 3, 91)) % 1;
			int turn = (int) (t * .9f + Hex.hash(i, 3, 91));
			Vec3[] x = basis(n);
			double a = Hex.hash(i, turn, 92) * Math.PI * 2, r = big * (.2 + 1.9 * u);
			Vec3 p = hit.add(x[0].scale(Math.cos(a) * r)).add(x[1].scale(Math.sin(a) * r)).add(n.scale(big * 1.5 * u * (1 - u * .55)));
			h.glow(p, big * .09f * (1 - u * .6f), HOT, 1.5f * k, 1 - u);
		}
		theirs(h, top, foot, ball.from(eye), n, big, eye, k, t, day);
	}

	/** The other machine pushes too: its beam ends on a shield over ours. */
	private static void theirs(Hex h, Vec3 top, Vec3 foot, Vec3 from, Vec3 n, float big, Vec3 eye, float k, float t, float day) {
		Vec3 side = from.subtract(top).multiply(1, 0, 1), to = foot.add(0, SHIELD, 0).add(side.lengthSqr() < 1 ? new Vec3(9, 0, 5) : side.normalize().scale(12));
		if (from.y < to.y + 4) { // it hangs lower than the shield would be
			to = new Vec3(to.x, Mth.lerp(.4, foot.y, from.y), to.z);
		}
		cover(h, from, to, .8f, eye, day * .45f * k);
		MachineClient.beam(h, from, to, k * .85f, 1, .3f, 1, -t);
		h.glow(from.add(n.scale(big * .05)), big * .4f, HOT, 1.3f * k, .9f);
		h.glow(to, 7, MID, .9f * k, .8f);
		h.glow(to, 2.6f, HOT, 1.6f * k, 1);
		for (int i = 0; i < 3; i++) {
			float u = (t * .45f + i / 3f) % 1;
			dome(h, to, 3 + 27 * u, .5f + 1.4f * u, (1 - u) * (1 - u) * .8f * k);
		}
		h.bolt(to, top, .05f, 2.4f, MachineClient.BLUE, .5f * k, 5, 16);
	}

	/** One ring of the shield: it hangs down a little at its edge. */
	private static void dome(Hex h, Vec3 c, float r, float w, float a) {
		h.shock(c.add(0, -r * r / 120, 0), UP, r, w, MID, a);
	}

	/** What the energy does to their Earth: waves run round it from where it lands, over a thin net, and its edge shines. */
	private static void shell(Hex h, Ball ball, Vec3 eye, float k, float t, float day) {
		Vec3 n = ball.normal(eye), c = ball.c;
		Vec3[] x = basis(n);
		double away = ball.flat ? Math.max(20, ball.c.y - eye.y) : 0;
		Vec3[] was = null;
		float[] wasLit = null;
		for (int i = 0; i <= RINGS; i++) {
			float f = i / (float) RINGS, at = f * ROUND;
			Vec3[] p = new Vec3[SIDES + 1];
			float[] lit = new float[SIDES + 1];
			for (int j = 0; j <= SIDES; j++) {
				double a = j * Math.PI * 2 / SIDES;
				Vec3 d = x[0].scale(Math.cos(a)).add(x[1].scale(Math.sin(a)));
				float l = wave(at + .05f * Hex.noise2(j % SIDES * .7 + 3, i * .4), t);
				l += .10f * (1 - f) + (i % 4 == 0 || j % 4 == 0 ? .10f * (1 - f) : 0);
				if (ball.flat) {
					p[j] = c.add(d.scale(Math.pow(f, 1.4) * away * 3.4));
					l *= 1 - f;
				} else {
					Vec3 m = n.scale(Math.cos(at)).add(d.scale(Math.sin(at)));
					p[j] = ball.on(m);
					double look = m.dot(eye.subtract(p[j]).normalize());
					l = look <= 0 ? 0 : l * Mth.clamp((float) look * 8, 0, 1) + .55f * (float) Math.pow(1 - look, 4);
				}
				lit[j] = l * k;
			}
			if (was != null) {
				for (int j = 0; j < SIDES; j++) {
					float a = lit[j], b = lit[j + 1], q = wasLit[j + 1], r = wasLit[j];
					if (day > .3f) {
						float dark = day * .3f;
						h.paint(p[j], p[j + 1], was[j + 1], was[j], DEEP, Math.min(.4f, a * dark), Math.min(.4f, b * dark), Math.min(.4f, q * dark), Math.min(.4f, r * dark));
					}
					h.light(p[j], p[j + 1], was[j + 1], was[j], MID, 1, clamp(a), clamp(b), clamp(q), clamp(r));
				}
			}
			was = p;
			wasLit = lit;
		}
	}

	private static float wave(float at, float t) {
		float l = 1.1f * (float) Math.exp(-at * 4.5f);
		for (int i = 0; i < 4; i++) {
			float u = (t * .28f + i / 4f) % 1, d = (at - u * ROUND) / (.05f + .05f * u);
			l += .85f * (1 - u * .8f) * (float) Math.exp(-d * d);
		}
		return l;
	}

	private static float clamp(float v) {
		return Mth.clamp(v, 0, 1);
	}

	/** Never thinner than one sees. */
	private static float wide(Vec3 p, Vec3 eye, float w, float least) {
		return Math.max(w, (float) p.distanceTo(eye) * least);
	}

	/** Dark blue behind the light, for a bright sky. */
	private static void cover(Hex h, Vec3 a, Vec3 b, float w, Vec3 eye, float al) {
		if (al < .02f) {
			return;
		}
		int n = 24;
		Vec3 q = null, qs = null;
		for (int i = 0; i <= n; i++) {
			Vec3 p = a.lerp(b, Math.pow(i / (double) n, 2.2)), s = b.subtract(a).cross(p.subtract(eye));
			s = s.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : s.normalize().scale(wide(p, eye, w, .011f) * Math.min(1, p.distanceTo(eye) / 5));
			if (q != null) {
				h.paint(q.add(qs), q, p, p.add(s), DEEP, 0, al, al, 0);
				h.paint(q, q.subtract(qs), p.subtract(s), p, DEEP, al, 0, 0, al);
			}
			q = p;
			qs = s;
		}
	}

	private static Vec3[] basis(Vec3 n) {
		Vec3 a = Math.abs(n.y) > .95 ? new Vec3(1, 0, 0) : UP, x = a.cross(n).normalize();
		return new Vec3[] { x, x.cross(n) };
	}
}
