package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.data.ShangState;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: how each ring gets from where the server says it was to where it says it is now. A ring slides down the forearm and
 * off the hand, flies its own curved, spinning way, and coming home it swoops round to the hand, slides up the arm, goes a little too far,
 * settles back and rings. Nothing ever jumps: every change starts from where the ring is drawn right now. Runs on this client's clock, so
 * a slow server only makes the pauses longer.
 */
public final class RingFlight {
	/** Model pixels down the arm: the five places, the wrist first; and just past the finger tips, where a ring leaves and arrives. */
	static final float[] SLOT = { 8.65f, 7.65f, 6.65f, 5.65f, 4.65f };
	static final float OFF_HAND = 13.6f;
	/** Ticks to slide off, and to slide up again. */
	static final double SLIDE_OFF = 1.7, SLIDE_ON = 3.2;
	private static final int ARM = 0, OUT = 1, RETURN = 2;

	/** One ring as it is drawn. */
	static final class View {
		Ring state = Ring.ON_ARM;
		int phase = ARM;
		/** When this phase begins (this client's clock; later than now = it still waits). */
		double since;
		double dur;
		boolean fromArm, ghost, /** in the middle of an energy ring, racing */ racing;
		// where the phase began
		Vec3 p0 = Vec3.ZERO, v0 = Vec3.ZERO;
		final Quaternionf q0 = new Quaternionf();
		float r0, b0;
		double landedAt = -100;
		// this frame: on the arm at {@code y} (model pixels), or out in the world
		boolean onArm = true;
		float y, grow, spin, tilt, heat;
		final RingShapes.Place at = new RingShapes.Place();
		float alpha = 1;
		// the last frames, for its speed and its trail
		Vec3 last;
		double lastTime;
		final Vec3[][] trail = new Vec3[12][2];
		final double[] trailAt = new double[12];
		int trailHead = -1;

		void clearTrail() {
			trailHead = -1;
			java.util.Arrays.fill(trailAt, -1000);
		}
	}

	/** One player's ten rings and his arms. */
	static final class Track {
		final View[] views = new View[RingsState.COUNT];
		/** His colour. */
		RingInk ink = RingInk.of(com.projecthero.mod.shangchi.RingColour.ORANGE);
		/** How full the energy ball was when last seen, and whether it has struck since. */
		float ballK;
		boolean ballSpent = true;
		/** Both forearms: model space (blocks) of the arm part to camera-relative world space, and the camera it was taken from. */
		final Matrix4f[] arm = { new Matrix4f(), new Matrix4f() };
		final Vec3[] cam = { Vec3.ZERO, Vec3.ZERO };
		final double[] armAt = { -100, -100 };
		final Matrix4f[] foot = { new Matrix4f(), new Matrix4f() };
		double footAt = -100;
		Vec3 footCam = Vec3.ZERO, shockDir, shockFrom;
		boolean slim;
		/** First-person hands: the hand pass has its own field of view; the rings near them are drawn this much bigger. */
		float zoom = 1;
		RingsState seen;
		final Map<Integer, double[]> shapeStart = new HashMap<>();
		// a moving construct, smoothed
		Vec3 movePrev, moveNow;
		double moveAt, rolled;
		int moveKind;
		final Stilts stilts = new Stilts();
		double seenAt;
		double clinkAt;

		Track() {
			for (int i = 0; i < views.length; i++) {
				views[i] = new View();
				views[i].clearTrail();
			}
		}

		boolean armFresh(boolean right) {
			return ShangClock.now() - armAt[right ? 0 : 1] < 2;
		}

		/** A point of the forearm, {@code y} model pixels down it, in the world. */
		Vec3 onArm(Player p, boolean right, float y, float partial) {
			int a = right ? 0 : 1;
			if (!armFresh(right)) {
				Vec3 h = p.getPosition(partial).add(RingPaths.hand(p, right).subtract(p.position())), look = p.getViewVector(partial);
				return h.add(look.scale((y - 10) / 16.0));
			}
			Vector3f v = arm[a].transformPosition(new Vector3f((right ? -1 : 1) * (slim ? 0.5f : 1f) / 16f, y / 16f, 0));
			return cam[a].add(v.x, v.y, v.z);
		}

		Vec3 armAxis(Player p, boolean right, float partial) {
			return armFresh(right) ? onArm(p, right, 12, partial).subtract(onArm(p, right, 6, partial)).normalize() : p.getViewVector(partial);
		}

		Vec3 hand(Player p, boolean right, float partial) {
			return onArm(p, right, 11, partial);
		}

		/** The sole of a foot. */
		Vec3 shoe(Player p, boolean right, float partial) {
			if (ShangClock.now() - footAt < 2) {
				Vector3f v = foot[right ? 0 : 1].transformPosition(new Vector3f(0, 12.2f / 16f, 0));
				return footCam.add(v.x, v.y, v.z);
			}
			Vec3 side = RingPaths.side(Vec3.directionFromRotation(0, p.yBodyRot));
			return p.getPosition(partial).add(side.scale(right ? 0.13 : -0.13));
		}

		Vec3 stilt(Player p, boolean right, float partial) {
			return stilts.ground(p, right, partial);
		}

		/** The wheel or the saw, between the server's ticks. */
		Vec3 moving(RingShape sh, float partial) {
			if (movePrev == null || moveKind != sh.kind()) {
				return sh.a();
			}
			return movePrev.lerp(moveNow, Mth.clamp(ShangClock.now() - moveAt, 0, 1.5));
		}

		RingShape shape(int kind) {
			return seen == null ? null : seen.shape(kind);
		}

		double shapeAge(RingShape sh) {
			double[] s = shapeStart.get(sh.kind());
			return s == null ? 0 : ShangClock.now() - s[1];
		}
	}

	private static final Map<UUID, Track> TRACKS = new HashMap<>();

	private RingFlight() {
	}

	static void clear() {
		TRACKS.clear();
		RingLoops.clear();
		RingSparks.clear();
	}

	static Track track(Player p) {
		return TRACKS.computeIfAbsent(p.getUUID(), k -> new Track());
	}

	static Track peek(Player p) {
		return TRACKS.get(p.getUUID());
	}

	/** Once a client tick: what the server says now, and the ones who are gone. */
	static void tick(ClientLevel level) {
		double now = ShangClock.now();
		for (Iterator<Map.Entry<UUID, Track>> it = TRACKS.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			if (level.getPlayerByUUID(e.getKey()) == null && now - e.getValue().seenAt > 40) {
				it.remove();
			}
		}
		for (Player p : level.players()) {
			if (ShangChi.hasRings(p)) {
				Track t = track(p);
				t.stilts.tick(p, t);
			}
		}
	}

	// ---------------------------------------------------------------- the server's word

	static void read(Player p, Track t) {
		double now = ShangClock.now();
		RingsState s = Rings.peek(p);
		boolean first = t.seen == null || now - t.seenAt > 10;
		t.seenAt = now;
		if (s == t.seen) {
			return;
		}
		long game = p.level().getGameTime();
		t.shapeStart.keySet().removeIf(k -> s.shape(k) == null);
		for (RingShape sh : s.shapes()) {
			double[] st = t.shapeStart.get(sh.kind());
			if (st == null || st[0] != sh.at()) {
				t.shapeStart.put(sh.kind(), new double[] { sh.at(), now - (first ? Mth.clamp(game - sh.at(), 0, 4000) : 0) });
				t.movePrev = null;
				t.rolled = 0;
			}
			if (sh.kind() == RingShape.GIANT || sh.kind() == RingShape.SAW) {
				Vec3 was = t.movePrev == null || t.moveKind != sh.kind() ? sh.a() : t.moving(sh, 0);
				if (t.moveNow == null || t.movePrev == null || !t.moveNow.equals(sh.a())) {
					t.rolled += t.movePrev == null ? 0 : sh.a().subtract(t.moveNow).horizontalDistance();
					t.movePrev = was;
					t.moveNow = sh.a();
					t.moveAt = now;
					t.moveKind = sh.kind();
				}
			}
		}
		for (int i = 0; i < RingsState.COUNT; i++) {
			View v = t.views[i];
			Ring r = s.ring(i);
			if (!r.equals(v.state)) {
				change(p, v, r, i, now, game, first, s);
			}
		}
		t.seen = s;
	}

	private static void change(Player p, View v, Ring r, int i, double now, long game, boolean first, RingsState s) {
		v.state = r;
		boolean waiting = v.phase == OUT && now < v.since;
		if (r.home() || r.mode() == Ring.BACK) {
			if (v.phase == ARM || waiting) {
				v.phase = ARM;
			} else if (v.phase == OUT) {
				if (first) {
					v.phase = ARM;
					return;
				}
				snapshot(v);
				v.phase = RETURN;
				v.since = now + (r.home() ? 0 : Mth.clamp(r.at() - game, 0, 20));
				v.dur = r.home() ? 10 : Math.max(8, r.ticks());
				v.ghost = r.ghost();
			}
			return;
		}
		boolean onArm = v.phase == ARM || waiting || v.phase == RETURN && v.onArm;
		snapshot(v);
		v.fromArm = onArm;
		v.phase = OUT;
		// rings called together still leave one after another
		v.since = first ? now - 40 : now + (r.mode() == Ring.SHAPE ? r.idx() * (onArm ? 0.42 : 0.2) : 0);
		if (first && r.mode() != Ring.SHAPE) {
			v.since = now - Mth.clamp(game - r.at(), 0, 4000);
		}
		v.ghost = false;
	}

	private static void snapshot(View v) {
		v.p0 = v.at.pos;
		v.q0.set(v.at.rot);
		v.r0 = v.at.r;
		v.b0 = v.at.half;
	}

	// ---------------------------------------------------------------- where it is this frame

	static void update(Player p, Track t, float partial) {
		read(p, t);
		t.ink = RingInk.of(p);
		double now = ShangClock.now();
		ShangState st = ShangChi.peek(p);
		float warm = st == null ? 0 : (float) Mth.clamp(1 - (p.level().getGameTime() - st.foughtAt) / 60.0, 0, 1) * 0.28f;
		if (ShangChi.charging(p)) {
			warm = 1;
			t.ballK = com.projecthero.mod.shangchi.ShangMoves.palmCharge(p.level().getGameTime() - st.palmStart);
			t.ballSpent = false;
		}
		for (int i = 0; i < RingsState.COUNT; i++) {
			View v = t.views[i];
			boolean right = i < RingsState.PER_ARM;
			float slot = SLOT[i % RingsState.PER_ARM];
			boolean wasArm = v.onArm;
			v.alpha = 1;
			v.racing &= v.phase == OUT;
			switch (v.phase) {
				case OUT -> out(p, t, v, i, right, slot, now, partial, warm);
				case RETURN -> home(p, t, v, i, right, slot, now, partial, warm);
				default -> rest(v, slot, now, warm);
			}
			if (v.onArm) {
				// keep a world place too: a change starts from where it is drawn
				Vec3 at = t.onArm(p, right, v.y, partial);
				v.at.at(at, t.armAxis(p, right, partial), 0.2f * v.grow).spin(v.spin);
				v.last = null;
				if (!wasArm) {
					v.clearTrail();
				}
			} else {
				motion(v, now);
			}
		}
	}

	private static void motion(View v, double now) {
		if (v.last != null && now - v.lastTime > 1.0e-4) {
			Vec3 vel = v.at.pos.subtract(v.last).scale(1 / Math.max(0.02, now - v.lastTime));
			double most = v.racing ? 0.7 : 4; // (out of a racing circle it just leaves, it isn't flung away)
			v.v0 = vel.lengthSqr() > most * most ? vel.normalize().scale(most) : vel;
		} else if (v.last == null) {
			v.v0 = Vec3.ZERO;
		}
		v.last = v.at.pos;
		v.lastTime = now;
		if (v.trailHead < 0 || now - v.trailAt[v.trailHead] > 0.45) {
			v.trailHead = (v.trailHead + 1) % v.trail.length;
			v.trailAt[v.trailHead] = now;
			Vector3f rim = v.at.rot.transform(new Vector3f(v.at.r, 0, 0));
			v.trail[v.trailHead][0] = v.at.pos.add(rim.x, rim.y, rim.z);
			v.trail[v.trailHead][1] = v.at.pos.subtract(rim.x, rim.y, rim.z);
		}
	}

	/** On his arm: still, or just back and settling. */
	private static void rest(View v, float slot, double now, float warm) {
		double a = now - v.landedAt;
		v.onArm = true;
		v.y = slot - (a < 14 ? (float) (0.9 * Math.exp(-a * 0.42) * Math.cos(a * 1.5)) : 0);
		v.grow = 1 + (a < 10 ? (float) (0.10 * Math.exp(-a * 0.5)) : 0);
		v.tilt = a < 14 ? (float) (0.22 * Math.exp(-a * 0.35) * Math.sin(a * 1.9)) : 0;
		v.spin = 0;
		v.heat = Math.max(warm, a < 30 ? (float) (1 - a / 30) : 0);
	}

	private static void out(Player p, Track t, View v, int i, boolean right, float slot, double now, float partial, float warm) {
		double age = now - v.since;
		if (age < 0) {
			rest(v, slot, now, warm);
			v.heat = Math.max(v.heat, (float) Mth.clamp(1 + age / 2, 0, 1)); // it lights up before it goes
			return;
		}
		RingShape sh = v.state.mode() == Ring.SHAPE ? t.shape(v.state.shape()) : null;
		v.heat = 1;
		if (sh != null && sh.kind() == RingShape.GAUNTLETS) {
			gauntlet(p, t, v, sh, i, age, right, slot, partial);
			return;
		}
		if (v.fromArm && age < SLIDE_OFF) {
			float k = (float) (age / SLIDE_OFF);
			v.onArm = true;
			v.y = Mth.lerp(k * k * (1.6f - 0.6f * k), slot, OFF_HAND);
			v.grow = 1 + 0.35f * k;
			v.spin = k * 1.5f;
			v.tilt = 0;
			return;
		}
		v.onArm = false;
		double fly = v.fromArm ? age - SLIDE_OFF : age;
		if (v.state.mode() == Ring.SHAPE) {
			if (sh == null) {
				v.at.pos = v.p0; // it's over; the way home is about to come
				return;
			}
			RingShapes.place(p, t, sh, v.state.idx(), t.shapeAge(sh), partial, v.at);
		} else {
			RingShape hung = v.state.mode() != Ring.PLACED ? null : t.shape(RingShape.BRIDGE) != null ? t.shape(RingShape.BRIDGE)
					: t.shape(RingShape.LADDER) != null ? t.shape(RingShape.LADDER) : t.shape(RingShape.LAUNCHER);
			if (hung != null) {
				RingLoops.place(p, t, hung, RingLoops.hung(t, i), t.shapeAge(hung), partial, v.at);
				sh = hung;
			} else {
				RingShapes.alone(v.state, i, age, v.at);
			}
		}
		Vec3 from = v.fromArm ? t.onArm(p, right, OFF_HAND, partial) : v.p0;
		double dist = from.distanceTo(v.at.pos);
		boolean chain = sh != null && (RingShape.chain(sh.kind()) || sh.kind() == RingShape.WHIP);
		double blend = chain ? 2.0 : v.state.mode() == Ring.SHOT ? 3.0 : Mth.clamp(3 + dist * 0.45, 3.5, 11);
		double k = fly / blend;
		v.racing = k >= 1 && sh != null && RingLoops.of(p, t, sh, t.shapeAge(sh), partial) != null;
		if (k < 1) {
			double w = k * k * (3 - 2 * k);
			if (v.fromArm && !chain) {
				w = 1 - Math.pow(1 - k, 2.2); // it bursts off the hand
			}
			Vec3 d = v.at.pos.subtract(from), side = RingPaths.side(d), up = side.cross(d.lengthSqr() < 1.0e-6 ? side : d.normalize());
			double bow = chain || v.state.mode() == Ring.SHOT ? 0 : Math.sin(Math.PI * w) * Math.min(1.1, dist * 0.22), a = i * 2.4;
			v.at.pos = from.lerp(v.at.pos, w).add(side.scale(Math.cos(a) * bow)).add(up.scale(Math.abs(Math.sin(a)) * bow));
			float f = (float) w;
			if (v.fromArm) {
				Quaternionf q = RingMesh.along(t.armAxis(p, right, partial));
				v.at.rot.set(q.slerp(v.at.rot, f));
				v.at.r = Mth.lerp(f, 0.24f * near(p, t, from), v.at.r);
			} else {
				v.at.rot.set(new Quaternionf(v.q0).slerp(v.at.rot, f));
				v.at.r = Mth.lerp(f, v.r0, v.at.r);
				v.at.half = Mth.lerp(f, v.b0, v.at.half);
			}
		}
	}

	/** All ten round his fists: five on each, big and turning. */
	private static void gauntlet(Player p, Track t, View v, RingShape sh, int i, double age, boolean right, float slot, float partial) {
		float to = 11.0f - (i % 5) * 1.25f;
		double k = Mth.clamp(age / 6, 0, 1), e = 1 - Math.pow(1 - k, 3) * Math.cos(k * 5);
		if (!v.fromArm) { // from another construct: fly to the hand first
			if (k < 1) {
				Vec3 at = t.onArm(p, right, to, partial);
				v.onArm = false;
				double w = k * k * (3 - 2 * k);
				v.at.at(v.p0.lerp(at, w), t.armAxis(p, right, partial), Mth.lerp((float) w, v.r0, 0.27f));
				v.at.rot.set(new Quaternionf(v.q0).slerp(v.at.rot, (float) w));
				return;
			}
			e = 1;
		}
		v.onArm = true;
		v.y = (float) Mth.lerp(e, slot, to);
		v.grow = 1 + 0.42f * (float) e + 0.05f * Mth.sin((float) age * 0.4f + i);
		v.spin = (float) (age * (i % 2 == 0 ? 0.22 : -0.22));
		v.tilt = 0.07f * Mth.sin((float) age * 0.23f + i * 2);
	}

	private static void home(Player p, Track t, View v, int i, boolean right, float slot, double now, float partial, float warm) {
		double age = now - v.since, travel = Math.max(4, v.dur - SLIDE_ON);
		v.heat = 1;
		if (age >= travel) {
			double k = (age - travel) / SLIDE_ON;
			if (k >= 1) {
				v.phase = ARM;
				v.landedAt = now;
				rest(v, slot, now, warm);
				land(p, t, i, right, slot, partial);
				return;
			}
			v.onArm = true;
			v.y = (float) Mth.lerp(1 - Math.pow(1 - k, 1.8), OFF_HAND, slot - 0.9f);
			v.grow = (float) Mth.lerp(k, 1.35, 1.1);
			v.spin = (float) ((1 - k) * 2);
			v.tilt = 0;
			return;
		}
		v.onArm = false;
		Vec3 gate = t.onArm(p, right, OFF_HAND, partial), axis = t.armAxis(p, right, partial);
		float r1 = 0.25f * near(p, t, gate);
		if (age < 0) { // waits its turn, hovering
			v.at.pos = v.p0.add(0, Math.sin(now * 0.4 + i) * 0.02, 0);
			v.at.rot.set(v.q0).rotateY((float) (age * 0.2));
			v.at.r = v.r0;
			v.at.half = v.b0;
			return;
		}
		double u = age / travel;
		if (v.ghost) { // it can't come through: it burns out there and forms again in front of his hand
			double half = 0.5;
			if (u < half) {
				float k = (float) (u / half);
				v.at.pos = v.p0;
				v.at.rot.set(v.q0).rotateY(k * k * 5);
				v.at.r = v.r0 * (1 - k);
				v.at.half = v.b0 * (1 - k);
				RingSparks.burn(v.at, now, i, t.ink);
				return;
			}
			float k = (float) ((u - half) / (1 - half));
			v.at.at(gate.add(axis.scale(0.5 * (1 - k))), axis, r1 * k).spin((1 - k) * 6);
			if (v.trailHead >= 0 && v.last != null && v.last.distanceToSqr(v.at.pos) > 4) {
				v.clearTrail();
				v.last = null;
			}
			RingSparks.burn(v.at, now, i, t.ink);
			return;
		}
		double e = Math.pow(u, 1.25);
		double dist = v.p0.distanceTo(gate);
		// it swings out on the way it was going, round, and in from in front of the hand
		Vec3 d = gate.subtract(v.p0), side = RingPaths.side(d);
		Vec3 m0 = v.v0.scale(Math.min(travel * 0.45, 4)).add(side.scale((i % 2 == 0 ? 1 : -1) * Math.min(3.0, 0.4 + dist * 0.28))).add(0, Math.min(1.6, dist * 0.14), 0);
		Vec3 m1 = axis.scale(-Math.min(3.5, 0.8 + dist * 0.35));
		double e2 = e * e, e3 = e2 * e;
		v.at.pos = v.p0.scale(2 * e3 - 3 * e2 + 1).add(m0.scale(e3 - 2 * e2 + e)).add(gate.scale(-2 * e3 + 3 * e2)).add(m1.scale(e3 - e2));
		Quaternionf in = RingMesh.along(axis).rotateY((float) ((1 - e) * 5));
		Quaternionf free = new Quaternionf(v.q0).rotateY((float) (age * 0.8)).rotateX((float) (Math.sin(Math.PI * e) * (1.1 + i * 0.13)));
		v.at.rot.set(free.slerp(in, (float) Mth.clamp((e - 0.45) / 0.5, 0, 1)));
		float open = (float) Mth.clamp(e * 1.4, 0, 1);
		v.at.r = Mth.lerp((float) e, Mth.lerp(open, v.r0, RingShapes.FLY), r1);
		v.at.half = Mth.lerp(open, v.b0, v.at.r * RingShapes.BAND);
	}

	/** Near the first-person hands a ring is drawn in their field of view. */
	private static float near(Player p, Track t, Vec3 at) {
		return t.zoom;
	}

	private static void land(Player p, Track t, int i, boolean right, float slot, float partial) {
		Vec3 at = t.onArm(p, right, slot, partial), axis = t.armAxis(p, right, partial);
		RingSparks.clink(at, axis, p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson(), t.ink);
		double now = ShangClock.now();
		if (now - t.clinkAt > 0.8) {
			t.clinkAt = now;
			var rnd = p.level().random;
			p.level().playLocalSound(at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.28f, 1.75f + (i % 5) * 0.06f + rnd.nextFloat() * 0.08f, false);
			p.level().playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35f, 1.3f + (i % 5) * 0.12f, false);
		}
	}

	/** The wheel's height, for the stilts' poses. */
	static boolean stilts(Player p) {
		return Rings.peek(p).shape(RingShape.STILTS) != null;
	}

	/** Where the two stacks of rings stand: a foot is planted, and steps when he has gone too far from it. */
	static final class Stilts {
		private final Vec3[] from = new Vec3[2], to = new Vec3[2];
		private final double[] at = new double[2];
		private static final double STEP = 5;

		void tick(Player p, Track t) {
			RingShape sh = Rings.peek(p).shape(RingShape.STILTS);
			if (sh == null) {
				from[0] = null;
				return;
			}
			double now = ShangClock.now();
			Vec3 vel = p.position().subtract(p.xo, p.yo, p.zo);
			vel = new Vec3(vel.x, 0, vel.z);
			Vec3 side = RingPaths.side(Vec3.directionFromRotation(0, p.yBodyRot));
			for (int f = 0; f < 2; f++) {
				Vec3 want = p.position().add(side.scale(f == 0 ? 0.32 : -0.32)).add(vel.scale(7));
				Vec3 g = RingConstructs.groundUnder(p, want.add(0, 0.6, 0), 18);
				want = g == null ? want.add(0, -4, 0) : g;
				if (from[0] == null || f == 1 && from[1] == null) {
					from[f] = to[f] = want;
					at[f] = now - STEP;
					if (f == 0) {
						from[1] = null;
					}
					continue;
				}
				double off = to[f].subtract(want).horizontalDistance();
				boolean other = now - at[1 - f] >= STEP * 0.8, still = vel.lengthSqr() < 1.0e-4;
				if (now - at[f] >= STEP && other && (off > (still ? 0.25 : 1.1) || Math.abs(to[f].y - want.y) > 0.6 && off > 0.1)) {
					from[f] = to[f];
					to[f] = want;
					at[f] = now;
				} else if (off > 5) {
					from[f] = to[f] = want;
				}
			}
		}

		Vec3 ground(Player p, boolean right, float partial) {
			int f = right ? 0 : 1;
			if (from[f] == null || to[f] == null) {
				Vec3 g = RingConstructs.groundUnder(p, p.getPosition(partial).add(0, 0.5, 0), 14);
				return g == null ? p.getPosition(partial).add(0, -1, 0) : g;
			}
			double k = Mth.clamp((ShangClock.now() - at[f]) / STEP, 0, 1), e = k * k * (3 - 2 * k);
			return from[f].lerp(to[f], e).add(0, Math.sin(Math.PI * k) * Math.min(1.0, from[f].distanceTo(to[f]) * 0.45), 0);
		}
	}
}
