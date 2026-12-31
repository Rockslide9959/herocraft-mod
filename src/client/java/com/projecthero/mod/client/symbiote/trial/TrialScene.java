package com.projecthero.mod.client.symbiote.trial;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.symbiote.monster.MonsterMesh;
import com.projecthero.mod.client.symbiote.monster.SymbioteMonsterCocoon;
import com.projecthero.mod.symbiote.SymbioteColours;
import com.projecthero.mod.symbiote.trial.GripEntity;
import com.projecthero.mod.symbiote.trial.SymbioteTrial;
import com.projecthero.mod.symbiote.trial.TrialBodyEntity;
import com.projecthero.mod.symbiote.trial.TrialCourse;
import com.projecthero.mod.symbiote.trial.TrialState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what moves in the mind trial, drawn as living goo in the world: the black tide behind the runner, the light they run to and
 * stand in, the tendrils that hold them; and, for everybody else, the strands that crawl over the body left behind. Same mesh and paint as
 * the Monster form's cocoon ({@link MonsterMesh}).
 */
public final class TrialScene {
	private static final MonsterMesh.Batch BATCH = new MonsterMesh.Batch();
	private static final Vec3 UP = new Vec3(0, 1, 0);
	/** The violet that runs through everything in here. */
	private static final SymbioteColours VEINS = new SymbioteColours(0x14161F, 0x8A3FE0, 0xF4F6FA);

	private TrialScene() {
	}

	static void initialize() {
		WorldRenderEvents.AFTER_ENTITIES.register(TrialScene::render);
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
		double now = mc.level.getGameTime() + partial;
		Vec3 cam = ctx.camera().getPosition();
		TrialState s = TrialClient.state();
		boolean mind = s != null && mc.level.dimension() == SymbioteTrial.DIMENSION;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof TrialBodyEntity body && e.distanceToSqr(cam) < 64 * 64) {
				BATCH.clear();
				crawl(body, partial, cam);
				SymbioteMonsterCocoon.paint(BATCH, ctx.matrixStack(), ctx.consumers(), mc.level, LevelRenderer.getLightColor(mc.level, BlockPos.containing(body.position().add(0, 0.8, 0))),
						null, 0.15f, 0f, VEINS);
			} else if (mind && e instanceof GripEntity g) {
				BATCH.clear();
				grip(g, mc, partial, cam);
				float hit = Mth.clamp(1f - (g.tickCount + partial - g.clientHit) / 7f, 0f, 1f);
				SymbioteMonsterCocoon.paint(BATCH, ctx.matrixStack(), ctx.consumers(), mc.level, LightTexture.pack(11, 0), null, 0.55f + 0.45f * hit, 0f, VEINS);
			}
		}
		if (!mind) {
			return;
		}
		if (s.part() == TrialState.RUN || s.part() == TrialState.LOST && s.tideZ() != 0) {
			BATCH.clear();
			tide(s, now, cam);
			SymbioteMonsterCocoon.paint(BATCH, ctx.matrixStack(), ctx.consumers(), mc.level, LightTexture.pack(6, 0), null,
					0.35f + 0.3f * (float) Math.max(0, Math.sin(now * 0.2)), 0f, VEINS);
		}
		if (s.part() == TrialState.RUN) {
			light(ctx, cam, TrialCourse.at(s.origin(), 0, 6, TrialCourse.GOAL_Z), 2.2, now);
			farLight(ctx, TrialCourse.at(s.origin(), 0, 9.5, TrialCourse.GOAL_Z).subtract(cam), now);
			for (int i = 0; i < TrialCourse.SPARKS.length; i++) {
				if ((s.sparks() & 1 << i) == 0) {
					spark(ctx, TrialCourse.spark(s.origin(), i).subtract(cam), now + i * 17);
				}
			}
		} else if (s.part() == TrialState.HOLD || s.part() == TrialState.WON) {
			light(ctx, cam, TrialCourse.at(s.origin(), 0, 0, TrialCourse.LIGHT_Z), TrialCourse.LIGHT_R + flare(mc, s, now), now);
		}
	}

	/** The light swells for a moment with every tendril torn, and at the end it takes the whole room. */
	private static double flare(Minecraft mc, TrialState s, double now) {
		if (s.part() == TrialState.WON) {
			return Math.pow(Math.max(0, now - s.partAt()) / 7.0, 1.7);
		}
		double most = 0;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof GripEntity g && g.clientTorn >= 0) {
				most = Math.max(most, Math.sin(Math.PI * Mth.clamp((g.tickCount - g.clientTorn + now % 1) / GripEntity.TORN_TICKS, 0, 1)));
			}
		}
		return most * 0.45;
	}

	/**
	 * The light at the end, seen from the very start: a soft glow with slow rays. It is drawn no further off than the fog lets through, at the
	 * size it would have, and never smaller than a thumb at arm's length.
	 */
	private static void farLight(WorldRenderContext ctx, Vec3 to, double now) {
		double far = to.length();
		if (far < 5) {
			return;
		}
		Vec3 dir = to.scale(1 / far);
		double near = Math.min(far, 24), size = near * Math.max(0.17, 5.0 / far);
		double soft = Mth.clamp((far - 5) / 12, 0, 1);
		Vec3 c = dir.scale(near), side = dir.cross(UP);
		side = side.lengthSqr() < 1.0e-5 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(dir);
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		PoseStack.Pose pose = ctx.matrixStack().last();
		int n = 32;
		for (int pass = 0; pass < 3; pass++) {
			double big = size * (pass == 0 ? 2.3 : pass == 1 ? 1.0 : 0.42) * (1 + 0.03 * Math.sin(now * 0.07 + pass));
			int mid = (int) ((pass == 0 ? 70 : pass == 1 ? 130 : 220) * soft);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
				double ra = big, rb = big;
				if (pass == 0) { // the outer glow breaks into rays that turn slowly
					ra *= 0.72 + 0.28 * Math.sin(a * 7 + now * 0.013) * Math.sin(a * 3 - now * 0.009);
					rb *= 0.72 + 0.28 * Math.sin(b * 7 + now * 0.013) * Math.sin(b * 3 - now * 0.009);
				}
				put(vc, pose, c, mid);
				put(vc, pose, c.add(side.scale(Math.cos(a) * ra)).add(up.scale(Math.sin(a) * ra)), 0);
				put(vc, pose, c.add(side.scale(Math.cos(b) * rb)).add(up.scale(Math.sin(b) * rb)), 0);
				put(vc, pose, c, mid);
			}
		}
	}

	/** A spark of their own will: a small white star in a soft halo, floating, turned to the eye. */
	private static void spark(WorldRenderContext ctx, Vec3 o, double t) {
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		PoseStack.Pose pose = ctx.matrixStack().last();
		Vec3 c = o.add(0, 0.12 * Math.sin(t * 0.09), 0);
		Vec3 to = c.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : c.normalize();
		Vec3 side = to.cross(UP);
		side = side.lengthSqr() < 1.0e-5 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(to);
		int n = 16;
		for (int pass = 0; pass < 2; pass++) {
			double big = pass == 0 ? 0.62 + 0.05 * Math.sin(t * 0.13) : 0.27;
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n + t * 0.02, b = Math.PI * 2 * (i + 1) / n + t * 0.02;
				double ra = pass == 0 ? big : big * (i % 4 == 0 ? 1.35 : 0.5), rb = pass == 0 ? big : big * ((i + 1) % 4 == 0 ? 1.35 : 0.5);
				Vec3 pa = c.add(side.scale(Math.cos(a) * ra)).add(up.scale(Math.sin(a) * ra));
				Vec3 pb = c.add(side.scale(Math.cos(b) * rb)).add(up.scale(Math.sin(b) * rb));
				int mid = pass == 0 ? 120 : 255, rim = pass == 0 ? 0 : 210;
				put(vc, pose, c, mid);
				put(vc, pose, pa, rim);
				put(vc, pose, pb, rim);
				put(vc, pose, c, mid);
			}
		}
	}

	private static double noise(double x, double y, double t) {
		return Math.sin(x * 0.7 + Math.sin(y * 0.4 + t * 0.05) * 1.8 + t * 0.06) * 0.6 + Math.sin(y * 0.9 - t * 0.09 + x * 0.35) * 0.4;
	}

	// ---------------------------------------------------------------- the tide

	/** A wall of goo that fills the throat from side to side, rolling forward: a crest that leans over, and arms that grab ahead of it. */
	private static void tide(TrialState s, double now, Vec3 cam) {
		Vec3 o = TrialCourse.at(s.origin(), 0, 0, 0).subtract(cam);
		double front = s.tide(now);
		int nx = 26, ny = 24;
		double x0 = -14, y0 = -13, w = 28, h = 30;
		Vec3[][] p = new Vec3[ny + 1][nx + 1];
		for (int j = 0; j <= ny; j++) {
			for (int i = 0; i <= nx; i++) {
				double x = x0 + w * i / nx, y = y0 + h * j / ny;
				double up = (y - 1) / 9.0; // 0 at the ground, 1 at the crest
				double lean = up < 0 ? 0 : 2.4 * Math.sin(Math.min(1.35, up) * Math.PI * 0.62);
				double bulge = -Math.abs(x) * 0.12 + 1.5 * noise(x, y, now) + 0.5 * Math.sin(x * 1.7 + now * 0.16) * Math.cos(y * 1.3 - now * 0.12);
				p[j][i] = o.add(x, y, front - 1.2 + lean + bulge);
			}
		}
		for (int j = 0; j < ny; j++) {
			for (int i = 0; i < nx; i++) {
				Vec3 a = p[j][i], b = p[j][i + 1], c = p[j + 1][i + 1], d = p[j + 1][i];
				BATCH.quad(MonsterMesh.SHELL, a, b, c, d, normal(p, j, i), normal(p, j, i + 1), normal(p, j + 1, i + 1), normal(p, j + 1, i),
						i * 0.09f, (float) (j * 0.1f + now * 0.006), (i + 1) * 0.09f, (float) ((j + 1) * 0.1f + now * 0.006));
			}
		}
		for (int k = 0; k < 16; k++) {
			double seed = k * 2.399;
			double x = -7 + 14 * ((k * 0.618) % 1.0);
			double y = 0.6 + 6.5 * ((k * 0.381) % 1.0);
			double reach = (2.6 + 2.6 * ((k * 0.754) % 1.0)) * (0.65 + 0.35 * Math.sin(now * 0.11 + seed));
			int n = 12;
			Vec3[] pts = new Vec3[n];
			float[] r = new float[n];
			for (int i = 0; i < n; i++) {
				double t = i / (n - 1.0);
				double wag = Math.sin(now * 0.21 + seed + t * 4.4) * 0.7 * t, lift = Math.sin(now * 0.17 + seed * 2 + t * 3.4) * 0.6 * t;
				pts[i] = o.add(x + wag, y + lift - 0.9 * t * t, front - 0.6 + 1.2 + reach * t);
				r[i] = (float) (0.34 * Math.pow(1 - t, 0.75) + 0.02);
			}
			BATCH.tube(MonsterMesh.STRAND, pts, r, 7, 1f, 0.5f, (float) (now * 0.02));
		}
	}

	private static Vec3 normal(Vec3[][] p, int j, int i) {
		Vec3 dx = p[j][Math.min(p[0].length - 1, i + 1)].subtract(p[j][Math.max(0, i - 1)]);
		Vec3 dy = p[Math.min(p.length - 1, j + 1)][i].subtract(p[Math.max(0, j - 1)][i]);
		Vec3 n = dx.cross(dy);
		return n.lengthSqr() < 1.0e-10 ? new Vec3(0, 0, 1) : n.normalize();
	}

	// ---------------------------------------------------------------- the light

	/** A pillar of soft white: nested, see-through, brightest at the floor. */
	private static void light(WorldRenderContext ctx, Vec3 cam, Vec3 foot, double radius, double now) {
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		PoseStack.Pose pose = ctx.matrixStack().last();
		Vec3 o = foot.subtract(cam).add(0, 0.02, 0);
		int segs = 28;
		double breath = 1 + 0.02 * Math.sin(now * 0.08);
		// stood in it, it is all round the eye: far thinner then, or the room and the words drown in white
		double in = Mth.clamp((Math.sqrt(o.x * o.x + o.z * o.z) / radius - 0.9) / 0.6, 0, 1), k = 0.3 + 0.7 * in;
		for (int ring = 0; ring < 4; ring++) {
			double r = radius * breath * (1 - ring * 0.2);
			int a0 = (int) ((34 + ring * 12) * k);
			for (int i = 0; i < segs; i++) {
				double a = Math.PI * 2 * i / segs, b = Math.PI * 2 * (i + 1) / segs;
				double ax = Math.cos(a) * r, az = Math.sin(a) * r, bx = Math.cos(b) * r, bz = Math.sin(b) * r;
				put(vc, pose, o.add(ax, 0, az), a0);
				put(vc, pose, o.add(bx, 0, bz), a0);
				put(vc, pose, o.add(bx, 9, bz), 0);
				put(vc, pose, o.add(ax, 9, az), 0);
				// what falls on the floor
				if (ring == 0) {
					put(vc, pose, o, 105);
					put(vc, pose, o.add(ax, 0, az), 62);
					put(vc, pose, o.add(bx, 0, bz), 62);
					put(vc, pose, o, 105);
					double e = 1.05;
					put(vc, pose, o.add(ax, 0.01, az), 190);
					put(vc, pose, o.add(bx, 0.01, bz), 190);
					put(vc, pose, o.add(bx * e, 0.01, bz * e), 0);
					put(vc, pose, o.add(ax * e, 0.01, az * e), 0);
				}
			}
		}
	}

	private static void put(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, int alpha) {
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(232, 222, 255, alpha);
	}

	// ---------------------------------------------------------------- a tendril that holds

	private static void grip(GripEntity g, Minecraft mc, float partial, Vec3 cam) {
		float age = g.tickCount + partial;
		float reach = Mth.clamp(age / GripEntity.REACH_TICKS, 0f, 1f);
		reach = 1f - (1f - reach) * (1f - reach);
		float torn = g.clientTorn < 0 ? 0f : Mth.clamp((age - g.clientTorn) / GripEntity.TORN_TICKS, 0f, 1f);
		float hit = Mth.clamp(1f - (age - g.clientHit) / 7f, 0f, 1f);
		Vec3 root = g.root().subtract(cam);
		Vec3 chest = mc.player.getPosition(partial).add(0, 1.05, 0).subtract(cam);
		Vec3 span = chest.subtract(root);
		double len = span.length();
		if (len < 0.3) {
			return;
		}
		Vec3 dir = span.scale(1 / len);
		Vec3 side = dir.cross(UP);
		side = side.lengthSqr() < 1.0e-5 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(dir);
		double knot = Math.max(0.2, 1 - Math.min(1.7, len * 0.6) / len); // where the entity (the thick part) sits
		double taut = g.holds() ? 0.35 : 1;
		int n = 30;
		double end = reach * (torn > 0 ? knot * (1 - torn) : 1);
		Vec3[] pts = new Vec3[n];
		float[] r = new float[n];
		int seed = g.getId() * 13;
		for (int i = 0; i < n; i++) {
			double t = end * i / (n - 1.0);
			double arc = Math.sin(Math.PI * Math.min(1, t));
			double wave = Math.sin(t * 9 - age * 0.5 + seed) * 0.16 * arc * taut, wave2 = Math.cos(t * 7 - age * 0.38 + seed) * 0.2 * arc * taut;
			pts[i] = root.add(span.scale(t)).add(side.scale(wave)).add(up.scale(wave2 + 0.25 * arc * taut));
			double lump = Math.exp(-Math.pow((t - knot) * len / 0.34, 2));
			double tip = Math.min(1, (end - t) * len / 0.35 + 0.12);
			r[i] = (float) ((0.2 - 0.1 * t + lump * (0.24 + 0.12 * hit) + 0.03 * Math.sin(t * 22 - age * 0.7)) * tip * (1 - 0.6 * torn));
		}
		BATCH.tube(MonsterMesh.SHELL, pts, r, 9, 1f, 0.55f, -age * 0.02f);
		// fingers that close round them once it is there
		if (reach > 0.95f && torn == 0f && mc.options.getCameraType().isFirstPerson() == false) {
			for (int k = 0; k < 2; k++) {
				ring(chest.add(0, 0.12 - 0.28 * k, 0), 0.36, 0.07f, age * 0.02 + k * 2 + seed, 1.7);
			}
		}
		if (torn > 0f && torn < 1f) {
			// the torn piece still on them lets go and drops
			Vec3 from = root.add(span.scale(knot));
			Vec3[] q = { from.add(0, -torn * 1.2, 0), from.add(dir.scale(0.5)).add(0, -torn * 1.0, 0), from.add(dir.scale(0.95)).add(0, -torn * 1.3, 0) };
			BATCH.tube(MonsterMesh.STRAND, q, new float[] { 0.04f, 0.17f * (1 - torn), 0.02f }, 7, 1f, 0.5f, 0f);
		}
	}

	/** Part of a ring round an upright body. */
	private static void ring(Vec3 c, double r, float thick, double from, double turns) {
		int n = 22;
		Vec3[] pts = new Vec3[n];
		float[] rad = new float[n];
		for (int i = 0; i < n; i++) {
			double t = i / (n - 1.0), a = from + t * turns * Math.PI;
			pts[i] = c.add(Math.cos(a) * r, 0.07 * Math.sin(a * 2 + from), Math.sin(a) * r);
			rad[i] = (float) (thick * Math.sin(Math.PI * Math.min(1, t * 0.98 + 0.02)) + 0.008f);
		}
		BATCH.tube(MonsterMesh.STRAND, pts, rad, 6, 1f, 0.6f, (float) from);
	}

	// ---------------------------------------------------------------- the body left behind

	/** Kneeling in a pool of it; strands climb the body and sway above the head. */
	private static void crawl(TrialBodyEntity body, float partial, Vec3 cam) {
		double age = body.tickCount + partial;
		Vec3 o = body.getPosition(partial).subtract(cam);
		double in = Mth.clamp(age / 24.0, 0, 1);
		pool(BATCH, o, (float) (1.15 * in), age);
		double yaw = Math.toRadians(body.yBodyRot);
		Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
		for (int k = 0; k < 5; k++) {
			double grow = Mth.clamp((age - 6 - k * 9) / 34.0, 0, 1);
			if (grow <= 0) {
				continue;
			}
			int n = 26;
			Vec3[] pts = new Vec3[n];
			float[] r = new float[n];
			double a0 = k * Math.PI * 2 / 5 + age * 0.004;
			for (int i = 0; i < n; i++) {
				double t = grow * i / (n - 1.0);
				double y = 0.02 + 1.22 * t;
				double a = a0 + t * 4.2 + 0.25 * Math.sin(age * 0.05 + t * 5 + k);
				double rad = 0.7 - 0.62 * Math.min(1, t * 1.9) + 0.32 * Math.min(1, t * 1.9) + 0.03 * Math.sin(age * 0.13 + t * 11 + k);
				pts[i] = o.add(Math.cos(a) * rad, y, Math.sin(a) * rad);
				r[i] = (float) ((0.085 - 0.05 * t) * Math.min(1, (grow - t) * 7 + 0.1) + 0.008);
			}
			BATCH.tube(MonsterMesh.STRAND, pts, r, 7, 1f, 0.7f, (float) (-age * 0.01));
		}
		// three rise behind them and look down
		for (int k = 0; k < 3; k++) {
			double grow = Mth.clamp((age - 40 - k * 14) / 40.0, 0, 1);
			if (grow <= 0) {
				continue;
			}
			grow = grow * grow * (3 - 2 * grow);
			int n = 20;
			Vec3[] pts = new Vec3[n];
			float[] r = new float[n];
			Vec3 side = new Vec3(back.z, 0, -back.x).scale((k - 1) * 0.55);
			double tall = (k == 1 ? 2.35 : 1.9) * grow;
			for (int i = 0; i < n; i++) {
				double t = i / (n - 1.0);
				double sway = Math.sin(age * 0.06 + k * 2 + t * 3) * 0.16 * t;
				double lean = t > 0.6 ? Math.pow((t - 0.6) / 0.4, 2) * 0.75 : 0;
				pts[i] = o.add(back.scale(0.72 - lean - 0.1 * Math.sin(t * 5 + age * 0.05))).add(side.scale(1 + 0.4 * t)).add(side.z * sway, tall * t - lean * 0.35, sway);
				r[i] = (float) ((0.12 - 0.095 * t) * grow + 0.006);
			}
			BATCH.tube(MonsterMesh.STRAND, pts, r, 7, 1f, 0.6f, (float) (-age * 0.012));
		}
	}

	/** A puddle of goo, slightly domed. */
	static void pool(MonsterMesh.Batch batch, Vec3 o, float r, double time) {
		if (r < 0.05f) {
			return;
		}
		int segs = 26;
		Vec3 c = o.add(0, 0.05, 0);
		for (int k = 0; k < segs; k++) {
			double a0 = Math.PI * 2 * k / segs, a1 = Math.PI * 2 * (k + 1) / segs;
			Vec3 p0 = rim(o, a0, r, time), p1 = rim(o, a1, r, time);
			float u0 = 0.5f + 0.18f * (float) Math.cos(a0) * r, v0 = 0.5f + 0.18f * (float) Math.sin(a0) * r;
			float u1 = 0.5f + 0.18f * (float) Math.cos(a1) * r, v1 = 0.5f + 0.18f * (float) Math.sin(a1) * r;
			batch.quadUv(MonsterMesh.POOL, c, c, p1, p0, UP, new float[] { 0.5f, 0.5f, 0.5f, 0.5f, u1, v1, u0, v0 });
		}
	}

	private static Vec3 rim(Vec3 o, double a, float r, double time) {
		double k = r * (1 + 0.13 * Math.sin(a * 5 + time * 0.05) + 0.07 * Math.sin(a * 9 - time * 0.07));
		return o.add(Math.cos(a) * k, 0.012, Math.sin(a) * k);
	}
}
