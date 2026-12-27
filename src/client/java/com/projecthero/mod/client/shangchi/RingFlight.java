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
import com.projecthero.mod.shangchi.rings.RingHome;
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
 * off the hand, flies its own curved, spinning way, and comes home by {@link RingHome}: over the hand and up the arm, a little too far,
 * settles back and rings. Nothing ever jumps: every change starts from where the ring is drawn right now. Runs on this client's clock, so
 * a slow server only makes the pauses longer.
 */
public final class RingFlight {
	/** Model pixels down the arm: the five places, the wrist first; and just past the finger tips, where a ring leaves and arrives. */
	static final float[] SLOT = { 8.65f, 7.65f, 6.65f, 5.65f, 4.65f };
	static final float OFF_HAND = RingHome.OFF_HAND;
	/** Ticks to slide off. */
	static final double SLIDE_OFF = 1.7;
	private static final int ARM = 0, OUT = 1, RETURN = 2;

	/** One ring as it is drawn. */
	static final class View {
		Ring state = Ring.ON_ARM;
		int phase = ARM;
		/** When this phase begins (this client's clock; later than now = it still waits). */
		double since;
		double dur;
		/** Its flight home ({@link #RETURN}); null as long as it does something else first. */
		RingHome flight;
		/** It flies this frame. */
		boolean flies;
		/** Which forearm it is on (or left): its own, but for the Dragon Palm. */
		boolean right;
		/** On his arm it slides from here to its place (a move that kept it on the arm is over). */
		float from;
		double fromAt = -100;
		boolean fromArm, ghost, /** in the middle of an energy ring, racing */ racing;
		// where the phase began
		Vec3 p0 = Vec3.ZERO, v0 = Vec3.ZERO;
		final Quaternionf q0 = new Quaternionf();
		float r0, b0;
		double landedAt = -100;
		/** The heap it last clinked down on. */
		long clinked = -1;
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
		/** Those on their way home, together: none ever inside another. */
		final RingHome.Flock flock = new RingHome.Flock();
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
		/** Third person's leg or first person's, a kick's. */
		float footZoom = 1;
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
		/** Each arm held out for the rings that come home, 0..1. */
		final float[] reach = new float[2];
		double reachAt;

		Track() {
			for (int i = 0; i < views.length; i++) {
				views[i] = new View();
				views[i].clearTrail();
				views[i].right = i < RingsState.PER_ARM;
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

		/** The arm as a ring coming home needs it. */
		RingHome.Arm homeArm(Player p, boolean right, float partial) {
			Vec3 gate = onArm(p, right, OFF_HAND, partial), axis = armAxis(p, right, partial), feet = p.getPosition(partial);
			Vec3 side = RingPaths.side(Vec3.directionFromRotation(0, p.getViewYRot(partial)));
			double height = p.getBbHeight();
			float size = 0.25f * zoom;
			return new RingHome.Arm() {
				@Override
				public Vec3 gate() {
					return gate;
				}

				@Override
				public Vec3 axis() {
					return axis;
				}

				@Override
				public Vec3 feet() {
					return feet;
				}

				@Override
				public double height() {
					return height;
				}

				@Override
				public Vec3 side() {
					return side;
				}

				@Override
				public boolean right() {
					return right;
				}

				@Override
				public float size() {
					return size;
				}
			};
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

		/** A point of the lower leg, {@code y} model pixels down it, in the world. */
		Vec3 leg(Player p, boolean right, float y, float partial) {
			if (ShangClock.now() - footAt < 2) {
				Vector3f v = foot[right ? 0 : 1].transformPosition(new Vector3f(0, y / 16f, 0));
				return footCam.add(v.x, v.y, v.z);
			}
			Vec3 f = Vec3.directionFromRotation(0, p.getViewYRot(partial)), side = RingPaths.side(f);
			return p.getPosition(partial).add(side.scale(right ? 0.13 : -0.13)).add(0, (12.2 - y) / 16.0, 0);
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
			if (sh.kind() == RingShape.GIANT || sh.kind() == RingShape.SAW || sh.kind() == RingShape.STORM || sh.kind() == RingShape.CANNON && sh.val() > 0) {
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
		Ring was = v.state;
		v.state = r;
		boolean waiting = v.phase == OUT && now < v.since;
		if ((r.home() || r.mode() == Ring.BACK && r.how() != Ring.FORM) && v.phase == OUT && v.onArm && v.right == i < RingsState.PER_ARM) {
			v.phase = ARM; // the move left it on his arm: it just slides back into its place
			v.from = v.y;
			v.fromAt = now;
			v.landedAt = -100;
			return;
		}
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
				v.flight = null;
				v.since = now + (r.home() ? 0 : Mth.clamp(r.at() - game, 0, 20));
			}
			if (v.phase == RETURN) {
				if (r.home()) {
					if (v.flight != null) {
						v.flight.hurry();
					}
				} else if (v.flight != null && !v.flight.waits() && !v.flight.onArm() && !r.ghost()) {
					if (r.at() == was.at()) {
						v.flight.further(r.way());
					} else {
						v.flight.turn(v.v0, r.way());
					}
				}
				v.ghost = r.ghost();
				if (v.ghost) {
					snapshot(v);
					v.flight = null;
					v.since = now;
					v.dur = r.ticks();
				}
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
		for (int i = 0; i < RingsState.COUNT; i++) {
			if (t.views[i].phase != OUT) {
				t.views[i].right = i < RingsState.PER_ARM;
			}
		}
		read(p, t);
		t.ink = RingInk.of(p);
		double now = ShangClock.now();
		ShangState st = ShangChi.peek(p);
		float warm = st == null ? 0 : (float) Mth.clamp(1 - (p.level().getGameTime() - st.foughtAt) / 60.0, 0, 1) * 0.28f;
		reach(p, t, now);
		if (ShangChi.charging(p)) {
			warm = 1;
			t.ballK = com.projecthero.mod.shangchi.ShangMoves.palmCharge(p.level().getGameTime() - st.palmStart);
			t.ballSpent = false;
		}
		RingHome.Arm[] arms = { t.homeArm(p, true, partial), t.homeArm(p, false, partial) };
		java.util.List<RingHome> flying = new java.util.ArrayList<>(RingsState.COUNT);
		for (int i = 0; i < RingsState.COUNT; i++) {
			View v = t.views[i];
			v.flies = v.phase == RETURN && sets(p, t, v, i, now, partial, arms[i < RingsState.PER_ARM ? 0 : 1]);
			if (v.flies) {
				flying.add(v.flight);
			}
		}
		t.flock.step(now, arms[0], arms[1], flying);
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
				Vec3 at = t.onArm(p, v.right, v.y, partial);
				v.at.at(at, t.armAxis(p, v.right, partial), 0.2f * v.grow).spin(v.spin);
				v.last = null;
				if (!wasArm) {
					v.clearTrail();
				}
			} else {
				v.at.r = RingPaths.fit(v.at.r);
				motion(v, now);
			}
		}
	}

	/** The rings come home: that arm goes out for them, and down again when the last one sits. */
	private static void reach(Player p, Track t, double now) {
		float dt = (float) Mth.clamp(now - t.reachAt, 0, 3);
		t.reachAt = now;
		for (int a = 0; a < 2 && dt > 0; a++) {
			boolean want = false;
			for (int k = 0; k < RingsState.PER_ARM; k++) {
				View v = t.views[a * RingsState.PER_ARM + k];
				want |= v.phase == RETURN && (v.flight != null ? v.flight.left() < 11 : v.ghost && now - v.since > v.dur * 0.3) || v.phase == ARM && now - v.landedAt < 2.5;
			}
			t.reach[a] = Mth.clamp(t.reach[a] + (want ? dt * 0.24f : -dt * 0.13f), 0, 1);
		}
	}

	/** How far he holds that arm out for his rings, 0..1, eased. */
	static float reach(Player p, boolean right) {
		Track t = peek(p);
		float k = t == null ? 0 : t.reach[right ? 0 : 1];
		return k * k * (3 - 2 * k);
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

	/** How far a ring opens {@code y} pixels down the arm: wide only while it passes over the hand. */
	private static float open(float y) {
		float k = Mth.clamp((y - 9.2f) / (OFF_HAND - 9.2f), 0, 1);
		return 1 + 0.35f * k * (2 - k);
	}

	/** On his arm: still, or just back and settling. */
	private static void rest(View v, float slot, double now, float warm) {
		double a = now - v.landedAt;
		v.onArm = true;
		v.y = slot - (a < 14 ? (float) (0.9 * Math.exp(-a * 0.42) * Math.cos(a * 1.5)) : 0);
		double b = now - v.fromAt;
		if (b < 4) {
			double k = Math.max(0, b) / 4;
			v.y = (float) Mth.lerp(k * k * (3 - 2 * k), v.from, slot);
		}
		v.grow = 1 + (a < 10 ? (float) (0.03 * Math.exp(-a * 0.5)) : 0);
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
		v.right = right;
		if (sh != null && sh.kind() == RingShape.CHARGE) {
			gather(p, t, v, i, age, right, slot, partial);
			return;
		}
		if (sh != null && sh.kind() == RingShape.GAUNTLETS) {
			gauntlet(p, t, v, sh, i, age, right, slot, partial);
			return;
		}
		if (v.fromArm && age < SLIDE_OFF) {
			float k = (float) (age / SLIDE_OFF);
			v.onArm = true;
			v.y = Mth.lerp(k * k * (1.6f - 0.6f * k), slot, OFF_HAND);
			v.grow = open(v.y);
			v.spin = k * 1.5f;
			v.tilt = 0;
			return;
		}
		v.onArm = false;
		double fly = v.fromArm ? age - SLIDE_OFF : age;
		if (v.state.mode() == Ring.GONE) {
			circle(p, i, fly, partial, v.at);
			float left = (float) Mth.clamp((Ring.CIRCLE - fly) / 5, 0, 1);
			v.at.r *= left;
			v.at.half *= left;
			if (fly > Ring.CIRCLE) {
				v.at.r = 0;
				v.clearTrail();
				return;
			}
			if (left < 1) {
				RingSparks.burn(v.at, now, i, t.ink);
			}
		} else if (v.state.mode() == Ring.PILE) {
			pile(p, t, v, fly, i);
			if (fly >= v.state.ticks()) {
				return;
			}
		} else if (v.state.mode() == Ring.SHAPE) {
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
		double blend = chain ? 2.0 : v.state.mode() == Ring.SHOT ? 3.0 : v.state.mode() == Ring.PILE ? v.state.ticks() : v.state.mode() == Ring.GONE ? 5 : Mth.clamp(3 + dist * 0.45, 3.5, 11);
		double k = fly / blend;
		v.racing = k >= 1 && sh != null && RingLoops.of(p, t, sh, t.shapeAge(sh), partial) != null;
		if (k < 1) {
			double w = k * k * (3 - 2 * k);
			if (v.fromArm && !chain) {
				w = 1 - Math.pow(1 - k, 2.2); // it bursts off the hand
			}
			if (v.fromArm) { // straight off the finger tips first, then its own way
				v.at.pos = v.at.pos.add(t.armAxis(p, right, partial).scale(Math.min(1.2, dist * 0.5) * k * (1 - k) * (1 - k) * 4));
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

	/** H: once round him, at the height of his chest, a little before him. */
	private static void circle(Player p, int i, double age, float partial, RingShapes.Place out) {
		Vec3 f = Vec3.directionFromRotation(0, p.getViewYRot(partial)), side = RingPaths.side(f);
		double k = Mth.clamp(age / Ring.CIRCLE, -1, 1.2), a = (i < 5 ? 1 : -1) * (0.5 + k * Math.PI * 2 - (i % 5) * 0.17), r = 1.15;
		Vec3 at = p.getPosition(partial).add(0, 1.05 + 0.12 * Math.sin(a * 2 + i) + (i % 5) * 0.03, 0).add(side.scale(Math.sin(a) * r)).add(f.scale(Math.cos(a) * r + 0.25));
		Vec3 way = side.scale(Math.cos(a)).subtract(f.scale(Math.sin(a)));
		out.at(at, way, 0.24f).spin(age * 0.5 + i);
	}

	/** Where each ring of the heap lies: how far out, which way, how high, how steep. */
	private static final float[][] HEAP = { { 0.30f, 0f, 0.05f, 4 }, { 0.32f, 1.35f, 0.05f, 7 }, { 0.29f, 2.5f, 0.06f, 5 }, { 0.33f, 3.8f, 0.05f, 3 }, { 0.30f, 5.0f, 0.06f, 8 },
			{ 0.16f, 0.7f, 0.15f, 22 }, { 0.17f, 2.9f, 0.16f, 26 }, { 0.15f, 5.1f, 0.15f, 19 }, { 0.44f, 4.4f, 0.20f, 72 }, { 0.03f, 1f, 0.26f, 14 } };

	/** Ring {@code k} of a heap at {@code spot}, {@code fallen} ticks after it began to fall on it: it bounces, wobbles and lies still. */
	static void heap(Vec3 spot, int k, double fallen, RingShapes.Place out) {
		float[] h = HEAP[k % HEAP.length];
		double y = 0, t = Math.max(0, fallen), high = HIGH, g = 0.075, first = Math.sqrt(2 * high / g);
		if (t < first) {
			y = high - g * t * t / 2;
		} else {
			t -= first;
			for (int b = 0; b < 3; b++) {
				high *= 0.2;
				double up = 2 * Math.sqrt(2 * high / g);
				if (t < up) {
					y = Math.sqrt(2 * high * g) * t - g * t * t / 2;
					break;
				}
				t -= up;
			}
		}
		double loose = Math.exp(-Math.max(0, fallen - first) * 0.22), wob = loose * (0.5 * Math.sin(fallen * 1.1 + k));
		double tilt = Math.toRadians(h[3]) + wob, a = h[1] * 1.0 + k;
		Vec3 axis = new Vec3(Math.sin(tilt) * Math.cos(a), Math.cos(tilt), Math.sin(tilt) * Math.sin(a));
		out.at(spot.add(Math.cos(h[1]) * h[0], h[2] + y, Math.sin(h[1]) * h[0]), axis, 0.21f).spin(k * 1.3 + loose * 2);
	}

	private static final double HIGH = 1.1;

	/** Shift + H: over to the spot, and down on the heap. */
	private static void pile(Player p, Track t, View v, double fly, int i) {
		double fallen = fly - v.state.ticks();
		heap(v.state.b(), v.state.idx(), fallen, v.at);
		v.heat = fallen < 0 ? 1 : (float) Math.max(0.16 + 0.05 * Math.sin(ShangClock.now() * 0.07 + i), 1 - fallen / 25);
		if (fallen >= 0) {
			v.at.half = Mth.lerp((float) Math.min(1, fallen / 3), 0.05f, 0.045f);
			double first = Math.sqrt(2 * HIGH / 0.075);
			if (fallen >= first && fallen < first + 2 && v.clinked != v.state.at()) {
				v.clinked = v.state.at();
				RingSparks.clink(v.at.pos, new Vec3(0, 1, 0), false, t.ink);
				p.level().playLocalSound(v.at.pos.x, v.at.pos.y, v.at.pos.z, SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 0.7f, 1.4f + (i % 5) * 0.1f, false);
				p.level().playLocalSound(v.at.pos.x, v.at.pos.y, v.at.pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 0.9f + (i % 5) * 0.14f, false);
			}
		}
	}

	/** Z held: all ten on the right arm. Its own five close up; the other five leave his left hand, fly over and slide on between them. */
	private static void gather(Player p, Track t, View v, int i, double age, boolean own, float slot, float partial) {
		int k = i % 5;
		float to = own ? 4.4f + (4 - k) * 1.72f : 5.26f + (4 - k) * 1.72f;
		v.spin = (float) (age * 0.16 * (own ? 1 : -1));
		v.tilt = 0.05f * Mth.sin((float) age * 0.3f + i);
		v.grow = 1;
		if (own && v.fromArm) {
			double w = Mth.clamp(age / 5, 0, 1);
			v.right = v.onArm = true;
			v.y = (float) Mth.lerp(w * w * (3 - 2 * w), slot, to);
			return;
		}
		double off = v.fromArm ? SLIDE_OFF : 0, over = age - off;
		if (over < 0) {
			v.onArm = true;
			v.right = own;
			v.y = (float) Mth.lerp(age / SLIDE_OFF, slot, OFF_HAND);
			v.grow = open(v.y);
			return;
		}
		if (over < 6) {
			Vec3 from = v.fromArm ? t.onArm(p, own, OFF_HAND, partial) : v.p0, at = t.onArm(p, true, OFF_HAND, partial), side = RingPaths.side(p.getViewVector(partial));
			Vec3 ax = t.armAxis(p, own, partial), bx = t.armAxis(p, true, partial);
			double w = over / 6, e = w * w * (3 - 2 * w);
			v.onArm = false;
			Vec3 pos = from.lerp(at, e).add(ax.scale(0.9 * w * (1 - w) * (1 - w) * 2)).add(bx.scale(1.1 * w * w * (1 - w) * 2)).add(0, 0.3 * Math.sin(Math.PI * w), 0);
			Vec3 axis = ax.scale(1 - e).add(bx.scale(-e)).add(side.scale(-Math.sin(Math.PI * w)));
			v.at.at(pos, axis.lengthSqr() < 1.0e-6 ? side : axis.normalize(), 0.23f * near(p, t, pos)).spin(over * 0.6);
			return;
		}
		double w = Mth.clamp((over - 6) / 3, 0, 1);
		v.right = v.onArm = true;
		v.y = (float) Mth.lerp(1 - (1 - w) * (1 - w), OFF_HAND, to);
		v.grow = Math.min(open(v.y), Mth.lerp((float) w, 1.35f, 1));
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

	/** It is on its way home: does it fly this frame ({@code v.flight}), or is it still busy with something else (then it is put there)? */
	private static boolean sets(Player p, Track t, View v, int i, double now, float partial, RingHome.Arm arm) {
		double age = now - v.since;
		RingHome.Sight sight = RingHome.Sight.of(p.level(), p);
		double pace = com.projecthero.mod.shangchi.item.ShangOutfitItem.ringReturn(p);
		if (v.ghost) {
			ghost(v, i, age, now, arm, sight, t.ink);
			if (age >= v.dur) {
				v.ghost = false;
				v.flight = new RingHome(sight, i, v.at.pos, Vec3.ZERO, java.util.List.of(), pace).was(v.at.rot, v.at.r, v.at.half);
			}
			return false;
		}
		Ring r = v.state;
		boolean hangs = age < 0 || r.mode() == Ring.BACK && r.how() == Ring.WAIT;
		if (v.flight == null) {
			if (r.how() == Ring.FORM && age < Ring.CIRCLE) { // out of the light, once round him, and then on
				v.onArm = false;
				if (age <= 0) {
					v.at.r = 0;
					v.clearTrail();
					v.last = null;
					return false;
				}
				circle(p, i, age - Ring.CIRCLE, partial, v.at);
				float in = (float) Mth.clamp(age / 5, 0, 1);
				v.at.r *= in;
				v.at.half *= in;
				if (in < 1) {
					RingSparks.burn(v.at, now, i, t.ink);
				}
				v.p0 = v.at.pos;
				v.q0.set(v.at.rot);
				v.r0 = v.at.r;
				v.b0 = v.at.half;
				return false;
			}
			boolean afar = !hangs && r.mode() == Ring.BACK && r.how() == Ring.AFAR;
			if (afar) { // it comes into view on the side it lies on, each in its own place
				double w = i * 2.4;
				v.p0 = r.a().add(Math.cos(w) * 1.4, Math.sin(w * 1.7) * 0.9, Math.sin(w) * 1.4);
				v.r0 = 0;
				v.clearTrail();
				v.last = null;
			}
			v.flight = new RingHome(sight, i, v.p0, hangs ? Vec3.ZERO : afar ? r.a().subtract(p.getEyePosition()).normalize().scale(-RingPaths.FAST) : v.v0, r.way(), pace)
					.was(v.q0, v.r0, v.b0);
			if (hangs) {
				v.flight.waiting(); // it hangs there, turning, till it goes
			}
			if (r.home()) {
				v.flight.hurry();
			}
		} else if (v.flight.waits() && !hangs) {
			v.flight.turn(Vec3.ZERO, r.way());
		}
		return true;
	}

	private static void home(Player p, Track t, View v, int i, boolean right, float slot, double now, float partial, float warm) {
		v.heat = 1;
		if (!v.flies) {
			return;
		}
		if (v.flight.onArm()) {
			if (v.flight.landed(now)) {
				v.phase = ARM;
				v.flight = null;
				v.landedAt = now;
				rest(v, slot, now, warm);
				land(p, t, i, right, slot, partial);
				return;
			}
			float k = (float) v.flight.slid(now);
			v.onArm = true;
			v.y = v.flight.y(now, slot);
			v.grow = open(v.y);
			v.spin = (1 - k) * 2;
			v.tilt = 0;
			return;
		}
		v.onArm = false;
		v.at.pos = v.flight.pos;
		v.at.rot.set(v.flight.rot);
		v.at.r = v.flight.r;
		v.at.half = v.flight.half;
	}

	/** There is no way for it at all: it burns out there and forms again in front of his hand. */
	private static void ghost(View v, int i, double age, double now, RingHome.Arm arm, RingHome.Sight sight, RingInk ink) {
		double u = Mth.clamp(age / Math.max(1, v.dur), 0, 1);
		v.onArm = false;
		if (u < 0.5) {
			float k = (float) (u / 0.5);
			v.at.pos = v.p0;
			v.at.rot.set(v.q0).rotateY(k * k * 5);
			v.at.r = v.r0 * (1 - k);
			v.at.half = v.b0 * (1 - k);
		} else {
			float k = (float) ((u - 0.5) / 0.5);
			// one behind the other, the one that sits furthest up first
			double free = Math.min(2.4, sight.free(arm.gate(), arm.gate().add(arm.axis().scale(2.6)))), place = 0.05 + (RingsState.PER_ARM - 1 - i % RingsState.PER_ARM) * Mth.clamp((free - 0.5) / 5, 0.1, 0.32);
			v.at.at(arm.gate().add(arm.axis().scale(place + Math.min(0.6, free * 0.2) * (1 - k))), arm.axis(), arm.size() * k).spin((1 - k) * 6);
			if (v.trailHead >= 0 && v.last != null && v.last.distanceToSqr(v.at.pos) > 4) {
				v.clearTrail();
				v.last = null;
			}
		}
		RingSparks.burn(v.at, now, i, ink);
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
		/** Rings a leg, eased: the others spread out when some leave. */
		private double per = 5, perWas = 5;

		void tick(Player p, Track t) {
			RingShape sh = Rings.peek(p).shape(RingShape.STILTS);
			if (sh == null) {
				from[0] = null;
				return;
			}
			double rings = (sh.n() + 1) / 2;
			perWas = from[0] == null ? rings : per;
			per = from[0] == null ? rings : per + (rings - per) * 0.3;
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

		double per(float partial) {
			return Mth.lerp(partial, perWas, per);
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
