package com.projecthero.mod.client.spin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.spin.model.BreakerConstruct;
import com.projecthero.mod.client.spin.model.SteelBallRender;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinConfig;
import com.projecthero.mod.spin.SpinMarks;
import com.projecthero.mod.spin.SpinMoves;
import com.projecthero.mod.spin.SpinSounds;
import com.projecthero.mod.spin.data.SpinMark;
import com.projecthero.mod.spin.data.SpinState;
import com.projecthero.mod.spin.entity.SteelBallEntity;
import com.projecthero.mod.spin.network.SpinFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.17.3 the Spin's effects on the client.
 * <ul>
 *   <li>From {@link SpinFxPayload}: Scan's ball spinning on the ground and its gold outlines (the scanner's alone,
 *   {@link #scanned}), the Golden Spin's line (a gold beam wound with a spiral; brighter on a Perfect Spin), Ball Breaker -- the
 *   v0.17.7 Gyre Colossus ({@link BreakerConstruct}) that grows out of the ball, corkscrews to the target and strikes -- the Spin
 *   Quake's cone, Wrecking Ball's studs, and the HUD's Perfect / miss flash ({@link #perfectFlash}).</li>
 *   <li>From the synced state: the ball spinning before a Spin Shield, and the golden rings twisting round every spun creature.</li>
 *   <li>Per tick: the thrown balls' spiralling trail, a spun player's view drifting (his own client only), the loop sounds.</li>
 * </ul>
 * Every ball drawn here goes through the shared {@link SteelBallRender}.
 */
public final class SpinFx {
	public static final int GOLD = 0xFFC83A;

	private record ScanBall(Vec3 pos, long start, int ticks) {
	}

	private record Line(Vec3 a, Vec3 b, long start, int life, boolean perfect) {
	}

	private record Breaker(Vec3 from, Vec3 to, int target, long start, int delay, boolean perfect) {
	}

	private record Quake(Vec3 c, Vec3 dir, long start, int life) {
	}

	private record Wreck(int target, long start, int orbit, int studs, int gap) {
	}

	private static final Map<Integer, Long> SCANNED = new ConcurrentHashMap<>();
	private static final List<ScanBall> SCAN_BALLS = new ArrayList<>();
	private static final List<Line> LINES = new ArrayList<>();
	private static final List<Breaker> BREAKERS = new ArrayList<>();
	private static final List<Quake> QUAKES = new ArrayList<>();
	private static final List<Wreck> WRECKS = new ArrayList<>();
	private static final Set<Integer> BALL_SOUNDS = new HashSet<>();
	private static final Map<UUID, SpinLoopSound> CHARGE_SOUNDS = new HashMap<>();

	/** The HUD's flash: game time of the last release and whether it was Perfect. */
	public static long perfectFlashAt = -1000L;
	public static boolean perfectFlash;

	private SpinFx() {
	}

	public static void reset() {
		SCANNED.clear();
		SCAN_BALLS.clear();
		LINES.clear();
		BREAKERS.clear();
		QUAKES.clear();
		WRECKS.clear();
		BALL_SOUNDS.clear();
		CHARGE_SOUNDS.clear();
		perfectFlashAt = -1000L;
		SpinTrails.reset();
	}

	static void receive(SpinFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		long now = mc.level.getGameTime();
		switch (p.kind()) {
			case SpinFxPayload.SCAN_BALL -> SCAN_BALLS.add(new ScanBall(p.a(), now, p.ticks()));
			case SpinFxPayload.SCAN_GLOW -> {
				for (int id : p.ids()) {
					SCANNED.put(id, now + p.ticks());
				}
			}
			case SpinFxPayload.GOLDEN_LINE -> LINES.add(new Line(p.a(), p.b(), now, p.ticks(), p.flag()));
			case SpinFxPayload.BREAKER -> BREAKERS.add(new Breaker(p.a(), p.b(), p.entity(), now, Math.max(1, p.ticks()), p.flag()));
			case SpinFxPayload.QUAKE -> QUAKES.add(new Quake(p.a(), p.b(), now, Math.max(1, p.ticks())));
			case SpinFxPayload.WRECK -> WRECKS.add(new Wreck(p.entity(), now, p.ticks(), p.ids().length > 0 ? p.ids()[0] : 6,
					p.ids().length > 1 ? p.ids()[1] : 3));
			case SpinFxPayload.PERFECT -> {
				perfectFlashAt = now;
				perfectFlash = p.flag();
			}
			default -> {
			}
		}
	}

	/** Lit up by this player's Scan right now (the outline mixins ask). */
	public static boolean scanned(Entity e) {
		Long until = SCANNED.get(e.getId());
		if (until == null) {
			return false;
		}
		if (e.level().getGameTime() > until || !e.isAlive()) {
			SCANNED.remove(e.getId());
			return false;
		}
		return true;
	}

	// ---------------------------------------------------------------- per tick

	static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		long now = mc.level.getGameTime();
		// the thrown balls' trail points (drawn as ribbons in render) and their whirr
		SpinTrails.tick(mc);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof SteelBallEntity ball) {
				if (BALL_SOUNDS.add(ball.getId())) {
					int id = ball.getId();
					mc.getSoundManager().play(new SpinLoopSound(SpinSounds.BALL_SPIN_LOOP, ball, 0.35f, () -> {
						boolean alive = !ball.isRemoved();
						if (!alive) {
							BALL_SOUNDS.remove(id);
						}
						return alive;
					}));
				}
			}
		}
		// the Golden Rectangle's charge loop, on whoever is charging
		for (Player pl : mc.level.players()) {
			boolean charging = Spin.charging(pl) != SpinState.CHARGE_NONE;
			SpinLoopSound s = CHARGE_SOUNDS.get(pl.getUUID());
			if (charging && (s == null || s.isStopped())) {
				SpinLoopSound fresh = new SpinLoopSound(SpinSounds.GOLDEN_CHARGE_LOOP, pl, 0.4f,
						() -> Spin.charging(pl) != SpinState.CHARGE_NONE);
				CHARGE_SOUNDS.put(pl.getUUID(), fresh);
				mc.getSoundManager().play(fresh);
			}
		}
		// a spun player's view drifts (gently: he can still fight, just not aim true)
		LocalPlayer me = mc.player;
		if (me != null && SpinMarks.playerSpun(me)) {
			float t = (me.tickCount) * 0.21f;
			float dyaw = 1.4f + Mth.sin(t) * 1.6f;
			float dpitch = Mth.sin(t * 1.7f) * 0.7f;
			me.turn(dyaw / 0.15f, dpitch / 0.15f);
		}
		// v0.17.7 Wrecking Ball: his left side is gone -- the view rocks and leans right (the blur is drawn by the HUD)
		if (me != null && SpinMarks.playerWrecked(me)) {
			float t = me.tickCount * 0.33f;
			float dyaw = Mth.sin(t) * 1.8f + 0.5f;
			float dpitch = Mth.sin(t * 1.4f + 1f) * 1.1f;
			me.turn(dyaw / 0.15f, dpitch / 0.15f);
		}
		SCAN_BALLS.removeIf(b -> now > b.start + b.ticks + 2);
		LINES.removeIf(l -> now > l.start + l.life);
		BREAKERS.removeIf(b -> now > b.start + b.delay + 24);
		WRECKS.removeIf(w -> now > w.start + w.orbit + (long) w.studs * w.gap + 6);
		QUAKES.removeIf(q -> now > q.start + q.life);
	}

	// ---------------------------------------------------------------- the world

	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		PoseStack pose = ctx.matrixStack();
		MultiBufferSource buffers = ctx.consumers();
		Vec3 cam = ctx.camera().getPosition();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		long now = mc.level.getGameTime();
		float time = now + partial;
		Matrix4f view = pose.last().pose();

		// the thrown balls' spinning ribbon trails
		SpinTrails.renderBalls(mc, buffers, view, cam, partial, time);

		// v0.17.7 Spin Shield (held): one ball spinning in front of his chest inside a whirling disc of light
		for (Player pl : mc.level.players()) {
			SpinState s = Spin.peek(pl);
			if (s == null || !s.hasPower || s.shieldUntil <= now || pl.isInvisible()) {
				continue;
			}
			Vec3 c = SpinMoves.shieldCentre(pl, partial);
			if (pl == mc.player && mc.options.getCameraType().isFirstPerson()) {
				c = c.add(pl.getViewVector(partial).scale(0.25)); // a little further out, so it isn't in his face
			}
			pose.pushPose();
			pose.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
			SteelBallRender.render(pose, buffers, LightTexture.FULL_BRIGHT, 0.17f, (time * 90f) % 360f, false);
			pose.popPose();
			shieldDisc(buffers.getBuffer(RenderType.lightning()), view, cam, c, pl.getViewVector(partial), time);
		}

		// Scan: the ball spinning on the ground, a pulse ring every half second
		for (ScanBall b : SCAN_BALLS) {
			float age = time - b.start;
			if (age < 0 || age > b.ticks) {
				continue;
			}
			pose.pushPose();
			pose.translate(b.pos.x - cam.x, b.pos.y + 0.16 - cam.y, b.pos.z - cam.z);
			SteelBallRender.render(pose, buffers, LightTexture.FULL_BRIGHT, 0.16f, (age * 70f) % 360f, false);
			float pulse = (age % 10f) / 10f;
			ring(buffers.getBuffer(RenderType.debugQuads()), pose.last().pose(), 0.2f + pulse * 3.8f, 0.35f + pulse * 4f, 1f, 0.84f, 0.3f,
					0.5f * (1f - pulse));
			pose.popPose();
		}

		// Golden Spin: the gold line, wound with a spiral
		for (Line l : LINES) {
			float age = time - l.start;
			if (age < 0 || age > l.life) {
				continue;
			}
			float fade = 1f - age / l.life;
			SpinTrails.spiralLine(buffers, view, cam, l.a, l.b, time, fade * fade, l.perfect);
		}

		// v0.17.7 Spin Quake: spinning gold arcs racing out through the cone
		for (Quake q : QUAKES) {
			float age = time - q.start;
			if (age < 0 || age > q.life) {
				continue;
			}
			float t = age / q.life;
			quakeCone(buffers.getBuffer(RenderType.lightning()), view, cam, q, t, time);
		}

		// v0.17.7 Wrecking Ball: the studs orbiting their target, then pelting its left side
		for (Wreck w : WRECKS) {
			renderWreck(mc, pose, buffers, view, cam, w, time, partial);
		}

		// Ball Breaker
		for (Breaker b : BREAKERS) {
			renderBreaker(mc, pose, buffers, cam, b, time);
		}

		// the rings twisting round every spun creature
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity le) || le.isInvisible()) {
				continue;
			}
			SpinMark m = le.getAttachedOrElse(ModAttachments.SPIN_MARK, null);
			if (m == null || !(m.spun(now) || m.locked(now))) {
				continue;
			}
			if (le == mc.player && mc.options.getCameraType().isFirstPerson()) {
				continue;
			}
			Vec3 c = le.getPosition(partial);
			float h = le.getBbHeight();
			float r = le.getBbWidth() * 0.72f + 0.12f;
			SpinTrails.swirl(buffers, view, cam, c, h, r, time); // a rendered swirl twisting round the body
		}
	}

	/** The Gyre Colossus is this many times its model size ({@link BreakerConstruct#HEIGHT} 6.2 -> about 7 blocks). */
	private static final float BREAKER_SCALE = 1.15f;

	/**
	 * v0.17.7 the ULTIMATE's figure: the Gyre Colossus grows out of the ball (5 ticks), corkscrews one full turn as it rushes in so its
	 * drill-fist lands on the target, throws the downward haymaker, then fades. Two faint afterimages trail the rush.
	 */
	private static void renderBreaker(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Vec3 cam, Breaker b, float time) {
		float age = time - b.start;
		if (age < 0) {
			return;
		}
		Entity target = mc.level.getEntity(b.target);
		Vec3 to = target != null ? target.position() : b.to.subtract(0, 0.9, 0);
		Vec3 from = b.from.subtract(0, 1.3, 0);
		Vec3 flat = to.subtract(from).multiply(1, 0, 1);
		float s = BREAKER_SCALE;
		double reach = BreakerConstruct.REACH * s;
		Vec3 dir = flat.lengthSqr() > 1.0e-3 ? flat.normalize() : new Vec3(0, 0, 1);
		// the fist lands on the target's middle: the base stands REACH back, low enough that FIST_Y meets its body
		double baseY = to.y + (target != null ? target.getBbHeight() * 0.55 : 0.9) - BreakerConstruct.FIST_Y * s;
		Vec3 stop = new Vec3(to.x - dir.x * reach, baseY, to.z - dir.z * reach);
		Vec3 start = flat.length() > reach ? new Vec3(from.x, baseY, from.z) : stop;
		float rush = Mth.clamp(age / b.delay, 0f, 1f);
		float ease = 1f - (1f - rush) * (1f - rush);
		Vec3 pos = start.lerp(stop, ease);
		float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
		float corkscrew = (1f - ease) * 360f;
		float grow = Mth.clamp(age / 5f, 0.1f, 1f) * s;
		float strike = Mth.clamp((age - b.delay + 2f) / 4f, 0f, 1f);
		float fade = age < b.delay + 6 ? 1f : Mth.clamp(1f - (age - b.delay - 6) / 16f, 0f, 1f);
		if (fade <= 0f) {
			return;
		}
		for (int ghost = 2; ghost >= 0; ghost--) {
			float back = ghost * 0.14f;
			if (ghost > 0 && rush >= 1f) {
				continue;
			}
			float gr = Math.max(0f, rush - back);
			float ge = 1f - (1f - gr) * (1f - gr);
			Vec3 gp = ghost == 0 ? pos : start.lerp(stop, ge);
			float alpha = fade * (ghost == 0 ? 1f : 0.25f / ghost);
			float glow = ghost == 0 ? Math.max(1f - age / 8f, strike * (1f - 0.5f * strike) * 1.6f) : 0.5f;
			pose.pushPose();
			pose.translate(gp.x - cam.x, gp.y - cam.y, gp.z - cam.z);
			pose.mulPose(Axis.YP.rotationDegrees(-yaw + (ghost == 0 ? corkscrew : (1f - ge) * 360f)));
			pose.scale(grow, grow, grow);
			BreakerConstruct.render(pose, buffers, alpha, glow, strike, time, b.perfect);
			pose.popPose();
		}
	}

	/** Wrecking Ball's studs: each orbits its target until its turn, then darts into the target's left flank and is gone. */
	private static void renderWreck(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Matrix4f view, Vec3 cam, Wreck w, float time,
			float partial) {
		Entity e = mc.level.getEntity(w.target);
		if (!(e instanceof LivingEntity t)) {
			return;
		}
		float age = time - w.start;
		Vec3 base = t.getPosition(partial);
		float h = t.getBbHeight();
		float rad = t.getBbWidth() * 0.5f + 0.7f;
		float yaw = Mth.lerp(partial, t.yRotO, t.getYRot()) * Mth.DEG_TO_RAD;
		Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
		Vec3 flank = base.add(0, h * 0.6, 0).add(left.scale(t.getBbWidth() * 0.5 + 0.05));
		for (int j = 0; j < w.studs; j++) {
			float launch = w.orbit + j * w.gap;
			float ang = time * 0.5f + j * Mth.TWO_PI / w.studs;
			Vec3 orbit = base.add(Mth.cos(ang) * rad, h * 0.6 + Mth.sin(time * 0.4f + j) * 0.25, Mth.sin(ang) * rad);
			Vec3 at;
			if (age < launch) {
				float pop = Mth.clamp(age / 4f, 0f, 1f); // they pop off the ball and spread out to the orbit
				at = flank.lerp(orbit, pop);
			} else {
				float f = (age - launch) / 2f;
				if (f > 1f) {
					if (f < 2.5f) { // the spark where it struck
						float fl = 1f - (f - 1f) / 1.5f;
						pose.pushPose();
						pose.translate(flank.x - cam.x, flank.y - cam.y, flank.z - cam.z);
						// (the buffer is fetched fresh: the ball renders in between switch render types)
						ring(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), 0.05f, 0.3f * (2.5f - f), 1f, 0.9f, 0.5f, 0.8f * fl);
						pose.popPose();
					}
					continue;
				}
				at = orbit.lerp(flank, f);
			}
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			SteelBallRender.render(pose, buffers, LightTexture.FULL_BRIGHT, 0.06f, (time * 120f + j * 50f) % 360f, true);
			pose.popPose();
		}
	}

	/** The Spin Shield's whirling disc: spokes and a rim turning in the plane facing his look, round the ball at {@code c}. */
	private static void shieldDisc(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 c, Vec3 look, float time) {
		Vec3 n = look.normalize();
		Vec3 u = n.cross(new Vec3(0, 1, 0));
		u = u.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : u.normalize();
		Vec3 v = u.cross(n).normalize();
		Vec3 o = c.subtract(cam);
		int seg = 32;
		float rim = 0.75f;
		for (int i = 0; i < seg; i++) {
			float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
			Vec3 d0 = u.scale(Mth.cos(a0)).add(v.scale(Mth.sin(a0))), d1 = u.scale(Mth.cos(a1)).add(v.scale(Mth.sin(a1)));
			quad(vc, m, o.add(d0.scale(rim - 0.06)), o.add(d0.scale(rim)), o.add(d1.scale(rim)), o.add(d1.scale(rim - 0.06)), 1f, 0.82f, 0.35f, 0.45f);
		}
		for (int k = 0; k < 3; k++) { // three curved spokes, spinning
			float base = time * 0.6f + k * Mth.TWO_PI / 3f;
			Vec3 prev = o;
			for (int i = 1; i <= 8; i++) {
				float f = i / 8f;
				float a = base + f * 1.2f;
				Vec3 p = o.add(u.scale(Mth.cos(a) * rim * f)).add(v.scale(Mth.sin(a) * rim * f));
				Vec3 side = p.subtract(prev).cross(n).normalize().scale(0.035);
				quad(vc, m, prev.subtract(side), prev.add(side), p.add(side), p.subtract(side), 1f, 0.9f, 0.55f, 0.55f * (1f - 0.5f * f));
				prev = p;
			}
		}
	}

	/** Spin Quake's cone: three spinning arcs racing out through it, and its two edges flickering. {@code t} 0..1 over its life. */
	private static void quakeCone(VertexConsumer vc, Matrix4f m, Vec3 cam, Quake q, float t, float time) {
		Vec3 o = q.c.add(0, 0.08, 0).subtract(cam);
		float face = (float) Mth.atan2(q.dir.z, q.dir.x);
		float half = (float) Math.toRadians(SpinConfig.QUAKE_CONE_DEG);
		float range = (float) SpinConfig.QUAKE_RANGE;
		float alpha = 0.8f * (1f - t);
		for (int k = 0; k < 3; k++) {
			float d = range * Mth.clamp(t * 1.4f - k * 0.18f, 0f, 1f);
			if (d < 0.3f) {
				continue;
			}
			int seg = 14;
			float wob = Mth.sin(time * 0.8f + k) * 0.15f;
			for (int i = 0; i < seg; i++) {
				float a0 = face - half + wob + 2 * half * i / seg, a1 = face - half + wob + 2 * half * (i + 1) / seg;
				float in = d - 0.45f, out = d;
				Vec3 p1 = o.add(Mth.cos(a0) * in, 0, Mth.sin(a0) * in), p2 = o.add(Mth.cos(a0) * out, 0.15, Mth.sin(a0) * out);
				Vec3 p3 = o.add(Mth.cos(a1) * out, 0.15, Mth.sin(a1) * out), p4 = o.add(Mth.cos(a1) * in, 0, Mth.sin(a1) * in);
				quad(vc, m, p1, p2, p3, p4, 1f, 0.8f, 0.3f, alpha * (k == 0 ? 1f : 0.6f));
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			float a = face + side * half;
			Vec3 tip = o.add(Mth.cos(a) * range * Math.min(1f, t * 1.4f), 0, Mth.sin(a) * range * Math.min(1f, t * 1.4f));
			Vec3 w = new Vec3(-Mth.sin(a), 0, Mth.cos(a)).scale(0.06);
			quad(vc, m, o.subtract(w), o.add(w), tip.add(w), tip.subtract(w), 1f, 0.9f, 0.5f, alpha * 0.5f);
		}
	}

	// ---------------------------------------------------------------- primitives (both windings: seen from either side)

	static void quad(VertexConsumer vc, Matrix4f m, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4, float r, float g, float b, float a) {
		vert(vc, m, p1, r, g, b, a);
		vert(vc, m, p2, r, g, b, a);
		vert(vc, m, p3, r, g, b, a);
		vert(vc, m, p4, r, g, b, a);
		vert(vc, m, p4, r, g, b, a);
		vert(vc, m, p3, r, g, b, a);
		vert(vc, m, p2, r, g, b, a);
		vert(vc, m, p1, r, g, b, a);
	}

	private static void vert(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
		vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
	}

	static void ring(VertexConsumer vc, Matrix4f m, float inner, float outer, float r, float g, float b, float a) {
		int sides = 40;
		for (int i = 0; i < sides; i++) {
			float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			vc.addVertex(m, c0 * inner, 0f, s0 * inner).setColor(r, g, b, a * 0.3f);
			vc.addVertex(m, c0 * outer, 0f, s0 * outer).setColor(r, g, b, a);
			vc.addVertex(m, c1 * outer, 0f, s1 * outer).setColor(r, g, b, a);
			vc.addVertex(m, c1 * inner, 0f, s1 * inner).setColor(r, g, b, a * 0.3f);
			vc.addVertex(m, c1 * inner, 0f, s1 * inner).setColor(r, g, b, a * 0.3f);
			vc.addVertex(m, c1 * outer, 0f, s1 * outer).setColor(r, g, b, a);
			vc.addVertex(m, c0 * outer, 0f, s0 * outer).setColor(r, g, b, a);
			vc.addVertex(m, c0 * inner, 0f, s0 * inner).setColor(r, g, b, a * 0.3f);
		}
	}
}
