package com.projecthero.mod.client.shazam;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.shazam.Shazam;
import com.projecthero.mod.shazam.ShazamConfig;
import com.projecthero.mod.shazam.network.ShazamFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.util.Optional;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.shazam.ShazamAnim;
import com.projecthero.mod.shazam.ShazamMoves;
import com.projecthero.mod.shazam.data.ShazamState;

/**
 * v0.17.3 Shazam effects pass (tester: "looks great, but needs a little work effect-wise"): his lightning as real branching bolt
 * geometry, for every viewer near ({@link ShazamFxPayload}). Bolts are midpoint-displaced with forks, drawn as a white-hot core in
 * a gold halo with {@code RenderType.lightning()} (additive), and re-shaped every two ticks so they flicker like the real thing:
 * <ul>
 *   <li><b>ARC</b>: Lightning Hand and its chain hops.</li>
 *   <li><b>SKY</b>: a bolt out of the sky with forks and a ground flash (Call the Lightning, Zeus Storm, the transform strike,
 *   Eternity Strike), and a sky flash for anyone near.</li>
 *   <li><b>BLUR</b>: Mercury Dash's red blur -- streaks and fading after-images with crackle along the path.</li>
 *   <li><b>CLAP</b>: Thunderclap's shockwave rings racing down the cone, sparking at the rim.</li>
 *   <li><b>BURST</b>: bolts racing out along the ground (Thunder Tackle, the Eternity slam).</li>
 *   <li><b>AURA</b>: Achilles Stand's golden aura (rising rings, a soft shell, arcs crawling over him).</li>
 *   <li><b>CRACK</b>: the landing's glowing lightning cracks across the ground.</li>
 * </ul>
 * Cleared on disconnect. (v0.17.4, user: the "charged" arcs round his hands and the eye glow are gone.)
 */
public final class ShazamBoltFx {
	private static final int CORE = 0xFFFFFF;
	private static final int GOLD = 0xFFD24A;
	private static final int PALE = 0xFFF4C8;

	private static final class Fx {
		final ShazamFxPayload p;
		final Vec3 a;
		final Vec3 b;
		final double start;

		Fx(ShazamFxPayload p, double start) {
			this.p = p;
			this.a = new Vec3(p.ax(), p.ay(), p.az());
			this.b = new Vec3(p.bx(), p.by(), p.bz());
			this.start = start;
		}
	}

	private record Seg(Vec3 a, Vec3 b, double w) {
	}

	private static final List<Fx> LIVE = new ArrayList<>();
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private static VertexConsumer vc;
	private static Matrix4f mat;
	private static Vec3 origin = Vec3.ZERO;
	private static Vec3 eye = Vec3.ZERO;

	private ShazamBoltFx() {
	}

	public static void reset() {
		LIVE.clear();
	}

	public static void receive(ShazamFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		if (LIVE.size() > 120) {
			LIVE.remove(0);
		}
		LIVE.add(new Fx(p, mc.level.getGameTime()));
		if (p.kind() == ShazamFxPayload.SKY && mc.player != null && mc.player.distanceToSqr(p.bx(), p.by(), p.bz()) < 64 * 64) {
			mc.level.setSkyFlashTime(2);
		}
	}

	public static int live() {
		return LIVE.size();
	}

	// ---------------------------------------------------------------- drawing kit

	private static void v(Vec3 p, int rgb, float a) {
		vc.addVertex(mat, (float) (p.x - origin.x), (float) (p.y - origin.y), (float) (p.z - origin.z))
				.setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, Math.round(255 * Mth.clamp(a, 0f, 1f)));
	}

	private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float al, float al2) {
		v(a, rgb, al);
		v(b, rgb, al);
		v(c, rgb, al2);
		v(d, rgb, al2);
		v(d, rgb, al2);
		v(c, rgb, al2);
		v(b, rgb, al);
		v(a, rgb, al);
	}

	private static void bar(Vec3 a, Vec3 b, Vec3 normal, double w, int rgb, float al) {
		if (al <= 0.004f) {
			return;
		}
		Vec3 side = b.subtract(a).cross(normal);
		if (side.lengthSqr() < 1.0e-10) {
			return;
		}
		side = side.normalize().scale(w);
		quad(a.add(side), b.add(side), b.subtract(side), a.subtract(side), rgb, al, al);
	}

	/** A glowing stroke facing the eye: soft gold halo, gold body, white-hot core. */
	private static void stroke(Vec3 a, Vec3 b, double w, int halo, float al) {
		Vec3 n = eye.subtract(a.add(b).scale(0.5));
		bar(a, b, n, w * 4.0, halo, al * 0.14f);
		bar(a, b, n, w * 1.6, halo, al * 0.55f);
		bar(a, b, n, w * 0.6, CORE, al);
	}

	/** A flat glowing stroke lying in the plane facing {@code normal} (ground cracks). */
	private static void flat(Vec3 a, Vec3 b, Vec3 normal, double w, int halo, float al, float heat) {
		bar(a, b, normal, w * 3.5, halo, al * 0.18f);
		bar(a, b, normal, w * 1.3, halo, al * 0.75f);
		bar(a, b, normal, w * 0.5, CORE, al * heat);
	}

	private static Vec3 perp(Vec3 d, RandomSource r) {
		Vec3 n = d.lengthSqr() < 1.0e-8 ? UP : d.normalize();
		Vec3 ref = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
		Vec3 u = n.cross(ref).normalize();
		Vec3 w = n.cross(u).normalize();
		double ang = r.nextDouble() * Math.PI * 2;
		return u.scale(Math.cos(ang)).add(w.scale(Math.sin(ang)));
	}

	/** Midpoint displacement with forks: the segments of one bolt a to b. */
	private static void bolt(List<Seg> out, Vec3 a, Vec3 b, double disp, int depth, double w, RandomSource r, int forks) {
		if (depth <= 0) {
			out.add(new Seg(a, b, w));
			return;
		}
		Vec3 d = b.subtract(a);
		Vec3 mid = a.add(d.scale(0.5)).add(perp(d, r).scale(disp * (0.4 + r.nextDouble() * 0.6)));
		bolt(out, a, mid, disp * 0.5, depth - 1, w, r, forks);
		bolt(out, mid, b, disp * 0.5, depth - 1, w * 0.92, r, forks);
		if (forks > 0 && r.nextFloat() < 0.38f) {
			Vec3 dir = mid.subtract(a);
			Vec3 end = mid.add(dir.scale(0.6 + r.nextDouble() * 0.6)).add(perp(dir, r).scale(dir.length() * 0.7));
			bolt(out, mid, end, disp * 0.5, depth - 1, w * 0.5, r, forks - 1);
		}
	}

	private static void drawBolt(Vec3 a, Vec3 b, double disp, int depth, double w, int seed, int forks, int halo, float al) {
		List<Seg> segs = new ArrayList<>();
		bolt(segs, a, b, disp, depth, w, RandomSource.create(seed), forks);
		for (Seg s : segs) {
			stroke(s.a, s.b, s.w, halo, al);
		}
	}

	/** v0.18.2: crackle inside the transformation's smoke ({@link ShazamSmokeFx}), drawn over it; {@code ends} are pairs of points. */
	static void arcs(WorldRenderContext ctx, List<Vec3> ends, int seed, float al) {
		vc = ctx.consumers().getBuffer(RenderType.lightning());
		mat = ctx.matrixStack().last().pose();
		origin = eye = ctx.camera().getPosition();
		for (int i = 0; i + 1 < ends.size(); i += 2) {
			drawBolt(ends.get(i), ends.get(i + 1), ends.get(i).distanceTo(ends.get(i + 1)) * 0.25, 4, 0.03, seed + i * 31, 1, GOLD, al);
		}
	}

	/** Bright for two ticks, then a flicker that dies out. */
	private static float flicker(float t, int life, int seed) {
		if (t < 2f) {
			return 1f;
		}
		float fade = Mth.clamp(1f - (t - 2f) / Math.max(1f, life - 2f), 0f, 1f);
		int step = (int) t;
		boolean on = ((seed >>> (step % 16)) & 1) == 1 || step % 3 == 0;
		return fade * (on ? 1f : 0.35f);
	}

	private static float easeOut(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return 1f - (1f - x) * (1f - x) * (1f - x);
	}

	// ---------------------------------------------------------------- the world pass

	public static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		boolean anyHeld = false;
		for (AbstractClientPlayer pl : mc.level.players()) {
			com.projecthero.mod.shazam.data.ShazamState s = Shazam.peek(pl);
			if (s != null && s.transformed && s.hold != com.projecthero.mod.shazam.ShazamAnim.HOLD_NONE) {
				anyHeld = true;
				break;
			}
		}
		if (LIVE.isEmpty() && !anyHeld) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		double now = mc.level.getGameTime() + partial;
		PoseStack pose = ctx.matrixStack();
		vc = ctx.consumers().getBuffer(RenderType.lightning());
		mat = pose.last().pose();
		origin = ctx.camera().getPosition();
		eye = origin;
		if (anyHeld) {
			for (AbstractClientPlayer pl : mc.level.players()) {
				try {
					held(mc, pl, partial, ctx.camera().isDetached());
				} catch (RuntimeException e) {
					// a bad frame for one player never takes the rest down
				}
			}
		}
		for (Iterator<Fx> it = LIVE.iterator(); it.hasNext();) {
			Fx fx = it.next();
			double age = now - fx.start;
			if (age > fx.p.life() + 1 || age < -40) {
				it.remove();
				continue;
			}
			try {
				draw(mc, fx, (float) Math.max(0.0, age), partial);
			} catch (RuntimeException e) {
				it.remove();
			}
		}
	}

	private static void draw(Minecraft mc, Fx fx, float t, float partial) {
		int life = fx.p.life();
		int seed = fx.p.seed();
		int shape = seed + (int) (t / 2f) * 7919; // a new shape every two ticks
		float size = fx.p.size();
		switch (fx.p.kind()) {
			case ShazamFxPayload.ARC -> {
				double len = fx.a.distanceTo(fx.b);
				drawBolt(fx.a, fx.b, len * 0.22, 5, 0.05 * size, shape, 2, GOLD, flicker(t, life, seed));
			}
			case ShazamFxPayload.SKY -> sky(fx, t, life, size, seed, shape);
			case ShazamFxPayload.BLUR -> blur(fx, t, life, size, seed, shape);
			case ShazamFxPayload.CLAP -> clap(fx, t, life, size, shape);
			case ShazamFxPayload.BURST -> {
				RandomSource r = RandomSource.create(seed);
				int n = 6 + (int) (4 * size);
				float al = flicker(t, life, seed);
				float grow = easeOut(t / 2f);
				for (int i = 0; i < n; i++) {
					double ang = (i + r.nextDouble() * 0.6) * Math.PI * 2 / n;
					double len = (2.0 + 2.0 * size) * (0.6 + r.nextDouble() * 0.5) * grow;
					Vec3 from = fx.a.add(0, 0.15, 0);
					Vec3 to = from.add(Math.cos(ang) * len, r.nextDouble() * 0.6, Math.sin(ang) * len);
					drawBolt(from, to, len * 0.2, 4, 0.04, shape + i * 31, 1, GOLD, al);
				}
			}
			case ShazamFxPayload.AURA -> aura(mc, fx, t, life, shape, partial);
			case ShazamFxPayload.CRACK -> crack(fx, t, life, size, seed, shape);
			case ShazamFxPayload.IMPACT -> impact(fx, t, life, size, seed, shape);
			default -> {
			}
		}
	}

	private static void sky(Fx fx, float t, int life, float size, int seed, int shape) {
		RandomSource r = RandomSource.create(seed);
		Vec3 hit = fx.b;
		Vec3 top = hit.add(r.nextDouble() * 6 - 3, 34 + r.nextDouble() * 8, r.nextDouble() * 6 - 3);
		float al = flicker(t, life, seed);
		// the leader strikes down in the first tick
		float reach = Mth.clamp(t / 1.2f, 0f, 1f);
		Vec3 end = top.add(hit.subtract(top).scale(reach));
		drawBolt(top, end, 4.0 * size, 7, 0.13 * size, shape, 3, GOLD, al);
		if (size >= 1.5f) {
			drawBolt(top.add(1.5, 0, -1), end, 3.0 * size, 6, 0.05 * size, shape + 101, 2, PALE, al * 0.7f);
		}
		// the ground flash: a bright disc and a glowing ring
		if (reach >= 1f) {
			float g = Mth.clamp(1f - t / 6f, 0f, 1f);
			double rad = (1.0 + size) * (0.6 + 0.4 * easeOut(t / 3f));
			Vec3 c = hit.add(0, 0.05, 0);
			for (int i = 0; i < 20; i++) {
				double a0 = i * Math.PI * 2 / 20, a1 = (i + 1) * Math.PI * 2 / 20;
				Vec3 p0 = c.add(Math.cos(a0) * rad, 0, Math.sin(a0) * rad);
				Vec3 p1 = c.add(Math.cos(a1) * rad, 0, Math.sin(a1) * rad);
				quad(c, c, p1, p0, PALE, 0.7f * g, 0f);
			}
			// a few ground-hugging forks
			for (int i = 0; i < 3 + (int) size; i++) {
				double ang = r.nextDouble() * Math.PI * 2;
				Vec3 to = c.add(Math.cos(ang) * rad * 1.8, 0.05, Math.sin(ang) * rad * 1.8);
				drawBolt(c.add(0, 0.1, 0), to, 0.5, 3, 0.03, shape + i, 0, GOLD, al * 0.8f);
			}
		}
	}

	private static void blur(Fx fx, float t, int life, float size, int seed, int shape) {
		Vec3 a = fx.a, b = fx.b;
		Vec3 d = b.subtract(a);
		double len = d.length();
		if (len < 0.2) {
			return;
		}
		float fade = Mth.clamp(1f - t / life, 0f, 1f);
		int n = Math.max(4, (int) (len * 2));
		// three streaks at shin, waist and shoulder height; the tail end fades first
		for (double h : new double[] { 0.35, 0.95, 1.5 }) {
			for (int i = 0; i < n; i++) {
				float f0 = i / (float) n, f1 = (i + 1) / (float) n;
				float al = fade * Mth.clamp((f1 - (1f - fade) * 1.2f) * 2f, 0f, 1f);
				Vec3 p0 = a.add(d.scale(f0)).add(0, h, 0), p1 = a.add(d.scale(f1)).add(0, h, 0);
				Vec3 nrm = eye.subtract(p0.add(p1).scale(0.5));
				bar(p0, p1, nrm, 0.32, GOLD, al * 0.18f); // v0.17.7: gold and white (was red)
				bar(p0, p1, nrm, 0.1, GOLD, al * 0.7f);
				bar(p0, p1, nrm, 0.035, CORE, al * 0.8f);
			}
		}
		// after-images: red silhouettes left along the path
		for (int k = 1; k <= 3; k++) {
			float f = k / 4f;
			Vec3 c = a.add(d.scale(f));
			float al = fade * f * 0.35f;
			Vec3 toEye = eye.subtract(c);
			Vec3 side = new Vec3(toEye.z, 0, -toEye.x);
			side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
			quad(c.add(side.scale(0.32)), c.subtract(side.scale(0.32)), c.subtract(side.scale(0.32)).add(0, 1.85, 0),
					c.add(side.scale(0.32)).add(0, 1.85, 0), PALE, al, al * 0.5f);
		}
		// crackle along the trail
		RandomSource r = RandomSource.create(shape);
		for (int i = 0; i < 4; i++) {
			Vec3 p0 = a.add(d.scale(r.nextDouble())).add(r.nextDouble() - 0.5, 0.3 + r.nextDouble() * 1.4, r.nextDouble() - 0.5);
			Vec3 p1 = p0.add(r.nextDouble() - 0.5, r.nextDouble() - 0.5, r.nextDouble() - 0.5);
			drawBolt(p0, p1, 0.25, 3, 0.02, shape + i, 0, GOLD, fade);
		}
	}

	private static void clap(Fx fx, float t, int life, float size, int shape) {
		Vec3 n = fx.b.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : fx.b.normalize();
		Vec3 ref = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
		Vec3 u = n.cross(ref).normalize();
		Vec3 w = n.cross(u).normalize();
		RandomSource r = RandomSource.create(shape);
		for (int wave = 0; wave < 3; wave++) {
			float wt = t - wave * 1.5f;
			if (wt < 0f) {
				continue;
			}
			float f = easeOut(wt / 6f);
			float al = Mth.clamp(1f - wt / 8f, 0f, 1f) * (wave == 0 ? 1f : 0.6f);
			if (al <= 0f) {
				continue;
			}
			double dist = 0.8 + size * f;
			double rad = 0.4 + dist * 0.7;
			Vec3 c = fx.a.add(n.scale(dist));
			int segs = 32;
			Vec3 prev = null;
			for (int i = 0; i <= segs; i++) {
				double ang = i * Math.PI * 2 / segs;
				double jitter = i == segs ? 0 : (r.nextDouble() - 0.5) * 0.12 * rad;
				Vec3 p = c.add(u.scale(Math.cos(ang) * (rad + jitter))).add(w.scale(Math.sin(ang) * (rad + jitter)));
				if (prev != null) {
					bar(prev, p, n, 0.22 * (1 - f) + 0.06, 0xCFE4FF, al * 0.25f);
					bar(prev, p, n, 0.05, CORE, al * 0.9f);
				}
				prev = p;
			}
			// a faint disc of pressure inside the ring
			for (int i = 0; i < 16; i++) {
				double a0 = i * Math.PI * 2 / 16, a1 = (i + 1) * Math.PI * 2 / 16;
				Vec3 p0 = c.add(u.scale(Math.cos(a0) * rad)).add(w.scale(Math.sin(a0) * rad));
				Vec3 p1 = c.add(u.scale(Math.cos(a1) * rad)).add(w.scale(Math.sin(a1) * rad));
				quad(c, c, p1, p0, 0xDDEBFF, al * 0.12f, al * 0.02f);
			}
			if (wave == 0) {
				for (int i = 0; i < 6; i++) {
					double ang = r.nextDouble() * Math.PI * 2;
					Vec3 rim = c.add(u.scale(Math.cos(ang) * rad)).add(w.scale(Math.sin(ang) * rad));
					Vec3 out = rim.add(u.scale(Math.cos(ang) * 0.8)).add(w.scale(Math.sin(ang) * 0.8)).add(n.scale(0.4));
					drawBolt(rim, out, 0.3, 3, 0.025, shape + i, 0, GOLD, al);
				}
			}
		}
	}

	private static void aura(Minecraft mc, Fx fx, float t, int life, int shape, float partial) {
		Entity e = fx.p.entity() >= 0 && mc.level != null ? mc.level.getEntity(fx.p.entity()) : null;
		Vec3 feet = e != null ? e.getPosition(partial) : fx.a;
		double h = e != null ? e.getBbHeight() : 1.8;
		float al = Mth.clamp(t / 3f, 0f, 1f) * Mth.clamp((life - t) / 8f, 0f, 1f);
		double r = 0.85;
		// the soft shell: a cylinder of gold light fading toward its top and bottom
		int segs = 24;
		for (int i = 0; i < segs; i++) {
			double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
			Vec3 p0 = feet.add(Math.cos(a0) * r, 0, Math.sin(a0) * r);
			Vec3 p1 = feet.add(Math.cos(a1) * r, 0, Math.sin(a1) * r);
			Vec3 mid0 = p0.add(0, h * 0.5, 0), mid1 = p1.add(0, h * 0.5, 0);
			quad(mid0, mid1, p1.add(0, h + 0.3, 0), p0.add(0, h + 0.3, 0), GOLD, al * 0.14f, 0f);
			quad(mid0, mid1, p1, p0, GOLD, al * 0.14f, al * 0.3f);
		}
		// three rings climbing the body
		for (int k = 0; k < 3; k++) {
			double y = ((t * 0.08 + k / 3.0) % 1.0) * (h + 0.3);
			Vec3 c = feet.add(0, y, 0);
			Vec3 prev = c.add(r, 0, 0);
			for (int i = 1; i <= segs; i++) {
				double ang = i * Math.PI * 2 / segs;
				Vec3 p = c.add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
				bar(prev, p, UP, 0.12, GOLD, al * 0.3f);
				bar(prev, p, UP, 0.035, CORE, al * 0.8f);
				prev = p;
			}
		}
		// arcs crawling over him
		RandomSource rr = RandomSource.create(shape);
		for (int i = 0; i < 3; i++) {
			double a0 = rr.nextDouble() * Math.PI * 2, a1 = a0 + rr.nextDouble() * 1.4 - 0.7;
			Vec3 p0 = feet.add(Math.cos(a0) * 0.55, rr.nextDouble() * h, Math.sin(a0) * 0.55);
			Vec3 p1 = feet.add(Math.cos(a1) * 0.55, rr.nextDouble() * h, Math.sin(a1) * 0.55);
			drawBolt(p0, p1, 0.2, 3, 0.022, shape + i, 0, GOLD, al);
		}
	}

	private static void crack(Fx fx, float t, int life, float size, int seed, int shape) {
		Vec3 c = fx.a;
		RandomSource r = RandomSource.create(seed);
		float reveal = easeOut(t / 3f);
		float al = Mth.clamp((life - t) / 14f, 0f, 1f);
		float heat = Mth.clamp(1f - t / 10f, 0.15f, 1f);
		int halo = t < 6f ? PALE : GOLD;
		int cracks = 7;
		Vec3 fwd = new Vec3(fx.b.x, 0, fx.b.z);
		double base = fwd.lengthSqr() < 1.0e-6 ? 0 : Math.atan2(fwd.z, fwd.x);
		for (int k = 0; k < cracks; k++) {
			double ang = base + (k + r.nextDouble() * 0.5) * Math.PI * 2 / cracks;
			double len = size * (0.6 + r.nextDouble() * 0.45);
			int steps = 7;
			Vec3 prev = c;
			double a = ang;
			for (int s = 1; s <= steps; s++) {
				if (s / (double) steps > reveal) {
					break;
				}
				a += (r.nextDouble() - 0.5) * 0.9;
				Vec3 p = prev.add(Math.cos(a) * len / steps, 0, Math.sin(a) * len / steps);
				double w = 0.07 * (1.0 - s / (double) steps * 0.7) * (0.8 + 0.2 * size / 3);
				flat(prev, p, UP, w, halo, al, heat);
				// a fork now and then
				if (r.nextFloat() < 0.3f) {
					double fa = a + (r.nextBoolean() ? 0.8 : -0.8);
					Vec3 q = p.add(Math.cos(fa) * len * 0.22, 0, Math.sin(fa) * len * 0.22);
					flat(p, q, UP, w * 0.6, halo, al, heat);
				}
				// sparks jumping off the crack while it's hot
				if (t < 10f && s % 3 == 0) {
					RandomSource sr = RandomSource.create(shape + k * 13 + s);
					drawBolt(p, p.add(sr.nextDouble() * 0.6 - 0.3, 0.4 + sr.nextDouble() * 0.6, sr.nextDouble() * 0.6 - 0.3), 0.15, 2, 0.02,
							shape + k + s, 0, GOLD, heat);
				}
				prev = p;
			}
		}
	}

	// ---------------------------------------------------------------- v0.17.7 kit

	/** A punch landing: a white-hot flash disc facing the hit, gold spokes and short crackling bolts bursting out of it. */
	private static void impact(Fx fx, float t, int life, float size, int seed, int shape) {
		Vec3 c = fx.a;
		Vec3 n = fx.b.lengthSqr() < 1.0e-6 ? eye.subtract(c).normalize() : fx.b.normalize();
		Vec3 ref = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
		Vec3 u = n.cross(ref).normalize();
		Vec3 w = n.cross(u).normalize();
		float grow = easeOut(t / 2.5f);
		float al = Mth.clamp(1f - t / life, 0f, 1f);
		double rad = (0.25 + 0.35 * size) * (0.4 + 0.6 * grow);
		// the flash disc
		for (int i = 0; i < 14; i++) {
			double a0 = i * Math.PI * 2 / 14, a1 = (i + 1) * Math.PI * 2 / 14;
			Vec3 p0 = c.add(u.scale(Math.cos(a0) * rad)).add(w.scale(Math.sin(a0) * rad));
			Vec3 p1 = c.add(u.scale(Math.cos(a1) * rad)).add(w.scale(Math.sin(a1) * rad));
			quad(c, c, p1, p0, CORE, 0.9f * al, 0f);
		}
		// spokes: a starburst, longer on a bigger hit
		RandomSource r = RandomSource.create(seed);
		int spokes = 8 + (int) (4 * size);
		for (int i = 0; i < spokes; i++) {
			double ang = (i + r.nextDouble() * 0.5) * Math.PI * 2 / spokes;
			double len = (0.5 + 0.7 * size) * (0.6 + r.nextDouble() * 0.6) * grow;
			Vec3 dir = u.scale(Math.cos(ang)).add(w.scale(Math.sin(ang))).add(n.scale(0.25 * r.nextDouble()));
			Vec3 a = c.add(dir.scale(rad * 0.6));
			Vec3 b = c.add(dir.scale(rad + len));
			bar(a, b, eye.subtract(a), 0.05 + 0.03 * size, GOLD, al * 0.5f);
			bar(a, b, eye.subtract(a), 0.018 + 0.01 * size, CORE, al);
			if (i % 3 == 0) {
				drawBolt(b, b.add(dir.scale(0.4 + 0.3 * size)).add(perp(dir, r).scale(0.2)), 0.15, 2, 0.02, shape + i, 0, GOLD, al);
			}
		}
	}

	/** The world point a held stream from {@code pl} reaches: the first creature along his look (pad 0.5), else the first block. */
	private static Vec3 streamEnd(Minecraft mc, Player pl, float partial) {
		Vec3 from = pl.getEyePosition(partial);
		Vec3 look = pl.getViewVector(partial);
		Vec3 far = from.add(look.scale(ShazamConfig.WRATH_RANGE));
		BlockHitResult hit = mc.level.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pl));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
		double best = from.distanceToSqr(end);
		Vec3 stop = end;
		for (Entity e : mc.level.getEntities(pl, new AABB(from, end).inflate(1.5), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
			Optional<Vec3> at = e.getBoundingBox().inflate(0.5).clip(from, end);
			if (at.isPresent() && from.distanceToSqr(at.get()) < best) {
				best = from.distanceToSqr(at.get());
				stop = at.get();
			}
		}
		return stop;
	}

	/**
	 * One of {@code pl}'s hands in the world. v0.17.7 animation pass: in third person the real posed fist this frame
	 * ({@link ShazamHands}, recorded as the suit was drawn), so the stream and the glow follow the arm through the blend, the flight
	 * lean and the body turn; first person (the body isn't drawn) keeps the estimate near the camera.
	 */
	private static Vec3 handPos(Player pl, boolean lead, float partial, boolean firstPerson) {
		if (!firstPerson) {
			boolean right = lead == (pl.getMainArm() == HumanoidArm.RIGHT);
			Vec3 real = ShazamHands.hand(pl, right, partial);
			if (real != null) {
				return real;
			}
		}
		Vec3 look = pl.getViewVector(partial);
		float yaw = Mth.lerp(partial, pl.yRotO, pl.getYRot()) * ((float) Math.PI / 180f);
		Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)); // the player's right
		double s = (lead ? 1 : -1) * (pl.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
		if (firstPerson) {
			return pl.getEyePosition(partial).add(0, -0.28, 0).add(look.scale(0.55)).add(side.scale(0.26 * s));
		}
		return pl.getEyePosition(partial).add(0, -0.42, 0).add(look.scale(0.75)).add(side.scale(0.3 * s));
	}

	private static void disc(Vec3 c, double rad, int rgb, float al) {
		Vec3 n = eye.subtract(c);
		n = n.lengthSqr() < 1.0e-8 ? UP : n.normalize();
		Vec3 u = n.cross(Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : UP).normalize();
		Vec3 w = n.cross(u).normalize();
		for (int i = 0; i < 12; i++) {
			double a0 = i * Math.PI * 2 / 12, a1 = (i + 1) * Math.PI * 2 / 12;
			Vec3 p0 = c.add(u.scale(Math.cos(a0) * rad)).add(w.scale(Math.sin(a0) * rad));
			Vec3 p1 = c.add(u.scale(Math.cos(a1) * rad)).add(w.scale(Math.sin(a1) * rad));
			quad(c, c, p1, p0, rgb, al, 0f);
		}
	}

	/** The held moves' effects, drawn every frame from the synced state: Zeus's Wrath's stream, the Haymaker's charging fist. */
	private static void held(Minecraft mc, AbstractClientPlayer pl, float partial, boolean detached) {
		ShazamState s = Shazam.peek(pl);
		if (s == null || !s.transformed || s.hold == ShazamAnim.HOLD_NONE) {
			return;
		}
		boolean fp = pl == mc.player && !detached;
		float t = (float) (mc.level.getGameTime() - s.holdStart) + partial;
		int frame = (int) (t / 2f);
		switch (s.hold) {
			case ShazamAnim.HOLD_WRATH -> {
				if (BeamClashClient.hides(pl)) {
					return; // a locked clash draws both beams itself
				}
				Vec3 end = streamEnd(mc, pl, partial);
				float on = Mth.clamp(t / 3f, 0.25f, 1f);
				Vec3 rh = handPos(pl, true, partial, fp), lh = handPos(pl, false, partial, fp);
				// v0.17.7 animation pass, first person: from just past the held-out fists on screen, thinner, so the stream no longer
				// starts inside the camera and whites out the view (and the hands) with its halo
				double wid = 1.0;
				if (fp) {
					Vec3 look = pl.getViewVector(partial);
					rh = rh.add(look.scale(0.45)).add(0, -0.04, 0);
					lh = lh.add(look.scale(0.45)).add(0, -0.04, 0);
					wid = 0.45;
				}
				double len = rh.distanceTo(end);
				int seed = pl.getId() * 7919 + frame * 104729;
				// two twisting bolts, one from each hand, braiding into the target, and a straight hot core between them
				drawBolt(rh, end, Math.min(1.6, len * 0.08), 6, 0.07 * wid, seed, 2, GOLD, on);
				drawBolt(lh, end, Math.min(1.6, len * 0.08), 6, 0.07 * wid, seed + 31, 2, GOLD, on);
				stroke(rh.add(lh).scale(0.5), end, 0.045 * wid, PALE, on * 0.65f);
				// a glowing knot at each palm and a flare where it lands
				disc(rh, 0.16 * wid, CORE, 0.85f * on);
				disc(lh, 0.16 * wid, CORE, 0.85f * on);
				disc(end, 0.45, CORE, 0.8f * on);
				disc(end, 0.9, GOLD, 0.3f * on);
				RandomSource r = RandomSource.create(seed);
				for (int i = 0; i < 4; i++) {
					Vec3 d = new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.3, r.nextDouble() - 0.5).normalize();
					drawBolt(end, end.add(d.scale(0.8 + r.nextDouble())), 0.25, 3, 0.025, seed + i * 13, 0, GOLD, on);
				}
			}
			case ShazamAnim.HOLD_HAYMAKER -> {
				float f = ShazamMoves.haymakerCharge(pl);
				Vec3 fist = fp ? handPos(pl, true, partial, true).add(0, -0.1, 0) : handPos(pl, true, partial, false);
				if (!fp && ShazamHands.hand(pl, pl.getMainArm() == HumanoidArm.RIGHT, partial) == null) {
					double by = Math.toRadians(Mth.lerp(partial, pl.yBodyRotO, pl.yBodyRot));
					Vec3 right = new Vec3(-Math.cos(by), 0, -Math.sin(by)).scale(pl.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
					Vec3 fwd = new Vec3(-Math.sin(by), 0, Math.cos(by));
					fist = pl.getPosition(partial).add(0, pl.getBbHeight() * 0.42, 0).add(right.scale(0.42)).add(fwd.scale(-0.25));
				}
				int seed = pl.getId() * 31 + frame * 7;
				RandomSource r = RandomSource.create(seed);
				// sparks of lightning drawn in to the fist from all round, more and longer as it builds
				int n = 3 + (int) (5 * f);
				for (int i = 0; i < n; i++) {
					Vec3 d = new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.5, r.nextDouble() - 0.5).normalize();
					drawBolt(fist.add(d.scale(0.5 + 0.8 * f)), fist, 0.12, 3, 0.02, seed + i, 0, GOLD, 0.6f + 0.4f * f);
				}
				disc(fist, 0.1 + 0.2 * f, CORE, 0.6f + 0.35f * f);
				disc(fist, 0.3 + 0.45 * f, GOLD, 0.25f * f);
			}
			case ShazamAnim.HOLD_GRIP -> {
				// lightning crawling up his raised arms to the creature held overhead
				int seed = pl.getId() * 17 + frame * 3;
				// v0.17.7: up each raised arm, shoulder to fist (the real posed arms; one bolt over his head when they weren't drawn)
				Vec3 rs = ShazamHands.shoulder(pl, true, partial), rf = ShazamHands.hand(pl, true, partial);
				Vec3 ls = ShazamHands.shoulder(pl, false, partial), lf = ShazamHands.hand(pl, false, partial);
				if (!fp && rs != null && rf != null && ls != null && lf != null) {
					float on = Mth.clamp(t / 4f, 0f, 1f) * 0.75f;
					drawBolt(rs, rf, 0.12, 3, 0.022, seed, 1, GOLD, on);
					drawBolt(ls, lf, 0.12, 3, 0.022, seed + 7, 1, GOLD, on);
					disc(rf.add(lf).scale(0.5), 0.22, CORE, 0.5f * on);
				} else if (!fp) {
					Vec3 top = pl.getPosition(partial).add(0, pl.getBbHeight() + 0.35, 0);
					Vec3 sh = pl.getPosition(partial).add(0, pl.getBbHeight() * 0.75, 0);
					drawBolt(sh, top, 0.2, 3, 0.025, seed, 1, GOLD, 0.7f);
				}
			}
			default -> {
			}
		}
	}
}
